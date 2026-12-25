using System.Runtime.InteropServices;
using System.Security.Cryptography;
using System.Security.Principal;
using Microsoft.Win32.SafeHandles;
using Zoba.Core;

namespace Zoba.Service;

internal sealed partial class WindowsCredentialValidator : ICredentialValidator
{
    private const int LogonInteractive = 2;
    private const int ProviderDefault = 0;

    public string? FindSid(string domain, string user, ReadOnlySpan<char> password)
    {
        var terminated = new char[password.Length + 1];
        try
        {
            password.CopyTo(terminated);
            if (!LogonUser(user, domain.Length == 0 ? "." : domain, terminated, LogonInteractive, ProviderDefault, out var token))
                return null;
            using (token)
            using (var identity = new WindowsIdentity(token.DangerousGetHandle()))
                return identity.User?.Value;
        }
        finally
        {
            CryptographicOperations.ZeroMemory(MemoryMarshal.AsBytes(terminated.AsSpan()));
        }
    }

    [LibraryImport("advapi32.dll", EntryPoint = "LogonUserW", SetLastError = true, StringMarshalling = StringMarshalling.Utf16)]
    [return: MarshalAs(UnmanagedType.Bool)]
    private static partial bool LogonUser(
        string user, string domain, [In] char[] password, int logonType, int logonProvider, out SafeAccessTokenHandle token);
}
