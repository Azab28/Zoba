using System.Globalization;
using System.IO;
using System.Runtime.CompilerServices;
using System.Text.RegularExpressions;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Documents;
using System.Windows.Media;
using System.Windows.Media.Imaging;
using System.Windows.Threading;
using Zoba.Core;
using Zoba.Settings;

namespace Zoba.Windows.Tests;

public class SettingsTests
{
    private static string Folder => Path.Combine(AppContext.BaseDirectory, "screens");

    /// <summary>
    /// Walks through the window with made-up data and keeps a picture of each state in the
    /// "screens" folder next to the tests, for a person to look at.
    /// </summary>
    [Fact]
    public Task Every_state_of_the_window_can_be_drawn() => OnWindowThread(async () =>
    {
        Directory.CreateDirectory(Folder);
        foreach (var language in Texts.Languages)
        foreach (var theme in new[] { ThemeMode.Light, ThemeMode.Dark })
        {
            // The colors are the same in every language. Two are enough, one for each direction.
            if (theme == ThemeMode.Dark && language.Code is not ("en" or "ar-EG")) continue;
            Texts.Use(language);
            Application.Current.ThemeMode = theme;
            await Task.WhenAll(
                DrawAsync(new DemoService(filled: true), $"ready-{theme.Value}", model =>
                {
                    Assert.Equal((Mood.Ready, 2, 5), (model.Mood, model.Phones.Count, model.Log.Count));
                    model.Phones[1].AskRemove.Execute(null);
                    return Task.CompletedTask;
                }),
                DrawAsync(new DemoService(), $"first-run-{theme.Value}", async model =>
                {
                    Assert.Equal(Mood.Todo, model.Mood);
                    await model.SavePasswordAsync(default);
                    model.EditPassword.Execute(null);
                }),
                DrawAsync(new DemoService(), $"pairing-{theme.Value}", async model =>
                {
                    await model.SavePasswordAsync("x".ToCharArray());
                    Assert.True(model.HasPassword);
                    model.OpenPairing.Execute(null);
                    await model.RefreshAsync();
                    Assert.NotNull(model.PairingQr);
                }),
                DrawAsync(new MissingService(), $"no-service-{theme.Value}", model =>
                {
                    Assert.Equal((Mood.Problem, false), (model.Mood, model.IsConnected));
                    return Task.CompletedTask;
                }));
        }
    });

    [Fact]
    public Task Removing_a_phone_takes_it_off_the_list() => OnWindowThread(async () =>
    {
        Texts.Use(Texts.Languages.Single(language => language.Code == "ar-EG"));
        var model = new MainViewModel(new DemoService(filled: true), new DemoComputer(), new DemoUpdates());
        await model.RefreshAsync();
        model.Phones[0].Remove.Execute(null);
        await model.RefreshAsync();
        Assert.Equal("Galaxy A35", Assert.Single(model.Phones).Name);
        Assert.Equal("إلغاء تلفون", model.Log[0].What);
    });

    [Fact]
    public Task Another_language_changes_the_whole_window_at_once() => OnWindowThread(async () =>
    {
        Texts.Use(Texts.Languages.Single(language => language.Code == "ar-EG"));
        var model = new MainViewModel(new DemoService(filled: true), new DemoComputer(), new DemoUpdates(), isDemo: true);
        var window = new MainWindow(model);
        await model.RefreshAsync();
        Assert.Equal(("كله جاهز", "فتح بالبصمة", FlowDirection.RightToLeft), (model.Headline, model.Log[0].What, window.FlowDirection));

        model.Language = model.Languages.Single(language => language.Code == "en");
        Assert.Equal(("Everything is ready", "Unlock with a fingerprint", FlowDirection.LeftToRight),
            (model.Headline, model.Log[0].What, window.FlowDirection));
        Assert.StartsWith("Last used: ", model.Phones[0].Detail);
        window.Close();
    });

    [Theory]
    [InlineData("en", "ar-SA", "en")]
    [InlineData(null, "ar-SA", "ar-EG")]
    [InlineData(null, "en-GB", "en")]
    [InlineData(null, "fr-CA", "fr")]
    [InlineData(null, "pt-PT", "pt-BR")]
    [InlineData(null, "zh-SG", "zh-CN")]
    [InlineData("a language that was taken out again", "sv-SE", "en")]
    public void It_starts_in_the_chosen_language_or_that_of_Windows(string? before, string windows, string expected) =>
        Assert.Equal(expected, Texts.Choose(before, CultureInfo.GetCultureInfo(windows)).Code);

    [Theory]
    [InlineData("en", "Mar 5", "9:41")]
    [InlineData("ar-EG", "5 مارس", "9:41")]
    [InlineData("de", "5. März", "21:41")]
    [InlineData("es", "5 de mar", "21:41")]
    [InlineData("ja", "3月5日", "21:41")]
    public Task Dates_and_times_are_written_as_the_language_writes_them(string code, string date, string time) => OnWindowThread(() =>
    {
        Texts.Use(Texts.Languages.Single(language => language.Code == code));
        var when = Texts.When(new DateTimeOffset(new DateTime(2026, 3, 5, 21, 41, 0, DateTimeKind.Local)));
        Assert.StartsWith(date, when);
        Assert.Contains(" " + time, when);
        return Task.CompletedTask;
    });

    /// <summary>Chinese and Japanese share the codes of many characters, but draw them differently.</summary>
    [Fact]
    public Task The_window_tells_Windows_its_language() => OnWindowThread(() =>
    {
        Texts.Use(Texts.Languages.Single(language => language.Code == "en"));
        var window = new MainWindow(new MainViewModel(new DemoService(), new DemoComputer(), new DemoUpdates()));
        Assert.Equal("en", window.Language.IetfLanguageTag);
        Texts.Use(Texts.Languages.Single(language => language.Code == "ja"));
        Assert.Equal("ja", window.Language.IetfLanguageTag);
        window.Close();
        return Task.CompletedTask;
    });

    /// <summary>In the Arabic window, "Pixel 9" once read "9 Pixel".</summary>
    [Theory]
    [InlineData("Pixel 9", "{0}")]
    [InlineData("Pixel 9", "{0} اتربط")]
    [InlineData("MSI PRO B660-A DDR4", "الماذر بورد عندك {0}، اعمل Restart")]
    [InlineData(@"DEMO-PC\Demo 2", "متسجل لحساب {0}")]
    public Task Names_keep_their_order_in_every_direction(string name, string sentence) => OnWindowThread(() =>
    {
        foreach (var language in Texts.Languages)
        {
            Texts.Use(language);
            var window = new MainWindow(new MainViewModel(new DemoService(), new DemoComputer(), new DemoUpdates()));
            var text = new TextBlock { Text = string.Format(sentence, name), FlowDirection = window.FlowDirection, Language = window.Language };
            window.Close();
            text.Measure(new Size(2000, 100));
            text.Arrange(new Rect(0, 0, 2000, 100));

            var letters = new List<(double X, char Letter)>();
            for (var at = text.ContentStart; at.CompareTo(text.ContentEnd) < 0; at = at.GetPositionAtOffset(1))
                if (at.GetPointerContext(LogicalDirection.Forward) == TextPointerContext.Text)
                    letters.Add((at.GetCharacterRect(LogicalDirection.Forward).X, at.GetTextInRun(LogicalDirection.Forward)[0]));
            // A right-to-left text is drawn mirrored, so there the first place is the one on the right.
            var isMirrored = window.FlowDirection == FlowDirection.RightToLeft;
            var seen = new string([.. letters.OrderBy(letter => isMirrored ? -letter.X : letter.X).Select(letter => letter.Letter)]);
            Assert.True(seen.Contains(name), $"{language.Code}: {name} looks like {seen}");
        }
        return Task.CompletedTask;
    });

    /// <summary>A misspelled name would only leave an empty place in the window, and nobody would notice.</summary>
    [Fact]
    public Task Every_name_in_the_layout_and_in_the_lists_exists() => OnWindowThread(() =>
    {
        var window = new MainWindow(new MainViewModel(new DemoService(), new DemoComputer(), new DemoUpdates()));
        var inLayout = Regex.Matches(File.ReadAllText(Layout()), @"\{DynamicResource (\w+)\}").Select(match => match.Groups[1].Value);
        Assert.All(inLayout.Distinct(), name => Assert.True(window.TryFindResource(name) is not null, name));
        Assert.All(Enum.GetValues<UnlockOutcome>(), outcome => Assert.NotEmpty(Texts.Outcome(outcome)));
        Assert.All(Enum.GetValues<LogAction>(), action => Assert.NotEmpty(Texts.Action(new LogEntry(default, action))));
        window.Close();
        return Task.CompletedTask;

        static string Layout([CallerFilePath] string here = "") =>
            Path.Combine(Path.GetDirectoryName(here)!, "../../src/Zoba.Settings/MainWindow.xaml");
    });

    [Fact]
    public Task Every_language_says_everything() => OnWindowThread(() =>
    {
        var english = Words("en");
        Assert.Contains(Texts.Languages, language => language.Code == "ar-EG");
        foreach (var language in Texts.Languages)
        {
            var words = Words(language.Code);
            Assert.Equal(english.Keys.Order(), words.Keys.Order());
            foreach (var (key, text) in words)
            {
                Assert.False(string.IsNullOrWhiteSpace(text), $"{language.Code} has nothing for {key}.");
                Assert.True(Gaps(english[key]).SequenceEqual(Gaps(text)), $"{language.Code} fills in {key} differently.");
            }
        }
        return Task.CompletedTask;

        static Dictionary<string, string> Words(string code)
        {
            Texts.Use(Texts.Languages.Single(language => language.Code == code));
            return Texts.Words.Keys.Cast<string>().ToDictionary(key => key, key => Texts.Words[key].ToString()!);
        }

        static IEnumerable<string> Gaps(string text) => Regex.Matches(text, @"\{\d\}").Select(match => match.Value).Order();
    });

    [Fact]
    public Task Fast_Startup_can_be_turned_off_from_the_window() => OnWindowThread(async () =>
    {
        Texts.Use(Texts.Languages.Single(language => language.Code == "en"));
        var computer = new DemoComputer();
        // Turning the computer on has nothing to do with the service.
        var model = new MainViewModel(new MissingService(), computer, new DemoUpdates());
        await model.RefreshAsync();
        Assert.True(model.FastStartupIsOn);
        Assert.StartsWith("Fast Startup is on.", model.FastStartupText);

        model.TurnOffFastStartup.Execute(null);
        Assert.False(computer.FastStartup);
        Assert.False(model.FastStartupIsOn);
        Assert.StartsWith("Fast Startup is off", model.FastStartupText);
    });

    [Theory]
    [InlineData("ASUSTeK COMPUTER INC.", "ASUS", "Power On By PCI-E")]
    [InlineData("Micro-Star International Co., Ltd.", "MSI", "Resume By PCI-E/Networking Device")]
    [InlineData("Gigabyte Technology Co., Ltd.", "GIGABYTE", "Wake on LAN")]
    [InlineData("ASRock", "ASRock", "PCIE Devices Power On")]
    [InlineData("Dell Inc.", "Dell", "Wake on LAN/WLAN")]
    [InlineData("HP", "HP", "S5 Wake on LAN")]
    [InlineData("Hewlett-Packard", "HP", "S5 Wake on LAN")]
    [InlineData("LENOVO", "Lenovo", "Wake on LAN")]
    [InlineData("Microsoft Corporation", "Other", "Wake on LAN / Power On By PCI-E")]
    [InlineData("", "Other", "Wake on LAN / Power On By PCI-E")]
    public void Every_maker_has_its_own_BIOS_settings(string asWindowsSaysIt, string maker, string setting)
    {
        var settings = BiosSetting.For(asWindowsSaysIt);
        Assert.All(settings, one => Assert.Equal(maker, one.Maker));
        Assert.Equal(setting, settings[0].Name);
        // What turns the card on is useless while something else cuts its power.
        Assert.StartsWith("Disable", settings[1].Value);
    }

    [Fact]
    public Task A_board_of_an_unknown_maker_keeps_its_own_name() => OnWindowThread(async () =>
    {
        var model = new MainViewModel(new DemoService(), new VirtualMachine(), new DemoUpdates());
        await model.RefreshAsync();
        Assert.Contains("Microsoft Corporation Virtual Machine", model.BiosText);
    });

    private sealed class VirtualMachine : IComputer
    {
        public string Maker => "Microsoft Corporation";
        public string Board => "Virtual Machine";
        public bool FastStartup { get; set; }
        public void Browse(string page) { }
    }

    [Fact]
    public Task A_newer_version_is_announced_and_can_be_fetched() => OnWindowThread(async () =>
    {
        Texts.Use(Texts.Languages.Single(language => language.Code == "en"));
        var computer = new DemoComputer();
        var model = new MainViewModel(new DemoService(), computer, new DemoUpdates("99.0.0"));
        Assert.False(model.HasNewVersion);

        await model.LookIfDueAsync();
        Assert.Equal((true, "Zoba 99.0.0 is available"), (model.HasNewVersion, model.NewVersion));
        model.Download.Execute(null);
        Assert.EndsWith("/v99.0.0/ZobaPC-Setup-99.0.0.exe", computer.Page);
        model.ShowNews.Execute(null);
        Assert.EndsWith("/releases/tag/v99.0.0", computer.Page);
    });

    [Fact]
    public Task An_older_version_is_not_news() => OnWindowThread(async () =>
    {
        var model = new MainViewModel(new DemoService(), new DemoComputer(), new DemoUpdates("0.1.0"));
        await model.LookIfDueAsync();
        Assert.False(model.HasNewVersion);
    });

    [Fact]
    public Task GitHub_is_asked_once_a_day_and_only_while_that_is_wanted() => OnWindowThread(async () =>
    {
        var updates = new DemoUpdates { IsOn = false };
        var model = new MainViewModel(new DemoService(), new DemoComputer(), updates);
        await model.LookIfDueAsync();
        Assert.Equal(0, updates.Looks);

        model.TellsAboutUpdates = true;
        Assert.True(updates.IsOn);
        await model.LookIfDueAsync();
        await model.LookIfDueAsync();
        Assert.Equal(1, updates.Looks);

        // Whoever presses the button wants to know now.
        model.Look.Execute(null);
        Assert.Equal(2, updates.Looks);
    });

    [Fact]
    public Task The_button_says_what_came_of_it() => OnWindowThread(async () =>
    {
        Texts.Use(Texts.Languages.Single(language => language.Code == "en"));
        async Task<string> NoteOf(IUpdates updates)
        {
            var model = new MainViewModel(new DemoService(), new DemoComputer(), updates);
            await model.LookIfDueAsync();
            Assert.Equal("", model.UpdateNote);
            model.Look.Execute(null);
            return model.UpdateNote;
        }
        Assert.Equal("You have the newest version.", await NoteOf(new DemoUpdates()));
        Assert.Equal("", await NoteOf(new DemoUpdates("99.0.0")));
        Assert.StartsWith("GitHub could not be reached.", await NoteOf(new NoInternet()));
    });

    private sealed class NoInternet : IUpdates
    {
        public bool IsOn { get; set; } = true;
        public bool LookedToday => false;
        public Version? Newest => null;
        public Task<bool> LookAsync() => Task.FromResult(false);
    }

    [Fact]
    public Task A_color_is_used_at_once_and_can_be_taken_back() => OnWindowThread(() =>
    {
        var model = new MainViewModel(new DemoService(), new DemoComputer(), new DemoUpdates(), isDemo: true);
        var window = new MainWindow(model);
        string Now() => ((SolidColorBrush)window.FindResource("AccentFillColorDefaultBrush")).Color.ToString();

        (model.Brightness, model.Accent) = (Brightness.Light, model.Accents[0]);
        var ofWindows = Now();
        // The same greens as on the phone: a dark one under white letters, and a light one under black letters.
        model.Accent = model.Accents.Single(accent => accent.Id == "Green");
        Assert.Equal("#FF006C53", Now());
        model.Brightness = Brightness.Dark;
        Assert.Equal("#FF7DD8B9", Now());

        // Now it depends on Windows which of the two it is.
        model.Brightness = Brightness.Windows;
        Assert.Contains(Now(), new[] { "#FF006C53", "#FF7DD8B9" });
        model.Accent = model.Accents.Single(accent => accent.Id == "Blue");
        Assert.Contains(Now(), new[] { "#FF005DB9", "#FFA7C8FF" });

        model.Accent = model.Accents[0];
        model.Brightness = Brightness.Light;
        Assert.Equal(ofWindows, Now());
        window.Close();
        return Task.CompletedTask;
    });

    [Fact]
    public Task Another_language_changes_the_names_of_the_colors() => OnWindowThread(() =>
    {
        Texts.Use(Texts.Languages.Single(language => language.Code == "en"));
        var model = new MainViewModel(new DemoService(), new DemoComputer(), new DemoUpdates(), isDemo: true);
        var window = new MainWindow(model);
        model.Accent = model.Accents[1];
        model.Language = model.Languages.Single(language => language.Code == "ar-EG");
        Assert.Equal(("أخضر", "أخضر"), (model.Accent.Name, model.Accents[1].Name));
        model.Accent = model.Accents[0];
        window.Close();
        return Task.CompletedTask;
    });

    [Fact]
    public Task Closing_the_window_cancels_the_code_it_was_showing() => OnWindowThread(async () =>
    {
        var service = new DemoService();
        var model = new MainViewModel(new DistantService(service), new DemoComputer(), new DemoUpdates());
        var window = new MainWindow(model);
        model.OpenPairing.Execute(null);
        while (model.PairingQr is null) await Task.Delay(10);

        window.Close();
        // The program ends with its window, so what the service has not heard by now it never will.
        Assert.Null((await service.AskAsync(new(ControlCommand.Overview)))!.Overview!.PairingExpires);
    });

    private sealed class MissingService : IService
    {
        public Task<ControlResponse?> AskAsync(ControlRequest request) => Task.FromResult<ControlResponse?>(null);
        public Task<ControlResponse?> SavePasswordAsync(ReadOnlyMemory<char> password) => Task.FromResult<ControlResponse?>(null);
    }

    /// <summary>Takes a moment to answer, like the real one at the other end of its pipe.</summary>
    private sealed class DistantService(IService service) : IService
    {
        public async Task<ControlResponse?> AskAsync(ControlRequest request)
        {
            await Task.Delay(50);
            return await service.AskAsync(request);
        }

        public Task<ControlResponse?> SavePasswordAsync(ReadOnlyMemory<char> password) => service.SavePasswordAsync(password);
    }

    private static async Task DrawAsync(IService service, string name, Func<MainViewModel, Task> arrange)
    {
        var model = new MainViewModel(service, new DemoComputer(), new DemoUpdates(name.StartsWith("ready") ? "99.0.0" : null));
        // Off the screen, so running the tests does not disturb whoever is using the computer.
        var window = new MainWindow(model)
        {
            WindowStartupLocation = WindowStartupLocation.Manual, Left = -20000, Top = 0, ShowActivated = false, ShowInTaskbar = false,
        };
        window.Show();
        await model.RefreshAsync();
        await arrange(model);
        await Task.Delay(400);

        // All of it, also what one would have to scroll to.
        var whole = new Size(window.Page.ActualWidth + 2 * window.Page.Margin.Left, window.Page.ActualHeight + 2 * window.Page.Margin.Top);
        const double scale = 2;
        var bitmap = new RenderTargetBitmap(
            (int)(whole.Width * scale), (int)(whole.Height * scale), 96 * scale, 96 * scale, PixelFormats.Pbgra32);
        var background = new DrawingVisual();
        using (var context = background.RenderOpen())
            context.DrawRectangle((Brush)window.FindResource("SolidBackgroundFillColorBaseBrush"), null, new Rect(whole));
        bitmap.Render(background);
        bitmap.Render(window.Page);
        window.Close();

        // A right-to-left window draws itself mirrored and leaves it to the screen to turn it around.
        BitmapSource readable = window.FlowDirection == FlowDirection.RightToLeft ? new TransformedBitmap(bitmap, new ScaleTransform(-1, 1)) : bitmap;
        var png = new PngBitmapEncoder { Frames = { BitmapFrame.Create(readable) } };
        await using var file = File.Create(Path.Combine(Folder, $"{name}-{Texts.Language.Code}.png"));
        png.Save(file);
    }

    /// <summary>
    /// The window takes its looks from the Application. A process can have only one, and it belongs to the
    /// thread that made it, so all these tests share that thread.
    /// </summary>
    private static readonly Lazy<Dispatcher> WindowThread = new(() =>
    {
        var started = new TaskCompletionSource<Dispatcher>();
        var thread = new Thread(() =>
        {
            // Not the program's own App: it would start for real here and ask Windows for administrator rights.
            _ = new Application { ShutdownMode = ShutdownMode.OnExplicitShutdown, ThemeMode = ThemeMode.Light };
            Texts.Use(Texts.Languages[0]);
            started.SetResult(Dispatcher.CurrentDispatcher);
            Dispatcher.Run();
        }) { IsBackground = true };
        thread.SetApartmentState(ApartmentState.STA);
        thread.Start();
        return started.Task.Result;
    });

    private static Task OnWindowThread(Func<Task> run) =>
        WindowThread.Value.InvokeAsync(run).Task.Unwrap().WaitAsync(TimeSpan.FromMinutes(2));
}
