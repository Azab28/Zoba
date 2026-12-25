#pragma once
#include <memory>

#include "Common.h"
#include "Protocol.h"

/// Told about credentials on the link's own thread.
class LinkListener {
public:
    virtual void OnCredential(std::unique_ptr<protocol::Credential> credential) noexcept = 0;
    /// Windows did not use the credential in time. It must be wiped.
    virtual void OnExpired() noexcept = 0;

protected:
    ~LinkListener() = default;
};

struct LinkOptions {
    const wchar_t* pipeName = protocol::kPipeName;
    /// Only take credentials from a pipe that SYSTEM serves. Off only in the test harness.
    bool requireSystemServer = true;
    DWORD credentialLifetimeMs = 15000;
};

/// Keeps one connection to the Zoba service while a sign-in screen is up.
class ServiceLink {
public:
    ServiceLink(const LinkOptions& options, LinkListener& listener) noexcept;
    ~ServiceLink() { Stop(); }
    ServiceLink(const ServiceLink&) = delete;
    ServiceLink& operator=(const ServiceLink&) = delete;

    HRESULT Start(DWORD scenario) noexcept;
    /// Returns once the thread is gone, so the listener is never called afterwards.
    void Stop() noexcept;

    void SendSubmitted() noexcept;
    void SendResult(LONG status, LONG subStatus) noexcept;

private:
    static DWORD WINAPI ThreadMain(void* self) noexcept;
    void Run() noexcept;
    void Converse(HANDLE pipe) noexcept;
    bool Read(HANDLE pipe, void* buffer, DWORD size) noexcept;
    bool Write(HANDLE pipe, protocol::Message type, const void* payload, DWORD size) noexcept;
    void Send(protocol::Message type, const void* payload, DWORD size) noexcept;
    void ExpireIfDue() noexcept;
    DWORD WaitBudget() const noexcept;

    const LinkOptions options_;
    LinkListener& listener_;
    DWORD scenario_ = 0;
    Handle stop_;
    Handle thread_;
    Handle readEvent_;
    ULONGLONG expiresAt_ = 0;  // 0 when no credential is out. Link thread only.

    SRWLOCK writeLock_ = SRWLOCK_INIT;
    Handle writeEvent_;
    HANDLE pipe_ = nullptr;  // Guarded by writeLock_; owned by Run().
};
