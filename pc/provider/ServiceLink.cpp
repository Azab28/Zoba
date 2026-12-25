#include "ServiceLink.h"

#include <objbase.h>

#include <new>

using protocol::Header;
using protocol::Message;

namespace {

constexpr DWORD kRetryMs = 500;
constexpr DWORD kWriteTimeoutMs = 2000;

/// Another program could grab the pipe name while the service is down. It cannot run as SYSTEM.
bool ServerIsSystem(HANDLE pipe) noexcept {
    ULONG processId = 0;
    if (!GetNamedPipeServerProcessId(pipe, &processId)) return false;
    Handle process(OpenProcess(PROCESS_QUERY_LIMITED_INFORMATION, FALSE, processId));
    HANDLE rawToken = nullptr;
    if (!process || !OpenProcessToken(process.Get(), TOKEN_QUERY, &rawToken)) return false;
    Handle token(rawToken);
    alignas(TOKEN_USER) BYTE user[sizeof(TOKEN_USER) + SECURITY_MAX_SID_SIZE];
    DWORD size = 0;
    return GetTokenInformation(token.Get(), TokenUser, user, sizeof(user), &size) &&
           IsWellKnownSid(reinterpret_cast<TOKEN_USER*>(user)->User.Sid, WinLocalSystemSid);
}

}  // namespace

ServiceLink::ServiceLink(const LinkOptions& options, LinkListener& listener) noexcept
    : options_(options), listener_(listener) {}

HRESULT ServiceLink::Start(DWORD scenario) noexcept {
    if (thread_) return S_FALSE;
    scenario_ = scenario;
    stop_.Reset(CreateEventW(nullptr, TRUE, FALSE, nullptr));
    readEvent_.Reset(CreateEventW(nullptr, TRUE, FALSE, nullptr));
    writeEvent_.Reset(CreateEventW(nullptr, TRUE, FALSE, nullptr));
    if (!stop_ || !readEvent_ || !writeEvent_) return HRESULT_FROM_WIN32(GetLastError());
    thread_.Reset(CreateThread(nullptr, 0, ThreadMain, this, 0, nullptr));
    return thread_ ? S_OK : HRESULT_FROM_WIN32(GetLastError());
}

void ServiceLink::Stop() noexcept {
    if (!thread_) return;
    SetEvent(stop_.Get());
    // The link thread may be calling into LogonUI on this very thread, so keep calls flowing.
    HANDLE thread = thread_.Get();
    DWORD index = 0;
    while (CoWaitForMultipleHandles(COWAIT_DEFAULT, INFINITE, 1, &thread, &index) != S_OK) {
        if (WaitForSingleObject(thread, 50) == WAIT_OBJECT_0) break;
    }
    thread_.Reset();
}

void ServiceLink::SendSubmitted() noexcept { Send(Message::Submitted, nullptr, 0); }

void ServiceLink::SendResult(LONG status, LONG subStatus) noexcept {
    const LONG payload[2] = {status, subStatus};
    Send(Message::Result, payload, sizeof(payload));
}

DWORD WINAPI ServiceLink::ThreadMain(void* self) noexcept {
    const HRESULT com = CoInitializeEx(nullptr, COINIT_MULTITHREADED);
    static_cast<ServiceLink*>(self)->Run();
    if (SUCCEEDED(com)) CoUninitialize();
    return 0;
}

void ServiceLink::Run() noexcept {
    do {
        ExpireIfDue();
        Handle pipe(CreateFileW(options_.pipeName, GENERIC_READ | GENERIC_WRITE, 0, nullptr, OPEN_EXISTING,
                                FILE_FLAG_OVERLAPPED | SECURITY_SQOS_PRESENT | SECURITY_IDENTIFICATION, nullptr));
        if (!pipe || (options_.requireSystemServer && !ServerIsSystem(pipe.Get()))) continue;

        {
            Lock lock(writeLock_);
            if (!Write(pipe.Get(), Message::Hello, &scenario_, sizeof(scenario_))) continue;
            pipe_ = pipe.Get();
        }
        Converse(pipe.Get());
        Lock lock(writeLock_);
        pipe_ = nullptr;
    } while (WaitForSingleObject(stop_.Get(), kRetryMs) == WAIT_TIMEOUT);

    // The screen is going away; nothing may outlive it.
    if (expiresAt_ != 0) {
        expiresAt_ = 0;
        listener_.OnExpired();
    }
}

void ServiceLink::Converse(HANDLE pipe) noexcept {
    Header header;
    while (Read(pipe, &header, sizeof(header))) {
        if (header.magic != protocol::kMagic || header.version != protocol::kVersion ||
            header.type != static_cast<WORD>(Message::Unlock) || header.length > protocol::kMaxPayload)
            return;

        BYTE payload[protocol::kMaxPayload];
        std::unique_ptr<protocol::Credential> credential(new (std::nothrow) protocol::Credential);
        const bool good = credential && Read(pipe, payload, header.length) &&
                          protocol::Decode(payload, header.length, *credential);
        SecureZeroMemory(payload, sizeof(payload));
        if (!good) return;

        expiresAt_ = GetTickCount64() + options_.credentialLifetimeMs;
        listener_.OnCredential(std::move(credential));
    }
}

bool ServiceLink::Read(HANDLE pipe, void* buffer, DWORD size) noexcept {
    BYTE* target = static_cast<BYTE*>(buffer);
    while (size > 0) {
        OVERLAPPED io = {};
        io.hEvent = readEvent_.Get();
        ResetEvent(io.hEvent);
        DWORD done = 0;
        if (!ReadFile(pipe, target, size, nullptr, &io) && GetLastError() != ERROR_IO_PENDING) return false;

        const HANDLE waits[] = {stop_.Get(), io.hEvent};
        DWORD woke;
        while ((woke = WaitForMultipleObjects(2, waits, FALSE, WaitBudget())) == WAIT_TIMEOUT) ExpireIfDue();
        if (woke != WAIT_OBJECT_0 + 1) CancelIoEx(pipe, &io);
        // Always collected, so the kernel is finished with the buffer before it goes away.
        if (!GetOverlappedResult(pipe, &io, &done, TRUE) || woke != WAIT_OBJECT_0 + 1 || done == 0) return false;
        target += done;
        size -= done;
    }
    return true;
}

bool ServiceLink::Write(HANDLE pipe, Message type, const void* payload, DWORD size) noexcept {
    BYTE frame[sizeof(Header) + 2 * sizeof(LONG)];
    if (size > sizeof(frame) - sizeof(Header)) return false;
    const Header header = {protocol::kMagic, protocol::kVersion, static_cast<WORD>(type), size};
    memcpy(frame, &header, sizeof(header));
    if (size) memcpy(frame + sizeof(header), payload, size);

    OVERLAPPED io = {};
    io.hEvent = writeEvent_.Get();
    ResetEvent(io.hEvent);
    const DWORD total = sizeof(header) + size;
    DWORD done = 0;
    if (!WriteFile(pipe, frame, total, nullptr, &io) && GetLastError() != ERROR_IO_PENDING) return false;
    if (WaitForSingleObject(io.hEvent, kWriteTimeoutMs) != WAIT_OBJECT_0) CancelIoEx(pipe, &io);
    return GetOverlappedResult(pipe, &io, &done, TRUE) && done == total;
}

void ServiceLink::Send(Message type, const void* payload, DWORD size) noexcept {
    Lock lock(writeLock_);
    if (pipe_) Write(pipe_, type, payload, size);
}

void ServiceLink::ExpireIfDue() noexcept {
    if (expiresAt_ == 0 || GetTickCount64() < expiresAt_) return;
    expiresAt_ = 0;
    listener_.OnExpired();
}

DWORD ServiceLink::WaitBudget() const noexcept {
    if (expiresAt_ == 0) return INFINITE;
    const ULONGLONG now = GetTickCount64();
    return now >= expiresAt_ ? 0 : static_cast<DWORD>(expiresAt_ - now);
}
