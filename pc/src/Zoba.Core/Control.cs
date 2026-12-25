using System.Security.Cryptography;
using Microsoft.Extensions.Logging;

namespace Zoba.Core;

public enum ControlCommand
{
    Overview, SaveCredential, ForgetCredential, TestUnlock, OpenPairing, ClosePairing, RemovePhone, Erase,
}

public sealed record ControlRequest(ControlCommand Command, int DelaySeconds = 0, string? PhoneId = null);

public enum ControlError { None, WrongPassword, NoPassword, BadDelay, NoNetwork, UnknownPhone, Failed }

/// <param name="PairingCode">The text for the QR code. Only in the answer to OpenPairing.</param>
public sealed record ControlResponse(ControlError Error = ControlError.None, Overview? Overview = null, string? PairingCode = null)
{
    public bool Ok => Error == ControlError.None;
}

public sealed record Overview(
    string? Account, bool PasswordRefused, bool ScreenIsWaiting, bool TestIsRunning, DateTimeOffset? PairingExpires,
    IReadOnlyList<PhoneSummary> Phones, IReadOnlyList<LogEntry> Log);

public sealed record PhoneSummary(string Id, string Name, bool HasFinger, DateTimeOffset PairedAt, DateTimeOffset? LastUsed);

public static class ControlProtocol
{
    public const string PipeName = "zoba.control";
    private const int MaxFrame = 64 * 1024;

    public static Task WriteAsync<T>(Stream stream, T value, CancellationToken cancel) =>
        Frames.WriteAsync(stream, Frames.ToJson(value), cancel);

    public static async Task<T> ReadAsync<T>(Stream stream, CancellationToken cancel) =>
        Frames.FromJson<T>(await Frames.ReadAsync(stream, MaxFrame, cancel));

    /// <summary>The encoded credential that follows a SaveCredential request.</summary>
    public static Task<byte[]> ReadSecretAsync(Stream stream, CancellationToken cancel) =>
        Frames.ReadAsync(stream, MaxFrame, cancel);
}

/// <summary>Answers the settings programs. The pipe itself only lets administrators connect.</summary>
public sealed class ControlHandler(
    UnlockBroker broker, ICredentialStore credentials, ICredentialValidator validator, ISecretStore secrets,
    PcIdentity identity, PhoneBook phones, PairingDesk desk, RequestLog log, ILogger<ControlHandler> logger,
    Func<HomeAddress?>? findAddress = null, int port = PhoneServer.DefaultPort)
{
    public const int MaxDelaySeconds = 120;
    private static readonly TimeSpan WaitForScreen = TimeSpan.FromSeconds(30);
    private readonly Func<HomeAddress?> _findAddress = findAddress ?? HomeAddress.Find;
    private volatile bool _testIsRunning;

    /// <summary>Handles one request. <paramref name="serviceLifetime"/> bounds a test that outlives the connection.</summary>
    public async Task HandleAsync(Stream stream, CancellationToken serviceLifetime)
    {
        var request = await ControlProtocol.ReadAsync<ControlRequest>(stream, serviceLifetime);
        ControlResponse response;
        try
        {
            response = request.Command switch
            {
                ControlCommand.Overview => new(Overview: Look()),
                ControlCommand.SaveCredential => Save(await ControlProtocol.ReadSecretAsync(stream, serviceLifetime)),
                ControlCommand.ForgetCredential => Forget(),
                ControlCommand.TestUnlock => StartTest(request.DelaySeconds, serviceLifetime),
                ControlCommand.OpenPairing => OpenPairing(),
                ControlCommand.ClosePairing => ClosePairing(),
                ControlCommand.RemovePhone => RemovePhone(request.PhoneId ?? ""),
                ControlCommand.Erase => Erase(),
                _ => new(ControlError.Failed),
            };
        }
        catch (Exception e) when (e is not OperationCanceledException)
        {
            logger.LogError(e, "Control command {Command} failed.", request.Command);
            response = new(ControlError.Failed);
        }
        await ControlProtocol.WriteAsync(stream, response, serviceLifetime);
    }

    private Overview Look()
    {
        using var credential = credentials.Load();
        return new Overview(
            credential?.Account, broker.PasswordRefused, broker.ScreenIsWaiting, _testIsRunning, desk.Expires,
            [.. phones.All.Select(phone => new PhoneSummary(
                phone.Id, phone.Name, phone.FingerKey is not null, phone.PairedAt, phone.LastUsed))],
            log.Entries);
    }

    private ControlResponse Save(byte[] frame)
    {
        try
        {
            // The tool cannot know the SID; it sends a placeholder and the validator supplies the real one.
            using var typed = Credential.Decode(frame);
            var sid = validator.FindSid(typed.Domain, typed.User, typed.Password);
            if (sid is null) return new(ControlError.WrongPassword);
            using var credential = new Credential(sid, typed.Domain, typed.User, typed.Password);
            credentials.Save(credential);
            broker.CredentialChanged();
            log.Add(LogAction.PasswordSaved, credential.Account);
            logger.LogInformation("Saved the credential for {Account}.", credential.Account);
            return new();
        }
        finally
        {
            CryptographicOperations.ZeroMemory(frame);
        }
    }

    private ControlResponse Forget()
    {
        credentials.Delete();
        log.Add(LogAction.PasswordDeleted);
        logger.LogInformation("Deleted the stored credential.");
        return new();
    }

    private ControlResponse OpenPairing()
    {
        if (_findAddress() is not { } address) return new(ControlError.NoNetwork);
        return new(PairingCode: PairingCode.Build(Environment.MachineName, address, port, identity.Pin, desk.Open()));
    }

    private ControlResponse ClosePairing()
    {
        desk.Close();
        return new();
    }

    private ControlResponse RemovePhone(string id)
    {
        var name = phones.Find(id)?.Name;
        if (name is null || !phones.Remove(id)) return new(ControlError.UnknownPhone);
        log.Add(LogAction.PhoneRemoved, name);
        logger.LogInformation("Removed the phone {Phone}.", name);
        return new();
    }

    /// <summary>For the uninstaller, which stops the service right after.</summary>
    private ControlResponse Erase()
    {
        secrets.DeleteAll();
        logger.LogInformation("Deleted the password, the phones and this computer's key.");
        return new();
    }

    private ControlResponse StartTest(int delaySeconds, CancellationToken serviceLifetime)
    {
        if (delaySeconds is < 0 or > MaxDelaySeconds) return new(ControlError.BadDelay);
        using (var credential = credentials.Load())
            if (credential is null) return new(ControlError.NoPassword);

        _testIsRunning = true;
        _ = Task.Run(async () =>
        {
            try
            {
                await Task.Delay(TimeSpan.FromSeconds(delaySeconds), serviceLifetime);
                var deadline = DateTime.UtcNow + WaitForScreen;
                while (!broker.ScreenIsWaiting && DateTime.UtcNow < deadline)
                    await Task.Delay(250, serviceLifetime);
                log.Add(LogAction.UnlockTest, "", await broker.UnlockAsync("local test", serviceLifetime));
            }
            catch (OperationCanceledException) { }
            catch (Exception e)
            {
                logger.LogError(e, "The unlock test failed.");
            }
            finally { _testIsRunning = false; }
        }, CancellationToken.None);
        return new();
    }
}
