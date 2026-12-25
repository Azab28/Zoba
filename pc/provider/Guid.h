#pragma once
#include <windows.h>

// {FDBBD106-9417-481A-BB45-92E84580FD81}: how Windows finds this provider. scripts/install.ps1 uses the same value.
inline constexpr GUID CLSID_ZobaProvider = {0xfdbbd106, 0x9417, 0x481a,
    {0xbb, 0x45, 0x92, 0xe8, 0x45, 0x80, 0xfd, 0x81}};
