using System.Buffers.Binary;
using System.Security.Cryptography;

namespace Zoba.Core;

public enum ProviderMessage : ushort
{
    /// <summary>Provider to service: a sign-in screen is showing and can take a credential.</summary>
    Hello = 1,
    /// <summary>Service to provider: sign in with the enclosed credential.</summary>
    Unlock = 2,
    /// <summary>Provider to service: Windows took the credential.</summary>
    Submitted = 3,
    /// <summary>Provider to service: the NTSTATUS and sub-status Windows answered with.</summary>
    Result = 4,
}

/// <summary>
/// Frames on the pipe between the service and the lock-screen part: "ZOBA", version, type,
/// payload length, payload. All numbers are little-endian. provider/Protocol.h is the other half.
/// </summary>
public static class ProviderProtocol
{
    public const string PipeName = "zoba.provider";
    public const uint Magic = 0x41424F5A;
    public const ushort Version = 1;
    public const int HeaderSize = 12;
    public const int MaxPayload = 8192;

    public static async Task WriteAsync(
        Stream stream, ProviderMessage type, ReadOnlyMemory<byte> payload, CancellationToken cancel)
    {
        var frame = new byte[HeaderSize + payload.Length];
        try
        {
            BinaryPrimitives.WriteUInt32LittleEndian(frame, Magic);
            BinaryPrimitives.WriteUInt16LittleEndian(frame.AsSpan(4), Version);
            BinaryPrimitives.WriteUInt16LittleEndian(frame.AsSpan(6), (ushort)type);
            BinaryPrimitives.WriteInt32LittleEndian(frame.AsSpan(8), payload.Length);
            payload.Span.CopyTo(frame.AsSpan(HeaderSize));
            await stream.WriteAsync(frame, cancel);
            await stream.FlushAsync(cancel);
        }
        finally
        {
            CryptographicOperations.ZeroMemory(frame);
        }
    }

    /// <summary>Returns null when the other side closed the pipe between two frames.</summary>
    public static async Task<(ProviderMessage Type, byte[] Payload)?> ReadAsync(Stream stream, CancellationToken cancel)
    {
        var header = new byte[HeaderSize];
        int read = await stream.ReadAtLeastAsync(header, HeaderSize, throwOnEndOfStream: false, cancel);
        if (read == 0) return null;
        if (read < HeaderSize) throw new InvalidDataException("The frame header is cut short.");
        if (BinaryPrimitives.ReadUInt32LittleEndian(header) != Magic ||
            BinaryPrimitives.ReadUInt16LittleEndian(header.AsSpan(4)) != Version)
            throw new InvalidDataException("Not a Zoba frame.");
        int length = BinaryPrimitives.ReadInt32LittleEndian(header.AsSpan(8));
        if (length is < 0 or > MaxPayload) throw new InvalidDataException($"Bad payload length {length}.");
        var payload = new byte[length];
        await stream.ReadExactlyAsync(payload, cancel);
        return ((ProviderMessage)BinaryPrimitives.ReadUInt16LittleEndian(header.AsSpan(6)), payload);
    }
}
