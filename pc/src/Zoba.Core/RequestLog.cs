namespace Zoba.Core;

public enum LogAction
{
    UnlockWithFinger, UnlockWithTap, UnlockTest, PhonePaired, PhoneRemoved, PasswordSaved, PasswordDeleted, Rejected,
    UnlockFromOutside, Lock, Sleep, ShutDown,
}

/// <param name="Outcome">Only for the unlock actions.</param>
public sealed record LogEntry(DateTimeOffset At, LogAction Action, string Who = "", UnlockOutcome? Outcome = null);

/// <summary>The last requests, for the settings screen. The Windows event log keeps the longer record.</summary>
public sealed class RequestLog
{
    private const string Name = "Log";
    private const int Kept = 50;
    private static readonly TimeSpan QuietAfterRejection = TimeSpan.FromMinutes(1);
    private readonly ISecretStore _secrets;
    private readonly Lock _gate = new();
    private readonly List<LogEntry> _entries;

    public RequestLog(ISecretStore secrets)
    {
        _secrets = secrets;
        _entries = secrets.Load(Name) is { } saved ? Frames.FromJson<List<LogEntry>>(saved) : [];
    }

    /// <summary>Newest first.</summary>
    public IReadOnlyList<LogEntry> Entries
    {
        get { lock (_gate) return [.. _entries]; }
    }

    public void Add(LogAction action, string who = "", UnlockOutcome? outcome = null)
    {
        lock (_gate)
        {
            var now = DateTimeOffset.UtcNow;
            // Anyone on the network can be rejected as often as they like. That must not push real entries out.
            if (action == LogAction.Rejected &&
                _entries.Find(entry => entry.Action == LogAction.Rejected) is { } last && now - last.At < QuietAfterRejection)
                return;
            _entries.Insert(0, new LogEntry(now, action, who, outcome));
            if (_entries.Count > Kept) _entries.RemoveRange(Kept, _entries.Count - Kept);
            _secrets.Save(Name, Frames.ToJson(_entries));
        }
    }
}
