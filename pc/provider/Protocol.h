#pragma once
#include <windows.h>

// The lock-screen half of src/Zoba.Core/ProviderProtocol.cs. Little-endian throughout.
namespace protocol {

inline constexpr wchar_t kPipeName[] = L"\\\\.\\pipe\\zoba.provider";
inline constexpr DWORD kMagic = 0x41424F5A;  // "ZOBA"
inline constexpr WORD kVersion = 1;
inline constexpr DWORD kMaxPayload = 8192;
inline constexpr WORD kMaxFieldChars = 512;

enum class Message : WORD { Hello = 1, Unlock = 2, Submitted = 3, Result = 4 };

#pragma pack(push, 1)
struct Header {
    DWORD magic;
    WORD version;
    WORD type;
    DWORD length;
};
#pragma pack(pop)
static_assert(sizeof(Header) == 12);

/// One sign-in. Fixed buffers, so nothing secret is left behind in freed heap blocks.
struct Credential {
    wchar_t sid[kMaxFieldChars + 1] = {};
    wchar_t domain[kMaxFieldChars + 1] = {};
    wchar_t user[kMaxFieldChars + 1] = {};
    wchar_t password[kMaxFieldChars + 1] = {};

    Credential() noexcept = default;
    ~Credential() { SecureZeroMemory(this, sizeof(*this)); }
    Credential(const Credential&) = delete;
    Credential& operator=(const Credential&) = delete;
};

/// False when the data is not exactly one well-formed credential.
bool Decode(const BYTE* data, DWORD size, Credential& out) noexcept;

}  // namespace protocol
