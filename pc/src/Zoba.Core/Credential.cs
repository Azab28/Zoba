using System.Buffers.Binary;
using System.Runtime.InteropServices;
using System.Security.Cryptography;

namespace Zoba.Core;

/// <summary>The Windows account to sign in with. Dispose it to wipe the password from memory.</summary>
public sealed class Credential : IDisposable
{
    private const int MaxFieldChars = 512;
    private readonly char[] _password;

    public Credential(string sid, string domain, string user, ReadOnlySpan<char> password)
    {
        if (sid.Length is 0 or > MaxFieldChars || user.Length is 0 or > MaxFieldChars ||
            domain.Length > MaxFieldChars || password.Length > MaxFieldChars)
            throw new ArgumentException("A credential field is missing or too long.");
        Sid = sid;
        Domain = domain;
        User = user;
        _password = password.ToArray();
    }

    public string Sid { get; }
    public string Domain { get; }
    public string User { get; }
    public ReadOnlySpan<char> Password => _password;
    public string Account => Domain.Length == 0 ? User : $@"{Domain}\{User}";

    /// <summary>
    /// SID, domain, user, password. Each is a little-endian character count, then UTF-16LE text.
    /// The lock-screen part reads the same layout. The caller wipes the returned array.
    /// </summary>
    public byte[] Encode()
    {
        var buffer = new byte[4 * sizeof(ushort) + 2 * (Sid.Length + Domain.Length + User.Length + _password.Length)];
        var rest = buffer.AsSpan();
        Write(ref rest, Sid);
        Write(ref rest, Domain);
        Write(ref rest, User);
        Write(ref rest, _password);
        return buffer;
    }

    public static Credential Decode(ReadOnlySpan<byte> data)
    {
        var sid = Read(ref data).ToString();
        var domain = Read(ref data).ToString();
        var user = Read(ref data).ToString();
        var password = Read(ref data);
        if (!data.IsEmpty) throw new InvalidDataException("Unexpected data after the credential.");
        return new Credential(sid, domain, user, password);
    }

    public void Dispose() => CryptographicOperations.ZeroMemory(MemoryMarshal.AsBytes(_password.AsSpan()));

    private static void Write(ref Span<byte> target, ReadOnlySpan<char> text)
    {
        BinaryPrimitives.WriteUInt16LittleEndian(target, (ushort)text.Length);
        MemoryMarshal.AsBytes(text).CopyTo(target[2..]);
        target = target[(2 + 2 * text.Length)..];
    }

    private static ReadOnlySpan<char> Read(ref ReadOnlySpan<byte> source)
    {
        if (source.Length < 2) throw new InvalidDataException("The credential is cut short.");
        int bytes = 2 * BinaryPrimitives.ReadUInt16LittleEndian(source);
        if (source.Length < 2 + bytes) throw new InvalidDataException("The credential is cut short.");
        var text = MemoryMarshal.Cast<byte, char>(source.Slice(2, bytes));
        source = source[(2 + bytes)..];
        return text;
    }
}

/// <summary>Checks a password with Windows before it is stored, and returns the account's SID.</summary>
public interface ICredentialValidator
{
    string? FindSid(string domain, string user, ReadOnlySpan<char> password);
}
