#pragma once
#include <windows.h>

#include "Protocol.h"

namespace logonpack {

/// Builds the KERB_INTERACTIVE_UNLOCK_LOGON block Windows signs in with. Text pointers are
/// offsets from the start of the block. The caller frees it with CoTaskMemFree.
HRESULT Pack(const protocol::Credential& credential, bool unlockOnly, BYTE** block, ULONG* size) noexcept;

/// The "Negotiate" package, which covers local, Microsoft and domain accounts.
HRESULT FindNegotiatePackage(ULONG* package) noexcept;

}  // namespace logonpack
