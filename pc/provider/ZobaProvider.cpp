#include "ZobaProvider.h"

#include <shlwapi.h>

#include <new>

ZobaProvider::~ZobaProvider() {
    link_.Stop();
    ReplaceTile(nullptr);
    if (events_) events_->Release();
    if (users_) users_->Release();
}

IFACEMETHODIMP ZobaProvider::QueryInterface(REFIID id, void** out) {
    if (!out) return E_POINTER;
    if (id == __uuidof(IUnknown) || id == __uuidof(ICredentialProvider))
        *out = static_cast<ICredentialProvider*>(this);
    else if (id == __uuidof(ICredentialProviderSetUserArray))
        *out = static_cast<ICredentialProviderSetUserArray*>(this);
    else {
        *out = nullptr;
        return E_NOINTERFACE;
    }
    AddRef();
    return S_OK;
}

IFACEMETHODIMP ZobaProvider::SetUsageScenario(CREDENTIAL_PROVIDER_USAGE_SCENARIO scenario, DWORD) {
    // Only the real sign-in and lock screens. Never UAC or other password prompts.
    if (scenario != CPUS_LOGON && scenario != CPUS_UNLOCK_WORKSTATION) return E_NOTIMPL;
    Lock lock(lock_);
    scenario_ = scenario;
    return S_OK;
}

IFACEMETHODIMP ZobaProvider::Advise(ICredentialProviderEvents* events, UINT_PTR context) {
    if (!events) return E_POINTER;
    UnAdvise();
    DWORD scenario;
    {
        Lock lock(lock_);
        events->AddRef();
        events_ = events;
        context_ = context;
        scenario = static_cast<DWORD>(scenario_);
    }
    link_.Start(scenario);
    // Without the link this provider just never shows a tile; the other sign-in options are unaffected.
    return S_OK;
}

IFACEMETHODIMP ZobaProvider::UnAdvise() {
    link_.Stop();
    ReplaceTile(nullptr);
    ICredentialProviderEvents* events;
    {
        Lock lock(lock_);
        events = events_;
        events_ = nullptr;
        context_ = 0;
    }
    if (events) events->Release();
    return S_OK;
}

IFACEMETHODIMP ZobaProvider::GetFieldDescriptorCount(DWORD* count) {
    if (!count) return E_POINTER;
    *count = kFieldCount;
    return S_OK;
}

IFACEMETHODIMP ZobaProvider::GetFieldDescriptorAt(DWORD index, CREDENTIAL_PROVIDER_FIELD_DESCRIPTOR** descriptor) {
    if (!descriptor) return E_POINTER;
    *descriptor = nullptr;
    if (index >= kFieldCount) return E_INVALIDARG;
    auto* field = static_cast<CREDENTIAL_PROVIDER_FIELD_DESCRIPTOR*>(CoTaskMemAlloc(sizeof(CREDENTIAL_PROVIDER_FIELD_DESCRIPTOR)));
    if (!field) return E_OUTOFMEMORY;
    ZeroMemory(field, sizeof(*field));
    field->dwFieldID = index;
    field->cpft = CPFT_LARGE_TEXT;
    const HRESULT hr = SHStrDupW(kTitle, &field->pszLabel);
    if (FAILED(hr)) {
        CoTaskMemFree(field);
        return hr;
    }
    *descriptor = field;
    return S_OK;
}

IFACEMETHODIMP ZobaProvider::GetCredentialCount(DWORD* count, DWORD* defaultIndex, BOOL* autoLogon) {
    if (!count || !defaultIndex || !autoLogon) return E_POINTER;
    Lock lock(lock_);
    const bool ready = tile_ && tile_->HasCredential();
    *count = ready ? 1 : 0;
    *defaultIndex = ready ? 0 : CREDENTIAL_PROVIDER_NO_DEFAULT;
    *autoLogon = ready;
    return S_OK;
}

IFACEMETHODIMP ZobaProvider::GetCredentialAt(DWORD index, ICredentialProviderCredential** credential) {
    if (!credential) return E_POINTER;
    *credential = nullptr;
    Lock lock(lock_);
    if (index != 0 || !tile_) return E_INVALIDARG;
    return tile_->QueryInterface(__uuidof(ICredentialProviderCredential), reinterpret_cast<void**>(credential));
}

IFACEMETHODIMP ZobaProvider::SetUserArray(ICredentialProviderUserArray* users) {
    if (users) users->AddRef();
    ICredentialProviderUserArray* old;
    {
        Lock lock(lock_);
        old = users_;
        users_ = users;
    }
    if (old) old->Release();
    return S_OK;
}

void ZobaProvider::OnCredential(std::unique_ptr<protocol::Credential> credential) noexcept {
    const bool listed = IsListed(credential->sid);
    bool unlockOnly;
    {
        Lock lock(lock_);
        unlockOnly = scenario_ == CPUS_UNLOCK_WORKSTATION;
    }
    auto* tile = new (std::nothrow) ZobaCredential(std::move(credential), unlockOnly, listed, *this);
    if (!tile) return;
    ReplaceTile(tile);
    TellWindows();
}

void ZobaProvider::OnExpired() noexcept {
    bool wasWaiting;
    {
        Lock lock(lock_);
        wasWaiting = tile_ && tile_->HasCredential();
        if (tile_) tile_->Discard();
    }
    if (wasWaiting) TellWindows();
}

void ZobaProvider::OnSubmitted() noexcept { link_.SendSubmitted(); }

void ZobaProvider::OnResult(NTSTATUS status, NTSTATUS subStatus) noexcept {
    link_.SendResult(status, subStatus);
    // The screen stays up after a refusal, so take the empty tile off it.
    if (status < 0) TellWindows();
}

/// Takes over the caller's reference to `tile`.
void ZobaProvider::ReplaceTile(ZobaCredential* tile) noexcept {
    ZobaCredential* old;
    {
        Lock lock(lock_);
        old = tile_;
        tile_ = tile;
    }
    if (old) {
        old->Detach();
        old->Release();
    }
}

void ZobaProvider::TellWindows() noexcept {
    ICredentialProviderEvents* events;
    UINT_PTR context;
    {
        Lock lock(lock_);
        events = events_;
        context = context_;
        if (events) events->AddRef();
    }
    if (!events) return;
    events->CredentialsChanged(context);
    events->Release();
}

bool ZobaProvider::IsListed(const wchar_t* sid) noexcept {
    ICredentialProviderUserArray* users;
    {
        Lock lock(lock_);
        users = users_;
        if (users) users->AddRef();
    }
    if (!users) return false;
    bool found = false;
    DWORD count = 0;
    if (SUCCEEDED(users->GetCount(&count))) {
        for (DWORD i = 0; i < count && !found; ++i) {
            ICredentialProviderUser* user = nullptr;
            if (FAILED(users->GetAt(i, &user)) || !user) continue;
            LPWSTR other = nullptr;
            if (SUCCEEDED(user->GetSid(&other)) && other) found = _wcsicmp(sid, other) == 0;
            CoTaskMemFree(other);
            user->Release();
        }
    }
    users->Release();
    return found;
}
