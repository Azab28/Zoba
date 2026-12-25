using System.Security.Cryptography;

namespace Zoba.Core;

/// <summary>Named secrets that only the service can read back.</summary>
public interface ISecretStore
{
    byte[]? Load(string name);
    void Save(string name, ReadOnlySpan<byte> secret);
    void Delete(string name);
    /// <summary>Removes everything, for uninstalling.</summary>
    void DeleteAll();
}

public interface ICredentialStore
{
    void Save(Credential credential);
    Credential? Load();
    void Delete();
}

public sealed class CredentialStore(ISecretStore secrets) : ICredentialStore
{
    private const string Name = "Credential";

    public void Save(Credential credential)
    {
        var plain = credential.Encode();
        try { secrets.Save(Name, plain); }
        finally { CryptographicOperations.ZeroMemory(plain); }
    }

    public Credential? Load()
    {
        var plain = secrets.Load(Name);
        if (plain is null) return null;
        try { return Credential.Decode(plain); }
        finally { CryptographicOperations.ZeroMemory(plain); }
    }

    public void Delete() => secrets.Delete(Name);
}
