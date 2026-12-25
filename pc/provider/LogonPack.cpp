#include "LogonPack.h"

#include <objbase.h>
#define SECURITY_WIN32
#include <security.h>
#include <ntsecapi.h>

namespace logonpack {
namespace {

void Append(BYTE* block, ULONG& offset, const wchar_t* text, UNICODE_STRING& field) noexcept {
    const USHORT bytes = static_cast<USHORT>(wcslen(text) * sizeof(wchar_t));
    memcpy(block + offset, text, bytes);
    field.Length = bytes;
    field.MaximumLength = bytes;
    field.Buffer = reinterpret_cast<PWSTR>(static_cast<ULONG_PTR>(offset));
    offset += bytes;
}

}  // namespace

HRESULT Pack(const protocol::Credential& credential, bool unlockOnly, BYTE** block, ULONG* size) noexcept {
    const size_t text = (wcslen(credential.domain) + wcslen(credential.user) + wcslen(credential.password)) * sizeof(wchar_t);
    const ULONG total = static_cast<ULONG>(sizeof(KERB_INTERACTIVE_UNLOCK_LOGON) + text);
    BYTE* memory = static_cast<BYTE*>(CoTaskMemAlloc(total));
    if (!memory) return E_OUTOFMEMORY;
    ZeroMemory(memory, total);

    auto* logon = reinterpret_cast<KERB_INTERACTIVE_UNLOCK_LOGON*>(memory);
    logon->Logon.MessageType = unlockOnly ? KerbWorkstationUnlockLogon : KerbInteractiveLogon;
    ULONG offset = sizeof(KERB_INTERACTIVE_UNLOCK_LOGON);
    Append(memory, offset, credential.domain, logon->Logon.LogonDomainName);
    Append(memory, offset, credential.user, logon->Logon.UserName);
    Append(memory, offset, credential.password, logon->Logon.Password);

    *block = memory;
    *size = total;
    return S_OK;
}

HRESULT FindNegotiatePackage(ULONG* package) noexcept {
    HANDLE lsa = nullptr;
    NTSTATUS status = LsaConnectUntrusted(&lsa);
    if (status < 0) return HRESULT_FROM_NT(status);
    char text[] = NEGOSSP_NAME_A;
    LSA_STRING name;
    name.Buffer = text;
    name.Length = static_cast<USHORT>(sizeof(text) - 1);
    name.MaximumLength = static_cast<USHORT>(sizeof(text));
    status = LsaLookupAuthenticationPackage(lsa, &name, package);
    LsaDeregisterLogonProcess(lsa);
    return status < 0 ? HRESULT_FROM_NT(status) : S_OK;
}

}  // namespace logonpack
