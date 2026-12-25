#include "ZobaCredential.h"

#include <shlwapi.h>

#include "Guid.h"
#include "LogonPack.h"
#include "ZobaProvider.h"

ZobaCredential::ZobaCredential(std::unique_ptr<protocol::Credential> credential, bool unlockOnly, bool userIsListed,
                               CredentialListener& listener) noexcept
    : credential_(std::move(credential)), listener_(&listener), unlockOnly_(unlockOnly) {
    if (userIsListed) memcpy(sid_, credential_->sid, sizeof(sid_));
}

bool ZobaCredential::HasCredential() noexcept {
    Lock lock(lock_);
    return credential_ != nullptr;
}

void ZobaCredential::Discard() noexcept {
    Lock lock(lock_);
    credential_.reset();
}

void ZobaCredential::Detach() noexcept {
    Lock lock(lock_);
    credential_.reset();
    listener_ = nullptr;
}

IFACEMETHODIMP ZobaCredential::QueryInterface(REFIID id, void** out) {
    if (!out) return E_POINTER;
    if (id == __uuidof(IUnknown) || id == __uuidof(ICredentialProviderCredential) ||
        id == __uuidof(ICredentialProviderCredential2)) {
        *out = static_cast<ICredentialProviderCredential2*>(this);
        AddRef();
        return S_OK;
    }
    *out = nullptr;
    return E_NOINTERFACE;
}

IFACEMETHODIMP ZobaCredential::SetSelected(BOOL* autoLogon) {
    if (!autoLogon) return E_POINTER;
    *autoLogon = HasCredential();
    return S_OK;
}

IFACEMETHODIMP ZobaCredential::GetFieldState(DWORD field, CREDENTIAL_PROVIDER_FIELD_STATE* state,
                                             CREDENTIAL_PROVIDER_FIELD_INTERACTIVE_STATE* interactive) {
    if (!state || !interactive) return E_POINTER;
    if (field >= ZobaProvider::kFieldCount) return E_INVALIDARG;
    *state = CPFS_DISPLAY_IN_BOTH;
    *interactive = CPFIS_NONE;
    return S_OK;
}

IFACEMETHODIMP ZobaCredential::GetStringValue(DWORD field, LPWSTR* text) {
    if (!text) return E_POINTER;
    *text = nullptr;
    return field < ZobaProvider::kFieldCount ? SHStrDupW(ZobaProvider::kTitle, text) : E_INVALIDARG;
}

IFACEMETHODIMP ZobaCredential::GetSerialization(CREDENTIAL_PROVIDER_GET_SERIALIZATION_RESPONSE* response,
                                                CREDENTIAL_PROVIDER_CREDENTIAL_SERIALIZATION* serialization,
                                                LPWSTR* statusText, CREDENTIAL_PROVIDER_STATUS_ICON* statusIcon) {
    if (!response || !serialization) return E_POINTER;
    *response = CPGSR_NO_CREDENTIAL_NOT_FINISHED;
    ZeroMemory(serialization, sizeof(*serialization));
    if (statusText) *statusText = nullptr;
    if (statusIcon) *statusIcon = CPSI_NONE;

    // Taken out under the lock, so a credential can only ever be used once.
    std::unique_ptr<protocol::Credential> credential;
    CredentialListener* listener;
    {
        Lock lock(lock_);
        credential = std::move(credential_);
        listener = listener_;
    }
    if (!credential) return S_OK;

    ULONG package = 0;
    HRESULT hr = logonpack::FindNegotiatePackage(&package);
    if (SUCCEEDED(hr))
        hr = logonpack::Pack(*credential, unlockOnly_, &serialization->rgbSerialization, &serialization->cbSerialization);
    if (FAILED(hr)) return hr;

    serialization->ulAuthenticationPackage = package;
    serialization->clsidCredentialProvider = CLSID_ZobaProvider;
    *response = CPGSR_RETURN_CREDENTIAL_FINISHED;
    if (listener) listener->OnSubmitted();
    return S_OK;
}

IFACEMETHODIMP ZobaCredential::ReportResult(NTSTATUS status, NTSTATUS subStatus, LPWSTR* statusText,
                                            CREDENTIAL_PROVIDER_STATUS_ICON* statusIcon) {
    // Windows shows its own message for a refused sign-in.
    if (statusText) *statusText = nullptr;
    if (statusIcon) *statusIcon = CPSI_NONE;
    CredentialListener* listener;
    {
        Lock lock(lock_);
        listener = listener_;
    }
    if (listener) listener->OnResult(status, subStatus);
    return S_OK;
}

IFACEMETHODIMP ZobaCredential::GetUserSid(LPWSTR* sid) {
    if (!sid) return E_POINTER;
    *sid = nullptr;
    // S_FALSE puts the tile under "Other user", which is right for an account the screen does not list.
    return sid_[0] ? SHStrDupW(sid_, sid) : S_FALSE;
}
