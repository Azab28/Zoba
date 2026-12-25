using System.Buffers.Binary;
using System.Text.Json;
using System.Text.Json.Serialization;

namespace Zoba.Core;

/// <summary>A little-endian length, then that many bytes. Used on the control pipe and with phones.</summary>
public static class Frames
{
    private static readonly JsonSerializerOptions Json = new() { Converters = { new JsonStringEnumConverter() } };

    public static async Task WriteAsync(Stream stream, ReadOnlyMemory<byte> frame, CancellationToken cancel)
    {
        var length = new byte[4];
        BinaryPrimitives.WriteInt32LittleEndian(length, frame.Length);
        await stream.WriteAsync(length, cancel);
        await stream.WriteAsync(frame, cancel);
        await stream.FlushAsync(cancel);
    }

    public static async Task<byte[]> ReadAsync(Stream stream, int maxLength, CancellationToken cancel)
    {
        var header = new byte[4];
        await stream.ReadExactlyAsync(header, cancel);
        int length = BinaryPrimitives.ReadInt32LittleEndian(header);
        if (length < 0 || length > maxLength) throw new InvalidDataException($"Bad frame length {length}.");
        var frame = new byte[length];
        await stream.ReadExactlyAsync(frame, cancel);
        return frame;
    }

    public static byte[] ToJson<T>(T value) => JsonSerializer.SerializeToUtf8Bytes(value, Json);

    public static T FromJson<T>(ReadOnlySpan<byte> json) =>
        JsonSerializer.Deserialize<T>(json, Json) ?? throw new InvalidDataException("Empty message.");
}
