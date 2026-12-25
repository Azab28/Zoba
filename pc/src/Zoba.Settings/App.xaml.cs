using System.ComponentModel;
using System.Diagnostics;
using System.Security.Principal;
using System.Windows;

namespace Zoba.Settings;

public partial class App : Application
{
    /// <summary>Shows the window with made-up data. It touches neither the service nor this computer.</summary>
    private const string DemoArgument = "--demo";

    /// <summary>Windows starts it with this when somebody signs in. It then has no window, and ends by itself.</summary>
    private const string UpdatesArgument = "--updates";

    protected override async void OnStartup(StartupEventArgs e)
    {
        base.OnStartup(e);
        if (e.Args.Contains(UpdatesArgument))
        {
            Texts.Use(Texts.Preferred());
            await TellAboutUpdatesAsync();
            Shutdown();
            return;
        }
        var demo = e.Args.Contains(DemoArgument);
        if (!demo && !IsElevated())
        {
            RestartElevated();
            Shutdown();
            return;
        }
        Texts.Use(Texts.Preferred());
        Look.UsePreferred();
        new MainWindow(demo
            ? new MainViewModel(new DemoService(), new DemoComputer(), new DemoUpdates(), isDemo: true)
            : new MainViewModel(new PipeService(), new ThisComputer(), new Updates())).Show();
    }

    /// <summary>Says so when there is a newer version, once a day until it is installed.</summary>
    private static async Task TellAboutUpdatesAsync()
    {
        var updates = new Updates();
        if (!updates.IsOn || updates.LookedToday) return;
        // Right after the computer starts, the network is often not there yet.
        for (var minute = 0; !await updates.LookAsync(); minute++)
        {
            if (minute == 5) return;
            await Task.Delay(TimeSpan.FromMinutes(1));
        }
        if (updates.Newest is { } newest && newest > Releases.Installed
            && await Balloon.ShowAsync(Texts.Get("UpdateReady", newest), Texts.Get("UpdateClick"), stays: TimeSpan.FromMinutes(10)))
            new ThisComputer().Browse(Releases.Setup(newest));
    }

    /// <summary>The service only listens to administrators: this window can change what unlocks the computer.</summary>
    private static bool IsElevated()
    {
        using var me = WindowsIdentity.GetCurrent();
        return new WindowsPrincipal(me).IsInRole(WindowsBuiltInRole.Administrator);
    }

    private static void RestartElevated()
    {
        try
        {
            Process.Start(new ProcessStartInfo(Environment.ProcessPath!) { UseShellExecute = true, Verb = "runas" });
        }
        catch (Win32Exception) { } // The person said no to the Windows prompt.
    }
}
