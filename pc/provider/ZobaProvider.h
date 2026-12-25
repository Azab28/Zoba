#pragma once
#include <credentialprovider.h>

#include "Common.h"
#include "ServiceLink.h"
#include "ZobaCredential.h"

/// Shows nothing until the Zoba service sends a credential, then signs in with it straight away.
/// The usual password and PIN tiles are never touched.
class ZobaProvider final : public ICredentialProvider,
                           public ICredentialProviderSetUserArray,
                           public RefCounted<ZobaProvider>,
                           private LinkListener,
                           private CredentialListener {
public:
    static constexpr DWORD kFieldCount = 1;
    static constexpr wchar_t kTitle[] = L"Zoba";

    explicit ZobaProvider(const LinkOptions& options) noexcept : link_(options, *this) {}

    IFACEMETHODIMP QueryInterface(REFIID id, void** out) override;
    IFACEMETHODIMP_(ULONG) AddRef() override { return AddRefImpl(); }
    IFACEMETHODIMP_(ULONG) Release() override { return ReleaseImpl(); }

    IFACEMETHODIMP SetUsageScenario(CREDENTIAL_PROVIDER_USAGE_SCENARIO scenario, DWORD flags) override;
    IFACEMETHODIMP SetSerialization(const CREDENTIAL_PROVIDER_CREDENTIAL_SERIALIZATION*) override { return E_NOTIMPL; }
    IFACEMETHODIMP Advise(ICredentialProviderEvents* events, UINT_PTR context) override;
    IFACEMETHODIMP UnAdvise() override;
    IFACEMETHODIMP GetFieldDescriptorCount(DWORD* count) override;
    IFACEMETHODIMP GetFieldDescriptorAt(DWORD index, CREDENTIAL_PROVIDER_FIELD_DESCRIPTOR** descriptor) override;
    IFACEMETHODIMP GetCredentialCount(DWORD* count, DWORD* defaultIndex, BOOL* autoLogon) override;
    IFACEMETHODIMP GetCredentialAt(DWORD index, ICredentialProviderCredential** credential) override;
    IFACEMETHODIMP SetUserArray(ICredentialProviderUserArray* users) override;

private:
    friend class RefCounted<ZobaProvider>;
    ~ZobaProvider();

    void OnCredential(std::unique_ptr<protocol::Credential> credential) noexcept override;
    void OnExpired() noexcept override;
    void OnSubmitted() noexcept override;
    void OnResult(NTSTATUS status, NTSTATUS subStatus) noexcept override;

    void ReplaceTile(ZobaCredential* tile) noexcept;
    void TellWindows() noexcept;
    bool IsListed(const wchar_t* sid) noexcept;

    SRWLOCK lock_ = SRWLOCK_INIT;  // Guards everything below except link_.
    CREDENTIAL_PROVIDER_USAGE_SCENARIO scenario_ = CPUS_INVALID;
    ICredentialProviderEvents* events_ = nullptr;
    UINT_PTR context_ = 0;
    ICredentialProviderUserArray* users_ = nullptr;
    ZobaCredential* tile_ = nullptr;
    ServiceLink link_;
};
