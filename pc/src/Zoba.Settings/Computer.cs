using System.Diagnostics;
using System.IO;
using Microsoft.Win32;

namespace Zoba.Settings;

/// <summary>What the window needs to know about this computer and change on it, or a stand-in for it.</summary>
internal interface IComputer
{
    /// <summary>Who made the motherboard, in the words of its BIOS.</summary>
    string Maker { get; }
    string Board { get; }

    /// <summary>With it, Windows shuts down without leaving the network card ready to be woken.</summary>
    bool FastStartup { get; set; }

    /// <summary>Opens a page in the browser.</summary>
    void Browse(string page);
}

internal sealed class ThisComputer : IComputer
{
    private const string Bios = @"HKEY_LOCAL_MACHINE\HARDWARE\DESCRIPTION\System\BIOS";
    private const string Power = @"HKEY_LOCAL_MACHINE\SYSTEM\CurrentControlSet\Control\Power";
    private const string SessionPower = @"HKEY_LOCAL_MACHINE\SYSTEM\CurrentControlSet\Control\Session Manager\Power";

    public string Maker { get; } = Registry.GetValue(Bios, "BaseBoardManufacturer", null) as string ?? "";
    public string Board { get; } = Registry.GetValue(Bios, "BaseBoardProduct", null) as string ?? "";

    public bool FastStartup
    {
        // It is half a hibernation, so it does nothing on a computer that cannot hibernate.
        get => Registry.GetValue(SessionPower, "HiberbootEnabled", 0) is 1 && Registry.GetValue(Power, "HibernateEnabled", 1) is not 0;
        set => Registry.SetValue(SessionPower, "HiberbootEnabled", value ? 1 : 0);
    }

    /// <summary>By way of the desktop, because this program runs as administrator and no browser should.</summary>
    public void Browse(string page) =>
        Process.Start(Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.Windows), "explorer.exe"), $"\"{page}\"");
}

/// <summary>A made-up computer, for the demo and the tests.</summary>
internal sealed class DemoComputer : IComputer
{
    public string Maker => "ASUSTeK COMPUTER INC.";
    public string Board => "PRIME DEMO-A";
    public bool FastStartup { get; set; } = true;

    /// <summary>The page that would be open now.</summary>
    public string? Page { get; private set; }
    public void Browse(string page) => Page = page;
}

/// <summary>One line of shared/wake-on-lan.txt.</summary>
internal sealed record BiosSetting(string Maker, string Key, string Page, string Name, string Value)
{
    /// <summary>What the file calls everyone it has no lines for.</summary>
    private const string AnyoneElse = "Other";

    public bool IsForAnyone => Maker == AnyoneElse;

    /// <param name="maker">As <see cref="IComputer.Maker"/> has it, such as "ASUSTeK COMPUTER INC."</param>
    /// <returns>The usual names when the maker is not in the file.</returns>
    public static IReadOnlyList<BiosSetting> For(string maker)
    {
        // These two sign their boards with another name.
        maker = maker.Replace("Micro-Star", "MSI").Replace("Hewlett-Packard", "HP");
        var makers = ReadAll().ToLookup(setting => setting.Maker);
        var known = makers.FirstOrDefault(settings => maker.StartsWith(settings.Key, StringComparison.OrdinalIgnoreCase));
        return [.. known ?? makers[AnyoneElse]];
    }

    private static IEnumerable<BiosSetting> ReadAll()
    {
        using var file = new StreamReader(typeof(BiosSetting).Assembly.GetManifestResourceStream("wake-on-lan.txt")!);
        while (file.ReadLine() is { } line)
            if (line.Split(" | ") is [var maker, var key, var page, var name, var value] && maker[0] != '#')
                yield return new(maker, key, page, name, value);
    }
}
