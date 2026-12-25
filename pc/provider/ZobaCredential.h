#pragma once
#include <credentialprovider.h>

#include <memory>

#include "Common.h"
#include "Protocol.h"

/// Hears what became of the credential.
class CredentialListener {
public:
    virtual void OnSubmitted() noexcept = 0;
    virtual void OnResult(NTSTATUS status, NTSTATUS subStatus) noexcept = 0;

protected:
    ~CredentialListener() = default;
};

/// The tile behind one unlock. It exists only while a credential is waiting, and gives it up once.
class ZobaCredential final : public ICredentialProviderCredential2, public RefCounted<ZobaCredential> {
public:
    ZobaCredential(std::unique_ptr<protocol::Credential> credential, bool unlockOnly, bool userIsListed,
                   CredentialListener& listener) noexcept;

    bool HasCredential() noexcept;
    /// Wipes the credential.
    void Discard() noexcept;
    /// The provider is going away; Windows may still hold this object for a moment.
    void Detach() noexcept;

    IFACEMETHODIMP QueryInterface(REFIID id, void** out) override;
    IFACEMETHODIMP_(ULONG) AddRef() override { return AddRefImpl(); }
    IFACEMETHODIMP_(ULONG) Release() override { return ReleaseImpl(); }

    IFACEMETHODIMP Advise(ICredentialProviderCredentialEvents*) override { return S_OK; }
    IFACEMETHODIMP UnAdvise() override { return S_OK; }
    IFACEMETHODIMP SetSelected(BOOL* autoLogon) override;
    IFACEMETHODIMP SetDeselected() override { return S_OK; }
    IFACEMETHODIMP GetFieldState(DWORD field, CREDENTIAL_PROVIDER_FIELD_STATE* state,
                                 CREDENTIAL_PROVIDER_FIELD_INTERACTIVE_STATE* interactive) override;
    IFACEMETHODIMP GetStringValue(DWORD field, LPWSTR* text) override;
    IFACEMETHODIMP GetBitmapValue(DWORD, HBITMAP*) override { return E_NOTIMPL; }
    IFACEMETHODIMP GetCheckboxValue(DWORD, BOOL*, LPWSTR*) override { return E_NOTIMPL; }
    IFACEMETHODIMP GetSubmitButtonValue(DWORD, DWORD*) override { return E_NOTIMPL; }
    IFACEMETHODIMP GetComboBoxValueCount(DWORD, DWORD*, DWORD*) override { return E_NOTIMPL; }
    IFACEMETHODIMP GetComboBoxValueAt(DWORD, DWORD, LPWSTR*) override { return E_NOTIMPL; }
    IFACEMETHODIMP SetStringValue(DWORD, LPCWSTR) override { return E_NOTIMPL; }
    IFACEMETHODIMP SetCheckboxValue(DWORD, BOOL) override { return E_NOTIMPL; }
    IFACEMETHODIMP SetComboBoxSelectedValue(DWORD, DWORD) override { return E_NOTIMPL; }
    IFACEMETHODIMP CommandLinkClicked(DWORD) override { return E_NOTIMPL; }
    IFACEMETHODIMP GetSerialization(CREDENTIAL_PROVIDER_GET_SERIALIZATION_RESPONSE* response,
                                    CREDENTIAL_PROVIDER_CREDENTIAL_SERIALIZATION* serialization,
                                    LPWSTR* statusText, CREDENTIAL_PROVIDER_STATUS_ICON* statusIcon) override;
    IFACEMETHODIMP ReportResult(NTSTATUS status, NTSTATUS subStatus, LPWSTR* statusText,
                                CREDENTIAL_PROVIDER_STATUS_ICON* statusIcon) override;
    IFACEMETHODIMP GetUserSid(LPWSTR* sid) override;

private:
    friend class RefCounted<ZobaCredential>;
    ~ZobaCredential() = default;

    SRWLOCK lock_ = SRWLOCK_INIT;
    std::unique_ptr<protocol::Credential> credential_;
    CredentialListener* listener_;
    const bool unlockOnly_;
    wchar_t sid_[protocol::kMaxFieldChars + 1] = {};
};
