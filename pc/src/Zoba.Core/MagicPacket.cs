namespace Zoba.Core;

/// <summary>The Wake-on-LAN signal. The network card listens for it while the computer is off, and Zoba while it is on.</summary>
public static class MagicPacket
{
    private const int CardLength = 6;
    private const int Repeats = 16;

    /// <returns>The network card it is for, as twelve hexadecimal digits, or null when this is something else.</returns>
    public static string? Target(ReadOnlySpan<byte> data)
    {
        if (data.Length != CardLength + Repeats * CardLength || data[..CardLength].ContainsAnyExcept((byte)0xFF)) return null;
        var card = data.Slice(CardLength, CardLength);
        for (var at = 2 * CardLength; at < data.Length; at += CardLength)
            if (!data.Slice(at, CardLength).SequenceEqual(card)) return null;
        return Convert.ToHexString(card);
    }
}
