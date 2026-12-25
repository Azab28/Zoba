using System.Globalization;
using System.Windows;
using System.Windows.Markup;
using Microsoft.Win32;
using Zoba.Core;

namespace Zoba.Settings;

/// <param name="Code">Which file in the Languages folder it is, and how its dates are written.</param>
/// <param name="Name">What it calls itself.</param>
internal sealed record Language(string Code, string Name)
{
    public CultureInfo Culture { get; } = CultureInfo.GetCultureInfo(Code);
}

/// <summary>Everything the window says, in the language the person chose.</summary>
internal static class Texts
{
    private const string ChoiceKey = @"HKEY_CURRENT_USER\Software\Zoba";

    /// <summary>To add one, translate Languages/en.xaml and name it here.</summary>
    public static IReadOnlyList<Language> Languages { get; } =
    [
        // Not just "ar": Windows writes its dates in the Hijri calendar.
        new("ar-EG", "العربية"),
        new("de", "Deutsch"),
        new("en", "English"),
        new("es", "Español"),
        new("fr", "Français"),
        new("it", "Italiano"),
        new("pt-BR", "Português (Brasil)"),
        new("ru", "Русский"),
        new("tr", "Türkçe"),
        new("hi", "हिन्दी"),
        new("ja", "日本語"),
        new("zh-CN", "简体中文"),
    ];

    public static Language Language { get; private set; } = Choose(before: "en", CultureInfo.InvariantCulture);

    /// <summary>The words by their names, as the window's layout finds them too.</summary>
    public static ResourceDictionary Words { get; private set; } = [];

    /// <summary>Changes what is on the screen as well, except for what was put together with <see cref="Get"/>.</summary>
    public static void Use(Language language)
    {
        var words = new ResourceDictionary { Source = new Uri($"/ZobaSettings;component/Languages/{language.Code}.xaml", UriKind.Relative) };
        // The window hands this on to Windows, which then draws Chinese and Japanese characters each in their own way.
        words["Language"] = XmlLanguage.GetLanguage(language.Code);
        var shared = Application.Current.Resources.MergedDictionaries;
        shared.Add(words);
        shared.Remove(Words);
        (Language, Words) = (language, words);
    }

    /// <summary>The language of the last time, or else the one that Windows speaks.</summary>
    public static Language Preferred() =>
        Choose(Registry.GetValue(ChoiceKey, nameof(Language), null) as string, CultureInfo.CurrentUICulture);

    public static void Remember() => Registry.SetValue(ChoiceKey, nameof(Language), Language.Code);

    /// <returns>English when neither is one of <see cref="Languages"/>.</returns>
    internal static Language Choose(string? before, CultureInfo windows) =>
        Languages.FirstOrDefault(language => language.Code == before)
        ?? Languages.FirstOrDefault(language => language.Culture.TwoLetterISOLanguageName == windows.TwoLetterISOLanguageName)
        ?? Languages.Single(language => language.Code == "en");

    public static string Get(string name, params object[] gaps) =>
        string.Format(Words[name] as string ?? throw new KeyNotFoundException($"{Language.Code} has no {name}."), gaps);

    public static string Error(ControlResponse? response) => response?.Error switch
    {
        null => Get("ServiceMissingDetail"),
        ControlError.WrongPassword => Get("ErrorWrongPassword"),
        ControlError.NoPassword => Get("ErrorNoPassword"),
        ControlError.NoNetwork => Get("ErrorNoNetwork"),
        ControlError.UnknownPhone => Get("ErrorUnknownPhone"),
        _ => Get("ErrorFailed"),
    };

    public static string Outcome(UnlockOutcome outcome) => Get($"Outcome{outcome}");

    public static string Action(LogEntry entry) =>
        Get(entry is { Action: LogAction.Rejected, Who: "" } ? "ActionRejectedStranger" : $"Action{entry.Action}");

    public static string When(DateTimeOffset at)
    {
        var local = at.ToLocalTime().DateTime;
        var time = local.ToString("t", Language.Culture);
        var day = Language.Culture.DateTimeFormat.MonthDayPattern.Replace("MMMM", "MMM");
        return (DateTime.Today - local.Date).Days switch
        {
            0 => Get("Today", time),
            1 => Get("Yesterday", time),
            _ => $"{local.ToString(day, Language.Culture)} {time}",
        };
    }

    /// <summary>Keeps an account name such as DEMO-PC\Demo in one piece inside a right-to-left line.</summary>
    public static string LeftToRight(string text) => $"\u2066{text}\u2069";
}
