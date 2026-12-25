#include "Protocol.h"

namespace protocol {
namespace {

bool ReadField(const BYTE*& data, DWORD& left, wchar_t (&out)[kMaxFieldChars + 1]) noexcept {
    if (left < sizeof(WORD)) return false;
    const DWORD chars = static_cast<DWORD>(data[0]) | static_cast<DWORD>(data[1]) << 8;
    data += sizeof(WORD);
    left -= sizeof(WORD);
    const DWORD bytes = chars * sizeof(wchar_t);
    if (chars > kMaxFieldChars || bytes > left) return false;
    memcpy(out, data, bytes);
    out[chars] = L'\0';
    data += bytes;
    left -= bytes;
    return true;
}

}  // namespace

bool Decode(const BYTE* data, DWORD size, Credential& out) noexcept {
    return ReadField(data, size, out.sid) && ReadField(data, size, out.domain) &&
           ReadField(data, size, out.user) && ReadField(data, size, out.password) &&
           size == 0 && out.sid[0] && out.user[0];
}

}  // namespace protocol
