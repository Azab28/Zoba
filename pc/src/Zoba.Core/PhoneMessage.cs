using System.Text;

namespace Zoba.Core;

/// <summary>
/// What a phone and this computer say to each other: a first line "zoba1 type", then one
/// "name=value" line per field, in UTF-8. The phone's half is PhoneMessage.kt in android/core.
/// </summary>
public sealed class PhoneMessage(string type, params (string Name, string Value)[] fields)
{
    public const int MaxLength = 4096;
    private const string Version = "zoba1 ";

    public string Type { get; } = type;

    /// <summary>The value of a field, or empty when the message does not have it.</summary>
    public string this[string name] => fields.FirstOrDefault(field => field.Name == name).Value ?? "";

    public byte[] Encode()
    {
        var text = new StringBuilder(Version).Append(Type).Append('\n');
        foreach (var (name, value) in fields)
        {
            if (value.Any(char.IsControl)) throw new ArgumentException($"The field {name} holds a control character.");
            text.Append(name).Append('=').Append(value).Append('\n');
        }
        return Encoding.UTF8.GetBytes(text.ToString());
    }

    public static PhoneMessage Decode(ReadOnlySpan<byte> data)
    {
        string text;
        try { text = new UTF8Encoding(false, throwOnInvalidBytes: true).GetString(data); }
        catch (DecoderFallbackException e) { throw new InvalidDataException("The message is not UTF-8.", e); }

        var lines = text.Split('\n');
        if (!lines[0].StartsWith(Version, StringComparison.Ordinal) || lines[^1].Length != 0)
            throw new InvalidDataException("Not a Zoba message.");
        var parsed = new List<(string Name, string Value)>();
        foreach (var line in lines[1..^1])
        {
            var split = line.IndexOf('=');
            if (split <= 0 || line.Any(char.IsControl)) throw new InvalidDataException("Bad field.");
            var name = line[..split];
            // Two values for one name could be read differently by two readers.
            if (parsed.Any(field => field.Name == name)) throw new InvalidDataException($"Repeated field {name}.");
            parsed.Add((name, line[(split + 1)..]));
        }
        return new PhoneMessage(lines[0][Version.Length..], [.. parsed]);
    }

    public Task WriteAsync(Stream stream, CancellationToken cancel) => Frames.WriteAsync(stream, Encode(), cancel);

    public static async Task<PhoneMessage> ReadAsync(Stream stream, CancellationToken cancel) =>
        Decode(await Frames.ReadAsync(stream, MaxLength, cancel));
}
