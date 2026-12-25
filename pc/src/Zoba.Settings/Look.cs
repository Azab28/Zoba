using System.Windows;
using System.Windows.Media;
using Microsoft.Win32;

namespace Zoba.Settings;

/// <summary>The first one follows Windows, also when Windows changes at night.</summary>
internal enum Brightness { Windows, Light, Dark }

/// <param name="Id">The end of its name in the Languages folder, such as Green in ColorGreen.</param>
/// <param name="Tones">From dark to light, as <see cref="Look"/> needs them. Those of Windows are not known here.</param>
internal sealed record Accent(string Id, string Tones = "")
{
    /// <summary>The same as on the phone: the tones 20, 30, 40, 50, 70, 80 and 90 of its colors.</summary>
    public static IReadOnlyList<Accent> All { get; } =
    [
        new("Windows"),
        new("Green", "#003829 #00513D #006C53 #24866B #61BC9E #7DD8B9 #9AF4D4"),
        new("Blue", "#002F64 #00468D #005DB9 #2877D6 #75ACFF #A7C8FF #D5E3FF"),
        new("Violet", "#3E1777 #55328F #6E4CA9 #8864C4 #BE99FC #D6BAFF #EDDCFF"),
        new("Rose", "#650129 #851E3F #A43756 #C34F6E #FF85A4 #FFB1C2 #FFD9E0"),
        new("Orange", "#542100 #773200 #9D4400 #C45700 #FF8D43 #FFB68B #FFDBC7"),
        new("Graphite", "#2C3136 #43474D #5B5F65 #73777E #A8ABB2 #C3C7CD #DFE2EA"),
    ];

    /// <summary>What it is called, in the language of the window.</summary>
    public string Name => Texts.Get($"Color{Id}");

    public Brush Sample => Colors is [_, _, _, var middle, ..] ? new SolidColorBrush(middle) : SystemColors.AccentColorBrush;

    public Color[] Colors => [.. Tones.Split(' ', StringSplitOptions.RemoveEmptyEntries).Select(tone => (Color)ColorConverter.ConvertFromString(tone))];
}

/// <summary>Light or dark, and in which color.</summary>
internal static class Look
{
    private const string ChoiceKey = @"HKEY_CURRENT_USER\Software\Zoba";

    /// <summary>Where the theme finds the colors of Windows, in the order of <see cref="Accent.Tones"/>.</summary>
    private static readonly ResourceKey[] Places =
    [
        SystemColors.AccentColorDark3Key, SystemColors.AccentColorDark2Key, SystemColors.AccentColorDark1Key, SystemColors.AccentColorKey,
        SystemColors.AccentColorLight1Key, SystemColors.AccentColorLight2Key, SystemColors.AccentColorLight3Key,
    ];

    public static Brightness Brightness { get; private set; }
    public static Accent Accent { get; private set; } = Accent.All[0];

    public static void Use(Brightness brightness, Accent accent)
    {
        (Brightness, Accent) = (brightness, accent);
        var app = Application.Current;
        foreach (var place in Places) app.Resources.Remove(place);
        foreach (var (place, color) in Places.Zip(accent.Colors)) app.Resources[place] = color;
        // The theme looks at these colors only while it is being loaded, and this loads it, also when it stays the same.
        app.ThemeMode = brightness switch
        {
            Brightness.Light => ThemeMode.Light,
            Brightness.Dark => ThemeMode.Dark,
            _ => ThemeMode.System,
        };
    }

    /// <summary>The look of the last time, or else that of Windows.</summary>
    public static void UsePreferred() => Use(
        Enum.TryParse<Brightness>(Registry.GetValue(ChoiceKey, nameof(Brightness), null) as string, out var brightness) ? brightness : Brightness.Windows,
        Accent.All.FirstOrDefault(accent => accent.Id == Registry.GetValue(ChoiceKey, nameof(Accent), null) as string) ?? Accent.All[0]);

    public static void Remember()
    {
        Registry.SetValue(ChoiceKey, nameof(Brightness), Brightness.ToString());
        Registry.SetValue(ChoiceKey, nameof(Accent), Accent.Id);
    }
}
