using System.Collections.ObjectModel;
using System.ComponentModel;
using System.Runtime.CompilerServices;
using System.Windows.Input;
using System.Windows.Media;
using Zoba.Core;

namespace Zoba.Settings;

internal enum Mood { Ready, Todo, Problem }

internal sealed class MainViewModel(IService service, IComputer computer, IUpdates updates, bool isDemo = false) : Observable
{
    private const string Designer = "Azab";
    private const int TestDelaySeconds = 15;
    private Overview? _overview;
    private HashSet<string> _phonesBeforePairing = [];
    private bool _refreshing;

    public bool IsDemo { get; } = isDemo;

    public IReadOnlyList<Language> Languages => Texts.Languages;
    public Language Language
    {
        get => Texts.Language;
        set
        {
            Texts.Use(value);
            if (!IsDemo) Texts.Remember();
            // What was put together in the old language goes, and what still matters comes back in the new one.
            (PasswordError, PairingNote, TestText) = ("", "", "");
            UpdateNote = "";
            Phones.Clear();
            Log.Clear();
            Show(_overview);
            ShowNewVersion();
            Changed(nameof(Accents), nameof(Accent), nameof(VersionText), nameof(DesignerText));
        }
    }

    // How the window looks. The list is a new one each time, so that the names in it are read again.
    public IReadOnlyList<Accent> Accents => [.. Accent.All];
    public Accent Accent { get => Settings.Look.Accent; set => UseLook(Brightness, value); }
    public Brightness Brightness { get => Settings.Look.Brightness; set => UseLook(value, Accent); }

    // This version, and a newer one.
    public string VersionText => Texts.Get("Version", Releases.Installed);
    public string DesignerText => Texts.Get("DesignedBy", Designer);
    public bool HasNewVersion { get; private set => Set(ref field, value); }
    public string NewVersion { get; private set => Set(ref field, value); } = "";
    public string UpdateNote { get; private set => Set(ref field, value); } = "";
    public bool TellsAboutUpdates { get => updates.IsOn; set => updates.IsOn = value; }

    // The line at the top: is everything set up, and if not, what is next.
    public string Headline { get; private set => Set(ref field, value); } = "";
    public string HeadlineDetail { get; private set => Set(ref field, value); } = "";
    public Mood Mood { get; private set => Set(ref field, value); } = Mood.Todo;
    public bool IsConnected { get; private set => Set(ref field, value); }

    // The Windows password.
    public string PasswordText { get; private set => Set(ref field, value); } = "";
    public bool HasPassword { get; private set => Set(ref field, value); }
    public bool IsEditingPassword { get; private set => Set(ref field, value); }
    public string PasswordError { get; private set => Set(ref field, value); } = "";
    public bool IsSavingPassword { get; private set => Set(ref field, value); }

    // Phones and pairing.
    public ObservableCollection<PhoneRow> Phones { get; } = [];
    public bool HasNoPhones { get; private set => Set(ref field, value); } = true;
    public ImageSource? PairingQr { get; private set => Set(ref field, value); }
    public string PairingLeft { get; private set => Set(ref field, value); } = "";
    public string PairingNote { get; private set => Set(ref field, value); } = "";

    // Turning the computer on from the phone.
    public bool FastStartupIsOn { get; private set => Set(ref field, value); }
    public string FastStartupText { get; private set => Set(ref field, value); } = "";
    public string BiosText { get; private set => Set(ref field, value); } = "";
    public IReadOnlyList<BiosSetting> BiosSettings { get; } = BiosSetting.For(computer.Maker);

    // Trying it out, and what happened lately.
    public string TestText { get; private set => Set(ref field, value); } = "";
    public bool CanTest { get; private set => Set(ref field, value); }
    public ObservableCollection<LogRow> Log { get; } = [];
    public bool HasNoLog { get; private set => Set(ref field, value); } = true;

    public ICommand EditPassword => new Command(() => (IsEditingPassword, PasswordError) = (true, ""));
    public ICommand CancelPassword => new Command(() => (IsEditingPassword, PasswordError) = (false, ""));
    public ICommand ForgetPassword => new Command(async () =>
    {
        var response = await service.AskAsync(new(ControlCommand.ForgetCredential));
        PasswordError = response is { Ok: true } ? "" : Texts.Error(response);
        await RefreshAsync();
    });
    public ICommand OpenPairing => new Command(OpenPairingAsync);
    public ICommand ClosePairing => new Command(async () =>
    {
        PairingQr = null;
        await service.AskAsync(new(ControlCommand.ClosePairing));
    });
    public ICommand TurnOffFastStartup => new Command(() =>
    {
        computer.FastStartup = false;
        ShowWaking();
    });
    public ICommand Test => new Command(async () =>
    {
        var response = await service.AskAsync(new(ControlCommand.TestUnlock, TestDelaySeconds));
        TestText = response is { Ok: true }
            ? Texts.Get("TestRunning", TestDelaySeconds)
            : Texts.Error(response);
        await RefreshAsync();
    });

    public ICommand Look => new Command(async () =>
    {
        UpdateNote = Texts.Get("UpdateChecking");
        var reached = await updates.LookAsync();
        ShowNewVersion();
        UpdateNote = !reached ? Texts.Get("UpdateFailed") : HasNewVersion ? "" : Texts.Get("UpdateNone");
    });
    public ICommand Download => new Command(() => computer.Browse(Releases.Setup(updates.Newest!)));
    public ICommand ShowNews => new Command(() => computer.Browse(Releases.Page(updates.Newest!)));
    public ICommand ShowProject => new Command(() => computer.Browse(Releases.Project));
    public ICommand ShowVersions => new Command(() => computer.Browse(Releases.All));
    public ICommand ReportBug => new Command(() => computer.Browse(Releases.Report()));

    /// <summary>Looks for a newer version, unless that was done today or nobody wants it.</summary>
    public async Task LookIfDueAsync()
    {
        ShowNewVersion();
        if (!updates.IsOn || updates.LookedToday) return;
        await updates.LookAsync();
        ShowNewVersion();
    }

    private void ShowNewVersion()
    {
        HasNewVersion = updates.Newest > Releases.Installed;
        NewVersion = HasNewVersion ? Texts.Get("UpdateReady", updates.Newest!) : "";
    }

    private void UseLook(Brightness brightness, Accent? accent)
    {
        // The list has nothing chosen for a moment when it gets its new names.
        if (accent is null || (brightness, accent) == (Brightness, Accent)) return;
        Settings.Look.Use(brightness, accent);
        if (!IsDemo) Settings.Look.Remember();
        Changed(nameof(Brightness), nameof(Accent));
    }

    /// <summary>The caller wipes <paramref name="password"/>.</summary>
    public async Task SavePasswordAsync(ReadOnlyMemory<char> password)
    {
        if (password.IsEmpty)
        {
            PasswordError = Texts.Get("PasswordEmpty");
            return;
        }
        IsSavingPassword = true;
        var response = await service.SavePasswordAsync(password);
        IsSavingPassword = false;
        PasswordError = response is { Ok: true } ? "" : Texts.Error(response);
        IsEditingPassword = response is not { Ok: true };
        await RefreshAsync();
    }

    public async Task RefreshAsync()
    {
        if (_refreshing) return;
        _refreshing = true;
        try { Show((await service.AskAsync(new(ControlCommand.Overview)))?.Overview); }
        finally { _refreshing = false; }
    }

    private async Task OpenPairingAsync()
    {
        _phonesBeforePairing = [.. Phones.Select(phone => phone.Id)];
        PairingNote = "";
        var response = await service.AskAsync(new(ControlCommand.OpenPairing));
        if (response?.PairingCode is { } code) PairingQr = QrImage.Draw(code);
        else PairingNote = Texts.Error(response);
        await RefreshAsync();
    }

    /// <summary>
    /// Takes back the code that is showing, if there is one. The program ends with its window, and a
    /// request that is still on its way would end with it, so this waits until the service has answered.
    /// </summary>
    public void CancelPairingAtExit()
    {
        if (PairingQr is null) return;
        // On another thread, because the answer could not get back to this one while it waits.
        Task.Run(() => service.AskAsync(new(ControlCommand.ClosePairing))).Wait(TimeSpan.FromSeconds(3));
    }

    private void Show(Overview? now)
    {
        ShowWaking();
        var before = _overview;
        _overview = now;
        IsConnected = now is not null;
        (Mood, var headline) = now switch
        {
            null => (Mood.Problem, "ServiceMissing"),
            { PasswordRefused: true } => (Mood.Problem, "PasswordRefused"),
            { Account: null } => (Mood.Todo, "PasswordMissing"),
            { Phones.Count: 0 } => (Mood.Todo, "PhoneMissing"),
            _ => (Mood.Ready, "Ready"),
        };
        (Headline, HeadlineDetail) = (Texts.Get(headline), Texts.Get(headline + "Detail"));
        if (now is null)
        {
            CanTest = false;
            PairingQr = null;
            return;
        }

        HasPassword = now.Account is not null;
        PasswordText = now.Account is null
            ? Texts.Get("PasswordNotSaved")
            : Texts.Get("PasswordSaved", Texts.LeftToRight(now.Account));
        CanTest = HasPassword && !now.TestIsRunning;

        ShowPhones(now);
        // The rows are rebuilt only when something changed, so nothing jumps under the mouse.
        if (before is null || !before.Log.SequenceEqual(now.Log) || Log.Count == 0)
        {
            Log.Clear();
            foreach (var entry in now.Log) Log.Add(new LogRow(entry));
            HasNoLog = Log.Count == 0;
        }
        if (before is { TestIsRunning: true } && !now.TestIsRunning &&
            now.Log.FirstOrDefault(entry => entry.Action == LogAction.UnlockTest)?.Outcome is { } outcome)
            TestText = Texts.Get("TestResult", Texts.Outcome(outcome));
    }

    private void ShowWaking()
    {
        FastStartupIsOn = computer.FastStartup;
        FastStartupText = Texts.Get(FastStartupIsOn ? "FastStartupOn" : "FastStartupOff");
        // The short name is the one that the phone's guide lists.
        var maker = BiosSettings[0].IsForAnyone ? computer.Maker : BiosSettings[0].Maker;
        BiosText = Texts.Get("WakeBios", Texts.LeftToRight($"{maker} {computer.Board}"), BiosSettings[0].Key);
    }

    private void ShowPhones(Overview now)
    {
        if (!Phones.Select(row => row.Phone).SequenceEqual(now.Phones))
        {
            Phones.Clear();
            foreach (var phone in now.Phones) Phones.Add(new PhoneRow(phone, RemovePhoneAsync));
        }
        HasNoPhones = Phones.Count == 0;

        if (PairingQr is null) return;
        if (now.Phones.FirstOrDefault(phone => !_phonesBeforePairing.Contains(phone.Id)) is { } added)
        {
            PairingQr = null;
            PairingNote = Texts.Get("PairDone", added.Name);
        }
        else if (now.PairingExpires is { } expires && expires - DateTimeOffset.Now is { TotalSeconds: > 0 } left)
        {
            PairingLeft = Texts.Get("PairLeft", $"{(int)left.TotalMinutes}:{left.Seconds:00}");
        }
        else
        {
            PairingQr = null;
            PairingNote = Texts.Get("PairExpired");
        }
    }

    private async Task RemovePhoneAsync(string id)
    {
        var response = await service.AskAsync(new(ControlCommand.RemovePhone, PhoneId: id));
        PairingNote = response is { Ok: true } ? "" : Texts.Error(response);
        await RefreshAsync();
    }
}

internal sealed class PhoneRow(PhoneSummary phone, Func<string, Task> remove) : Observable
{
    public PhoneSummary Phone { get; } = phone;
    public string Id => Phone.Id;
    public string Name => Phone.Name;
    public string RemoveName => Texts.Get("PhoneRemoveName", Name);
    public string Detail
    {
        get
        {
            var used = Phone.LastUsed is { } at ? Texts.Get("PhoneUsed", Texts.When(at)) : Texts.Get("PhoneNotUsed");
            return Phone.HasFinger ? used : Texts.Get("PhoneWithoutFinger", used);
        }
    }
    public bool IsConfirming { get; private set => Set(ref field, value); }

    public ICommand AskRemove => new Command(() => IsConfirming = true);
    public ICommand KeepIt => new Command(() => IsConfirming = false);
    public ICommand Remove => new Command(() => remove(Id));
}

internal sealed class LogRow(LogEntry entry)
{
    public string When { get; } = Texts.When(entry.At);
    public string What { get; } = Texts.Action(entry);
    public string Who { get; } = Texts.LeftToRight(entry.Who);
    public string Result { get; } = entry.Outcome is { } outcome ? Texts.Outcome(outcome) : "";
    public bool IsBad { get; } = entry.Action == LogAction.Rejected
        || entry.Outcome is UnlockOutcome.WrongPassword or UnlockOutcome.Refused or UnlockOutcome.TimedOut or UnlockOutcome.NoCredential;
}

internal abstract class Observable : INotifyPropertyChanged
{
    public event PropertyChangedEventHandler? PropertyChanged;

    protected void Set<T>(ref T field, T value, [CallerMemberName] string name = "")
    {
        if (EqualityComparer<T>.Default.Equals(field, value)) return;
        field = value;
        Changed(name);
    }

    protected void Changed(params string[] names)
    {
        foreach (var name in names) PropertyChanged?.Invoke(this, new PropertyChangedEventArgs(name));
    }
}

/// <summary>A button's action. It ignores clicks while the last one is still being carried out.</summary>
internal sealed class Command(Func<Task> run) : ICommand
{
    private bool _running;

    public Command(Action run) : this(() =>
    {
        run();
        return Task.CompletedTask;
    }) { }

    public event EventHandler? CanExecuteChanged { add { } remove { } }
    public bool CanExecute(object? parameter) => true;

    public async void Execute(object? parameter)
    {
        if (_running) return;
        _running = true;
        try { await run(); }
        finally { _running = false; }
    }
}
