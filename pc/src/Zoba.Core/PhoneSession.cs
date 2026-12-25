using System.Buffers.Text;
using System.Security.Cryptography;
using System.Text;
using Microsoft.Extensions.Logging;

namespace Zoba.Core;

/// <summary>
/// One conversation with a phone, on a channel that is already encrypted and proves this computer.
/// <code>
/// pair:   secret, name, tap, finger, old  -> paired: phone, name     | refused: why
/// hello:  phone                           -> state: lock, ready, nonce, away | refused: why
/// unlock: key, path, sig                  -> result: outcome         | refused: why
/// </code>
/// </summary>
public sealed class PhoneSession(
    PcIdentity identity, PhoneBook phones, PairingDesk desk, UnlockBroker broker, ICredentialStore credentials,
    RequestLog log, ILogger<PhoneSession> logger)
{
    public const string FingerKey = "finger";
    public const string TapKey = "tap";
    /// <summary>The request came over the home network.</summary>
    public const string HomePath = "home";
    /// <summary>The request came through Zoba Host, from anywhere. Only the finger key may use it.</summary>
    public const string AwayPath = "away";

    private static readonly TimeSpan FirstMessage = TimeSpan.FromSeconds(10);
    /// <summary>Long enough to find the fingerprint sensor.</summary>
    private static readonly TimeSpan NonceLifetime = TimeSpan.FromSeconds(60);

    public async Task ServeAsync(Stream stream, CancellationToken cancel)
    {
        var first = await ReadAsync(stream, FirstMessage, cancel);
        var answer = first.Type switch
        {
            "pair" => Pair(first),
            "hello" => null,
            _ => throw new InvalidDataException("Unexpected message."),
        };
        await (answer?.WriteAsync(stream, cancel) ?? GreetAsync(stream, first["phone"], cancel));
    }

    /// <summary>What the phone signs. Every value is one this side already knows or has just checked.</summary>
    public static byte[] SignedText(string pin, string phoneId, string key, string path, string nonce) =>
        Encoding.UTF8.GetBytes($"zoba1 unlock\npc={pin}\nphone={phoneId}\nkey={key}\npath={path}\nnonce={nonce}\n");

    private PhoneMessage Pair(PhoneMessage request)
    {
        if (!desk.Redeem(request["secret"]))
        {
            log.Add(LogAction.Rejected);
            logger.LogWarning("A phone tried to pair with a wrong or expired code.");
            return Refused("code");
        }
        var finger = request["finger"];
        Phone phone;
        try
        {
            phone = phones.Add(
                request["name"], Base64Url.DecodeFromChars(request["tap"]),
                finger.Length == 0 ? null : Base64Url.DecodeFromChars(finger), request["old"]);
        }
        catch (FormatException e) { throw new InvalidDataException("Bad key text.", e); }
        log.Add(LogAction.PhonePaired, phone.Name);
        logger.LogInformation("Paired the phone {Phone}.", phone.Name);
        return new PhoneMessage("paired", ("phone", phone.Id), ("name", Environment.MachineName));
    }

    private async Task GreetAsync(Stream stream, string phoneId, CancellationToken cancel)
    {
        if (phones.Find(phoneId) is not { } phone)
        {
            await RefuseUnpairedAsync(stream, cancel);
            return;
        }

        var nonce = Base64Url.EncodeToString(RandomNumberGenerator.GetBytes(32));
        await new PhoneMessage(
            "state", ("lock", broker.ScreenIsWaiting ? "locked" : "open"), ("ready", Readiness()), ("nonce", nonce),
            ("away", FingerKey))
            .WriteAsync(stream, cancel);

        PhoneMessage request;
        try { request = await ReadAsync(stream, NonceLifetime, cancel); }
        catch (EndOfStreamException) { return; } // It only wanted to know the state.
        if (request.Type != "unlock") throw new InvalidDataException("Expected an unlock request.");

        // It may have been removed on this computer while it waited for the finger.
        if (phones.Find(phoneId) is null)
        {
            await RefuseUnpairedAsync(stream, cancel);
            return;
        }
        if (!IsSigned(request, phone, nonce))
        {
            log.Add(LogAction.Rejected, phone.Name);
            logger.LogWarning("Refused an unlock request with a bad signature, sent as {Phone}.", phone.Name);
            await Refused("signature").WriteAsync(stream, cancel);
            return;
        }

        var outcome = await broker.UnlockAsync(phone.Name, cancel);
        log.Add(
            request["path"] == AwayPath ? LogAction.UnlockFromOutside
            : request["key"] == FingerKey ? LogAction.UnlockWithFinger : LogAction.UnlockWithTap,
            phone.Name, outcome);
        phones.Used(phone.Id);
        await new PhoneMessage("result", ("outcome", Word(outcome))).WriteAsync(stream, cancel);
    }

    private Task RefuseUnpairedAsync(Stream stream, CancellationToken cancel)
    {
        log.Add(LogAction.Rejected);
        return Refused("unpaired").WriteAsync(stream, cancel);
    }

    private string Readiness()
    {
        if (broker.PasswordRefused) return Word(UnlockOutcome.WrongPassword);
        using var credential = credentials.Load();
        return credential is null ? Word(UnlockOutcome.NoCredential) : "yes";
    }

    private bool IsSigned(PhoneMessage request, Phone phone, string nonce)
    {
        var publicKey = request["key"] switch { FingerKey => phone.FingerKey, TapKey => phone.TapKey, _ => null };
        var allowed = request["path"] == HomePath || (request["path"] == AwayPath && request["key"] == FingerKey);
        if (publicKey is null || !allowed) return false;
        using var key = ECDsa.Create();
        key.ImportSubjectPublicKeyInfo(publicKey, out _);
        try
        {
            return key.VerifyData(
                SignedText(identity.Pin, phone.Id, request["key"], request["path"], nonce),
                Base64Url.DecodeFromChars(request["sig"]), HashAlgorithmName.SHA256, DSASignatureFormat.Rfc3279DerSequence);
        }
        catch (Exception e) when (e is FormatException or CryptographicException)
        {
            return false;
        }
    }

    private static string Word(UnlockOutcome outcome) => outcome switch
    {
        UnlockOutcome.Unlocked => "unlocked",
        UnlockOutcome.NotLocked => "not-locked",
        UnlockOutcome.NoCredential => "no-password",
        UnlockOutcome.WrongPassword => "password-refused",
        UnlockOutcome.Refused => "windows-refused",
        _ => "timed-out",
    };

    private static PhoneMessage Refused(string why) => new("refused", ("why", why));

    private static async Task<PhoneMessage> ReadAsync(Stream stream, TimeSpan limit, CancellationToken cancel)
    {
        using var timer = CancellationTokenSource.CreateLinkedTokenSource(cancel);
        timer.CancelAfter(limit);
        return await PhoneMessage.ReadAsync(stream, timer.Token);
    }
}
