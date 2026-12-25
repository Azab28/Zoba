using System.Security.AccessControl;
using System.Security.Cryptography;
using System.Security.Principal;
using System.Text;
using Microsoft.Win32;
using Zoba.Core;

namespace Zoba.Service;

/// <summary>
/// Keeps secrets encrypted with the service account's own Windows key (DPAPI), under a registry
/// key only SYSTEM may open. An administrator can still get to them by acting as SYSTEM.
/// </summary>
internal sealed class RegistrySecretStore : ISecretStore
{
    private const string ParentPath = @"SOFTWARE\Zoba";
    private const string KeyPath = ParentPath + @"\Service";

    public byte[]? Load(string name)
    {
        using var key = Registry.LocalMachine.OpenSubKey(KeyPath);
        return key?.GetValue(name) is byte[] sealedData
            ? ProtectedData.Unprotect(sealedData, Purpose(name), DataProtectionScope.CurrentUser)
            : null;
    }

    public void Save(string name, ReadOnlySpan<byte> secret)
    {
        var sealedData = ProtectedData.Protect(secret, DataProtectionScope.CurrentUser, Purpose(name));
        using var key = OpenOwnKey();
        key.SetValue(name, sealedData, RegistryValueKind.Binary);
    }

    public void Delete(string name)
    {
        using var key = Registry.LocalMachine.OpenSubKey(KeyPath, writable: true);
        key?.DeleteValue(name, throwOnMissingValue: false);
    }

    /// <summary>Takes the whole key away: an administrator could not remove it when uninstalling.</summary>
    public void DeleteAll() => Registry.LocalMachine.DeleteSubKey(KeyPath, throwOnMissingSubKey: false);

    /// <summary>Bound to the name, so one secret cannot be passed off as another.</summary>
    private static byte[] Purpose(string name) => Encoding.UTF8.GetBytes($"Zoba {name} v1");

    private static RegistryKey OpenOwnKey()
    {
        // Made on its own first, so the strict rules below stay off the parent.
        Registry.LocalMachine.CreateSubKey(ParentPath).Dispose();
        var security = new RegistrySecurity();
        security.SetAccessRuleProtection(isProtected: true, preserveInheritance: false);
        security.AddAccessRule(new RegistryAccessRule(
            new SecurityIdentifier(WellKnownSidType.LocalSystemSid, null), RegistryRights.FullControl,
            InheritanceFlags.ContainerInherit, PropagationFlags.None, AccessControlType.Allow));
        // Only an administrator could have made this key earlier, so an existing one is trusted.
        return Registry.LocalMachine.CreateSubKey(KeyPath, RegistryKeyPermissionCheck.ReadWriteSubTree, security);
    }
}
