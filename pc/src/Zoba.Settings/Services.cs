using System.IO;
using System.Net;
using Zoba.Core;

namespace Zoba.Settings;

/// <summary>The Zoba service, or a stand-in for it.</summary>
internal interface IService
{
    /// <returns>Null when the service cannot be reached.</returns>
    Task<ControlResponse?> AskAsync(ControlRequest request);

    /// <summary>Saves the password of the account this program runs as.</summary>
    Task<ControlResponse?> SavePasswordAsync(ReadOnlyMemory<char> password);
}

internal sealed class PipeService : IService
{
    public Task<ControlResponse?> AskAsync(ControlRequest request) => OrNull(ControlClient.AskAsync(request));
    public Task<ControlResponse?> SavePasswordAsync(ReadOnlyMemory<char> password) => OrNull(ControlClient.SavePasswordAsync(password));

    private static async Task<ControlResponse?> OrNull(Task<ControlResponse> asking)
    {
        try { return await asking; }
        catch (Exception e) when (e is TimeoutException or IOException or UnauthorizedAccessException or OperationCanceledException)
        {
            return null;
        }
    }
}

/// <summary>Behaves like the service, with made-up data that lives only in this window.</summary>
internal sealed class DemoService : IService
{
    private static readonly TimeSpan PhoneAppearsAfter = TimeSpan.FromSeconds(6);
    /// <summary>As long as a real one, so the picture looks the same. There is no such computer.</summary>
    private static readonly string MadeUpCode = PairingCode.Build(
        "DEMO-PC", new HomeAddress(IPAddress.Parse("192.0.2.1"), "020000000001"), PhoneServer.DefaultPort, new string('A', 43), new string('A', 22));

    private readonly List<PhoneSummary> _phones = [];
    private readonly List<LogEntry> _log = [];
    private string? _account;
    private DateTimeOffset? _pairingOpened;
    private DateTimeOffset? _testEnds;

    /// <param name="filled">Starts as a computer that has been in use for a while.</param>
    public DemoService(bool filled = false)
    {
        if (!filled) return;
        var now = DateTimeOffset.Now;
        _account = @"DEMO-PC\Demo";
        _phones.Add(new PhoneSummary("1", "Pixel 9", true, now.AddDays(-12), now.AddMinutes(-20)));
        _phones.Add(new PhoneSummary("2", "Galaxy A35", false, now.AddDays(-3), null));
        _log.AddRange([
            new(now.AddMinutes(-20), LogAction.UnlockWithFinger, "Pixel 9", UnlockOutcome.Unlocked),
            new(now.AddHours(-3), LogAction.Rejected),
            new(now.AddDays(-1), LogAction.UnlockWithTap, "Pixel 9", UnlockOutcome.NotLocked),
            new(now.AddDays(-3), LogAction.PhonePaired, "Galaxy A35"),
            new(now.AddDays(-12), LogAction.PasswordSaved, _account),
        ]);
    }

    public Task<ControlResponse?> AskAsync(ControlRequest request) => Task.FromResult<ControlResponse?>(Answer(request));

    public Task<ControlResponse?> SavePasswordAsync(ReadOnlyMemory<char> password)
    {
        _account = @"DEMO-PC\Demo";
        Note(LogAction.PasswordSaved, _account);
        return Task.FromResult<ControlResponse?>(new());
    }

    private ControlResponse Answer(ControlRequest request)
    {
        var now = DateTimeOffset.Now;
        switch (request.Command)
        {
            case ControlCommand.Overview:
                if (now - _pairingOpened > PhoneAppearsAfter)
                {
                    _pairingOpened = null;
                    _phones.Add(new PhoneSummary(Guid.NewGuid().ToString(), "Pixel 9", true, now, null));
                    Note(LogAction.PhonePaired, "Pixel 9");
                }
                if (now > _testEnds)
                {
                    _testEnds = null;
                    Note(LogAction.UnlockTest, "", UnlockOutcome.NotLocked);
                }
                return new(Overview: new Overview(
                    _account, false, false, _testEnds is not null, _pairingOpened?.AddMinutes(3), [.. _phones], [.. _log]));
            case ControlCommand.ForgetCredential:
                _account = null;
                Note(LogAction.PasswordDeleted);
                break;
            case ControlCommand.TestUnlock:
                if (_account is null) return new(ControlError.NoPassword);
                _testEnds = now.AddSeconds(request.DelaySeconds);
                break;
            case ControlCommand.OpenPairing:
                _pairingOpened = now;
                return new(PairingCode: MadeUpCode);
            case ControlCommand.ClosePairing:
                _pairingOpened = null;
                break;
            case ControlCommand.RemovePhone when _phones.Find(phone => phone.Id == request.PhoneId) is { } removed:
                _phones.Remove(removed);
                Note(LogAction.PhoneRemoved, removed.Name);
                break;
        }
        return new();
    }

    private void Note(LogAction action, string who = "", UnlockOutcome? outcome = null) =>
        _log.Insert(0, new LogEntry(DateTimeOffset.Now, action, who, outcome));
}
