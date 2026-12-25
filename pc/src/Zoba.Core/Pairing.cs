using System.Buffers.Text;
using System.Security.Cryptography;

namespace Zoba.Core;

/// <summary>Holds the one pairing code that may be showing on this computer's screen.</summary>
public sealed class PairingDesk(TimeSpan? lifetime = null)
{
    private const int MaxWrongTries = 5;
    private readonly TimeSpan _lifetime = lifetime ?? TimeSpan.FromMinutes(3);
    private readonly Lock _gate = new();
    private string? _secret;
    private DateTimeOffset _expires;
    private int _wrongTries;

    /// <summary>The time the code on screen runs out, or null when there is none.</summary>
    public DateTimeOffset? Expires
    {
        get { lock (_gate) return Valid ? _expires : null; }
    }

    /// <summary>Starts over with a new secret. An older code stops working.</summary>
    public string Open()
    {
        lock (_gate)
        {
            _secret = Base64Url.EncodeToString(RandomNumberGenerator.GetBytes(16));
            _expires = DateTimeOffset.UtcNow + _lifetime;
            _wrongTries = 0;
            return _secret;
        }
    }

    public void Close()
    {
        lock (_gate) _secret = null;
    }

    /// <summary>True once for the right secret. The code is used up by that.</summary>
    public bool Redeem(string secret)
    {
        lock (_gate)
        {
            if (!Valid) return false;
            var right = CryptographicOperations.FixedTimeEquals(
                System.Text.Encoding.UTF8.GetBytes(_secret!), System.Text.Encoding.UTF8.GetBytes(secret));
            if (right || ++_wrongTries >= MaxWrongTries) _secret = null;
            return right;
        }
    }

    private bool Valid => _secret is not null && DateTimeOffset.UtcNow < _expires;
}

/// <summary>What the QR code says: how to reach this computer, how to recognise it, and the one-time secret.</summary>
public static class PairingCode
{
    public static string Build(string pcName, HomeAddress address, int port, string pin, string secret) =>
        $"ZOBA1?n={Uri.EscapeDataString(pcName)}&a={address.Ip}&p={port}&m={address.Mac}&k={pin}&s={secret}";
}
