// Plays LogonUI and the Zoba service against the provider, without registering or installing
// anything. Run it as an ordinary user: `ProviderHarness.exe [path to ZobaProvider.dll]`.
#include <credentialprovider.h>

#include <cstdio>
#include <initializer_list>

#define SECURITY_WIN32
#include <security.h>
#include <ntsecapi.h>

#include "../Guid.h"
#include "../LogonPack.h"
#include "../ZobaProvider.h"

volatile LONG g_objects = 0;

namespace {

int g_failures = 0;
int g_checks = 0;

void Check(bool ok, const char* what) {
    ++g_checks;
    if (!ok) ++g_failures;
    printf("%s  %s\n", ok ? "ok  " : "FAIL", what);
    fflush(stdout); // Line by line: nothing is lost when the DLL crashes, and the log of the msi can read it.
}

// The exact bytes src/Zoba.Core writes for DEMO-PC\Demo; keeps the two halves in step.
constexpr char kFrameFromCSharp[] = "5A4F42410100020054000000130053002D0031002D0035002D00320031002D0031002D0032002D0033002D0031003000300031000700440045004D004F002D00500043000400440065006D006F0008007000E400240020004306440645062906";
constexpr wchar_t kSid[] = L"S-1-5-21-1-2-3-1001";
constexpr wchar_t kPassword[] = L"p\u00e4$ \u0643\u0644\u0645\u0629";

DWORD ReferenceFrame(BYTE* out) {
    auto digit = [](char c) { return static_cast<BYTE>(c <= '9' ? c - '0' : c - 'A' + 10); };
    const DWORD size = (sizeof(kFrameFromCSharp) - 1) / 2;
    for (DWORD i = 0; i < size; ++i)
        out[i] = static_cast<BYTE>(digit(kFrameFromCSharp[2 * i]) << 4 | digit(kFrameFromCSharp[2 * i + 1]));
    return size;
}

class Events final : public ICredentialProviderEvents {
public:
    IFACEMETHODIMP QueryInterface(REFIID, void** out) override { *out = nullptr; return E_NOINTERFACE; }
    IFACEMETHODIMP_(ULONG) AddRef() override { return static_cast<ULONG>(InterlockedIncrement(&refs)); }
    IFACEMETHODIMP_(ULONG) Release() override { return static_cast<ULONG>(InterlockedDecrement(&refs)); }
    IFACEMETHODIMP CredentialsChanged(UINT_PTR context) override {
        if (context == 77) SetEvent(changed.Get());
        return S_OK;
    }
    bool Wait(DWORD ms = 5000) { return WaitForSingleObject(changed.Get(), ms) == WAIT_OBJECT_0; }

    volatile LONG refs = 1;
    Handle changed{CreateEventW(nullptr, FALSE, FALSE, nullptr)};
};

class User final : public ICredentialProviderUser {
public:
    IFACEMETHODIMP QueryInterface(REFIID, void** out) override { *out = nullptr; return E_NOINTERFACE; }
    IFACEMETHODIMP_(ULONG) AddRef() override { return 2; }
    IFACEMETHODIMP_(ULONG) Release() override { return 1; }
    IFACEMETHODIMP GetSid(LPWSTR* sid) override {
        *sid = static_cast<LPWSTR>(CoTaskMemAlloc(sizeof(kSid)));
        memcpy(*sid, kSid, sizeof(kSid));
        return S_OK;
    }
    IFACEMETHODIMP GetProviderID(GUID*) override { return E_NOTIMPL; }
    IFACEMETHODIMP GetStringValue(REFPROPERTYKEY, LPWSTR*) override { return E_NOTIMPL; }
    IFACEMETHODIMP GetValue(REFPROPERTYKEY, PROPVARIANT*) override { return E_NOTIMPL; }
};

class Users final : public ICredentialProviderUserArray {
public:
    IFACEMETHODIMP QueryInterface(REFIID, void** out) override { *out = nullptr; return E_NOINTERFACE; }
    IFACEMETHODIMP_(ULONG) AddRef() override { return static_cast<ULONG>(InterlockedIncrement(&refs)); }
    IFACEMETHODIMP_(ULONG) Release() override { return static_cast<ULONG>(InterlockedDecrement(&refs)); }
    IFACEMETHODIMP SetProviderFilter(REFGUID) override { return S_OK; }
    IFACEMETHODIMP GetAccountOptions(CREDENTIAL_PROVIDER_ACCOUNT_OPTIONS*) override { return E_NOTIMPL; }
    IFACEMETHODIMP GetCount(DWORD* count) override { *count = 1; return S_OK; }
    IFACEMETHODIMP GetAt(DWORD, ICredentialProviderUser** out) override { *out = &user; return S_OK; }

    volatile LONG refs = 1;
    User user;
};

/// The service's end of the pipe, blocking and simple.
class FakeService {
public:
    explicit FakeService(const wchar_t* name)
        : pipe(CreateNamedPipeW(name, PIPE_ACCESS_DUPLEX | FILE_FLAG_OVERLAPPED, PIPE_TYPE_BYTE | PIPE_READMODE_BYTE, 1,
                                4096, 4096, 0, nullptr)),
          event(CreateEventW(nullptr, TRUE, FALSE, nullptr)) {}

    bool Accept() {
        OVERLAPPED io = Io();
        if (ConnectNamedPipe(pipe.Get(), &io) || GetLastError() == ERROR_PIPE_CONNECTED) return true;
        return GetLastError() == ERROR_IO_PENDING && Finish(io);
    }
    bool Read(void* out, DWORD size) {
        OVERLAPPED io = Io();
        if (!ReadFile(pipe.Get(), out, size, nullptr, &io) && GetLastError() != ERROR_IO_PENDING) return false;
        return Finish(io) == size;
    }
    bool Write(const void* data, DWORD size) {
        OVERLAPPED io = Io();
        if (!WriteFile(pipe.Get(), data, size, nullptr, &io) && GetLastError() != ERROR_IO_PENDING) return false;
        return Finish(io) == size;
    }
    bool Expect(protocol::Message type, void* payload = nullptr, DWORD size = 0) {
        protocol::Header header = {};
        return Read(&header, sizeof(header)) && header.magic == protocol::kMagic &&
               header.version == protocol::kVersion && header.type == static_cast<WORD>(type) &&
               header.length == size && (size == 0 || Read(payload, size));
    }
    void SendReference() {
        BYTE frame[1024];
        Write(frame, ReferenceFrame(frame));
        SecureZeroMemory(frame, sizeof(frame));
    }
    void Disconnect() { DisconnectNamedPipe(pipe.Get()); }

    Handle pipe;

private:
    OVERLAPPED Io() {
        ResetEvent(event.Get());
        OVERLAPPED io = {};
        io.hEvent = event.Get();
        return io;
    }
    DWORD Finish(OVERLAPPED& io) {
        DWORD done = 0;
        if (WaitForSingleObject(event.Get(), 5000) != WAIT_OBJECT_0) CancelIoEx(pipe.Get(), &io);
        return GetOverlappedResult(pipe.Get(), &io, &done, TRUE) ? (done ? done : 1) : 0;
    }
    Handle event;
};

struct Counts {
    DWORD count = 9, index = 9;
    BOOL autoLogon = 9;
};

Counts Ask(ICredentialProvider* provider) {
    Counts c;
    provider->GetCredentialCount(&c.count, &c.index, &c.autoLogon);
    return c;
}

bool FieldIs(const BYTE* block, const UNICODE_STRING& field, const wchar_t* expected) {
    const size_t bytes = wcslen(expected) * sizeof(wchar_t);
    return field.Length == bytes && memcmp(block + reinterpret_cast<ULONG_PTR>(field.Buffer), expected, bytes) == 0;
}

/// Signs in once with an account that does not exist, to see that Windows can read the block.
void CheckWindowsReadsTheBlock() {
    protocol::Credential credential;
    wcscpy_s(credential.sid, L"-");
    wcscpy_s(credential.domain, L".");
    wcscpy_s(credential.user, L"zoba-no-such-user");
    wcscpy_s(credential.password, L"not a password");
    BYTE* block = nullptr;
    ULONG size = 0, package = 0;
    if (FAILED(logonpack::FindNegotiatePackage(&package)) || FAILED(logonpack::Pack(credential, false, &block, &size))) {
        Check(false, "the sign-in block could be built");
        return;
    }
    // LogonUI turns the offsets into addresses before it hands the block to Windows.
    auto* logon = reinterpret_cast<KERB_INTERACTIVE_UNLOCK_LOGON*>(block);
    for (UNICODE_STRING* field : {&logon->Logon.LogonDomainName, &logon->Logon.UserName, &logon->Logon.Password})
        field->Buffer = reinterpret_cast<PWSTR>(block + reinterpret_cast<ULONG_PTR>(field->Buffer));

    HANDLE lsa = nullptr;
    LsaConnectUntrusted(&lsa);
    char originText[] = "zoba-test";
    LSA_STRING origin = {sizeof(originText) - 1, sizeof(originText), originText};
    TOKEN_SOURCE source = {{'z', 'o', 'b', 'a'}, {}};
    AllocateLocallyUniqueId(&source.SourceIdentifier);
    void* profile = nullptr;
    ULONG profileSize = 0;
    LUID logonId = {};
    HANDLE token = nullptr;
    QUOTA_LIMITS quotas = {};
    NTSTATUS subStatus = 0;
    const NTSTATUS status = LsaLogonUser(lsa, &origin, Interactive, package, block, size, nullptr, &source, &profile,
                                         &profileSize, &logonId, &token, &quotas, &subStatus);
    printf("      Windows answered 0x%08lX / 0x%08lX\n", static_cast<unsigned long>(status), static_cast<unsigned long>(subStatus));
    // STATUS_LOGON_FAILURE: understood, unknown user. A malformed block gives STATUS_INVALID_PARAMETER.
    Check(status == static_cast<NTSTATUS>(0xC000006D), "Windows understood the sign-in block and refused the made-up user");
    LsaDeregisterLogonProcess(lsa);
    CoTaskMemFree(block);
}

void CheckDll(const wchar_t* path) {
    HMODULE dll = LoadLibraryW(path);
    Check(dll != nullptr, "the DLL loads with no missing dependency");
    if (!dll) return;
    auto getClass = reinterpret_cast<HRESULT(WINAPI*)(REFCLSID, REFIID, void**)>(
        reinterpret_cast<void*>(GetProcAddress(dll, "DllGetClassObject")));
    auto canUnload = reinterpret_cast<HRESULT(WINAPI*)()>(reinterpret_cast<void*>(GetProcAddress(dll, "DllCanUnloadNow")));
    Check(getClass && canUnload, "the DLL exports both COM entry points");
    if (!getClass || !canUnload) return;

    IClassFactory* factory = nullptr;
    ICredentialProvider* provider = nullptr;
    Check(getClass(CLSID_ZobaProvider, __uuidof(IClassFactory), reinterpret_cast<void**>(&factory)) == S_OK &&
              factory->CreateInstance(nullptr, __uuidof(ICredentialProvider), reinterpret_cast<void**>(&provider)) == S_OK,
          "the DLL creates the provider");
    if (provider) {
        // No service is installed here, so this is the "service is down" case.
        Events events;
        provider->SetUsageScenario(CPUS_LOGON, 0);
        Check(provider->Advise(&events, 77) == S_OK && !events.Wait(1200) && Ask(provider).count == 0,
              "with no service running it stays invisible");
        const ULONGLONG start = GetTickCount64();
        provider->UnAdvise();
        Check(GetTickCount64() - start < 1000 && events.refs == 1, "it lets go at once");
        provider->Release();
    }
    if (factory) factory->Release();
    Check(canUnload() == S_OK, "the DLL can unload afterwards");
    FreeLibrary(dll);
}

}  // namespace

int wmain(int argc, wchar_t** argv) {
    CoInitializeEx(nullptr, COINIT_APARTMENTTHREADED);

    wchar_t name[64];
    swprintf_s(name, L"\\\\.\\pipe\\zoba.test.%lu", GetCurrentProcessId());
    LinkOptions options;
    options.pipeName = name;
    options.requireSystemServer = false;
    options.credentialLifetimeMs = 1500;

    {
        FakeService service(name);
        Events events;
        Users users;
        auto* provider = new ZobaProvider(options);

        Check(provider->SetUsageScenario(CPUS_CREDUI, 0) == E_NOTIMPL && provider->SetUsageScenario(CPUS_CHANGE_PASSWORD, 0) == E_NOTIMPL,
              "it stays out of UAC and password-change prompts");
        Check(provider->SetUsageScenario(CPUS_LOGON, 0) == S_OK, "it takes part in the sign-in screen");
        ICredentialProviderSetUserArray* setUsers = nullptr;
        provider->QueryInterface(__uuidof(ICredentialProviderSetUserArray), reinterpret_cast<void**>(&setUsers));
        setUsers->SetUserArray(&users);
        setUsers->Release();

        provider->Advise(&events, 77);
        DWORD scenario = 0;
        Check(service.Accept() && service.Expect(protocol::Message::Hello, &scenario, sizeof(scenario)) && scenario == CPUS_LOGON,
              "it tells the service that a sign-in screen is up");
        Counts c = Ask(provider);
        Check(c.count == 0 && c.index == CREDENTIAL_PROVIDER_NO_DEFAULT && !c.autoLogon, "it shows no tile before a request");

        service.SendReference();
        Check(events.Wait(), "a credential makes it call Windows");
        c = Ask(provider);
        Check(c.count == 1 && c.index == 0 && c.autoLogon, "it then offers one tile that signs in by itself");

        ICredentialProviderCredential* tile = nullptr;
        ICredentialProviderCredential2* tile2 = nullptr;
        provider->GetCredentialAt(0, &tile);
        tile->QueryInterface(__uuidof(ICredentialProviderCredential2), reinterpret_cast<void**>(&tile2));
        LPWSTR sid = nullptr;
        Check(tile2->GetUserSid(&sid) == S_OK && sid && wcscmp(sid, kSid) == 0, "the tile belongs to the right user");
        CoTaskMemFree(sid);

        CREDENTIAL_PROVIDER_GET_SERIALIZATION_RESPONSE response;
        CREDENTIAL_PROVIDER_CREDENTIAL_SERIALIZATION s;
        LPWSTR text = nullptr;
        CREDENTIAL_PROVIDER_STATUS_ICON icon;
        const HRESULT hr = tile->GetSerialization(&response, &s, &text, &icon);
        Check(hr == S_OK && response == CPGSR_RETURN_CREDENTIAL_FINISHED && s.clsidCredentialProvider == CLSID_ZobaProvider,
              "the tile hands over the sign-in block");
        if (s.rgbSerialization) {
            auto* logon = reinterpret_cast<KERB_INTERACTIVE_UNLOCK_LOGON*>(s.rgbSerialization);
            Check(logon->Logon.MessageType == KerbInteractiveLogon &&
                      FieldIs(s.rgbSerialization, logon->Logon.LogonDomainName, L"DEMO-PC") &&
                      FieldIs(s.rgbSerialization, logon->Logon.UserName, L"Demo") &&
                      FieldIs(s.rgbSerialization, logon->Logon.Password, kPassword),
                  "the block holds what the C# side sent, accents and Arabic included");
            CoTaskMemFree(s.rgbSerialization);
        }
        Check(service.Expect(protocol::Message::Submitted), "the service hears that Windows took it");
        Check(tile->GetSerialization(&response, &s, &text, &icon) == S_OK && response == CPGSR_NO_CREDENTIAL_NOT_FINISHED &&
                  !s.rgbSerialization && Ask(provider).count == 0,
              "the credential works once and then is gone");

        tile->ReportResult(static_cast<NTSTATUS>(0xC000006D), static_cast<NTSTATUS>(0xC000006A), &text, &icon);
        LONG result[2] = {};
        Check(service.Expect(protocol::Message::Result, result, sizeof(result)) &&
                  result[0] == static_cast<LONG>(0xC000006D) && result[1] == static_cast<LONG>(0xC000006A) && events.Wait(),
              "a refusal reaches the service and clears the tile");
        tile2->Release();
        tile->Release();

        service.SendReference();
        Check(events.Wait() && Ask(provider).count == 1, "it can be asked again");
        Check(events.Wait(4000) && Ask(provider).count == 0, "a credential Windows ignores is wiped after its lifetime");

        const BYTE junk[16] = {'n', 'o', 't', ' ', 'z', 'o', 'b', 'a'};
        service.Write(junk, sizeof(junk));
        Sleep(300);
        service.Disconnect();
        Check(service.Accept() && service.Expect(protocol::Message::Hello, &scenario, sizeof(scenario)) && Ask(provider).count == 0,
              "it drops a nonsense message and connects again");

        service.SendReference();
        events.Wait();
        const ULONGLONG start = GetTickCount64();
        provider->UnAdvise();
        Check(GetTickCount64() - start < 1000 && events.refs == 1 && Ask(provider).count == 0,
              "when the screen closes it stops at once and keeps nothing");
        provider->Release();
        Check(users.refs == 1 && g_objects == 0, "every object is released");
    }
    {
        // A pipe served by an ordinary user, as an attacker's would be.
        options.requireSystemServer = true;
        FakeService service(name);
        Events events;
        auto* provider = new ZobaProvider(options);
        provider->SetUsageScenario(CPUS_UNLOCK_WORKSTATION, 0);
        provider->Advise(&events, 77);
        DWORD scenario = 0;
        service.Accept();
        Check(!service.Expect(protocol::Message::Hello, &scenario, sizeof(scenario)), "it will not talk to a pipe that SYSTEM does not serve");
        provider->Release();
    }

    CheckWindowsReadsTheBlock();
    if (argc > 1) CheckDll(argv[1]);

    CoUninitialize();
    printf("\n%d checks, %d failed\n", g_checks, g_failures);
    return g_failures == 0 ? 0 : 1;
}
