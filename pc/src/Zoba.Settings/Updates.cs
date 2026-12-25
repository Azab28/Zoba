using System.Globalization;
using System.Net;
using System.Net.Http;
using System.Text.RegularExpressions;
using Microsoft.Win32;

namespace Zoba.Settings;

/// <summary>Where Zoba is published. Every version has the tag "v" and its number there, and the same files.</summary>
internal static partial class Releases
{
    public const string Project = "https://github.com/Azab28/Zoba";

    /// <summary>Their notes, and what there is to download.</summary>
    public const string All = Project + "/releases";

    /// <summary>In three numbers, as it is published. Windows adds a fourth.</summary>
    public static Version Installed { get; } = Version.Parse(typeof(Releases).Assembly.GetName().Version!.ToString(3));

    public static string Page(Version version) => $"{All}/tag/v{version}";

    public static string Setup(Version version) => $"{All}/download/v{version}/ZobaPC-Setup-{version}.exe";

    /// <summary>The form for a bug, with what the program itself knows already in it. Its fields are in .github/ISSUE_TEMPLATE.</summary>
    public static string Report()
    {
        var build = Environment.OSVersion.Version.Build;
        var system = $"Windows {(build < 22000 ? 10 : 11)}, build {build}";
        return $"{Project}/issues/new?template=bug_report.yml&version={Uri.EscapeDataString($"Zoba PC {Installed}")}&system={Uri.EscapeDataString(system)}";
    }

    /// <summary>
    /// Asks GitHub for the number of the newest version. GitHub sends whoever opens "the latest release" on to
    /// the page of that release, so its address says it all: there is nothing to download and nothing to sign
    /// in to, and nothing about this computer goes out.
    /// </summary>
    /// <returns>Null when nothing has been published.</returns>
    /// <exception cref="HttpRequestException">GitHub cannot be asked now.</exception>
    /// <exception cref="TaskCanceledException">It took too long.</exception>
    public static async Task<Version?> NewestAsync(string project = Project)
    {
        using var http = new HttpClient { Timeout = TimeSpan.FromSeconds(10) };
        http.DefaultRequestHeaders.UserAgent.ParseAdd("Zoba");
        using var response = await http.SendAsync(new HttpRequestMessage(HttpMethod.Head, $"{project}/releases/latest"));
        if (response.StatusCode == HttpStatusCode.NotFound) return null;
        response.EnsureSuccessStatusCode();
        var tag = Tag().Match(response.RequestMessage!.RequestUri!.AbsolutePath);
        return tag.Success ? Version.Parse(tag.Groups[1].Value) : null;
    }

    /// <summary>Nothing but numbers, because links and sentences are made from it. A test version has more in its name.</summary>
    [GeneratedRegex(@"/releases/tag/v(\d{1,4}(?:\.\d{1,4}){1,3})$", RegexOptions.ECMAScript)]
    private static partial Regex Tag();
}

/// <summary>Whether there is a newer version, and whether to look for one every day. Or a stand-in for it.</summary>
internal interface IUpdates
{
    bool IsOn { get; set; }
    bool LookedToday { get; }

    /// <summary>What the last look found, or null for nothing.</summary>
    Version? Newest { get; }

    /// <returns>False when GitHub could not be asked.</returns>
    Task<bool> LookAsync();
}

internal sealed class Updates : IUpdates
{
    /// <summary>For everybody here, because all of them use the same Zoba and only an administrator can open its window.</summary>
    private const string Shared = @"HKEY_LOCAL_MACHINE\SOFTWARE\Zoba";
    private const string Own = @"HKEY_CURRENT_USER\Software\Zoba";

    private static string Today => DateTime.Today.ToString("yyyy-MM-dd", CultureInfo.InvariantCulture);

    public bool IsOn
    {
        get => Registry.GetValue(Shared, "LookForUpdates", null) is not 0;
        set => Registry.SetValue(Shared, "LookForUpdates", value ? 1 : 0);
    }

    public bool LookedToday => Registry.GetValue(Own, "LookedForUpdates", null) as string == Today;

    public Version? Newest => Version.TryParse(Registry.GetValue(Own, "NewestVersion", null) as string, out var newest) ? newest : null;

    public async Task<bool> LookAsync()
    {
        try
        {
            var newest = await Releases.NewestAsync();
            Registry.SetValue(Own, "NewestVersion", newest?.ToString() ?? "");
            Registry.SetValue(Own, "LookedForUpdates", Today);
            return true;
        }
        catch (Exception e) when (e is HttpRequestException or TaskCanceledException)
        {
            return false;
        }
    }
}

/// <summary>Asks nobody, and finds what it was told to find.</summary>
internal sealed class DemoUpdates(string? published = null) : IUpdates
{
    public bool IsOn { get; set; } = true;
    public bool LookedToday => Looks > 0;
    public int Looks { get; private set; }
    public Version? Newest => LookedToday && published is not null ? Version.Parse(published) : null;

    public Task<bool> LookAsync()
    {
        Looks++;
        return Task.FromResult(true);
    }
}
