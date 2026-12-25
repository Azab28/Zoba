using System.Net;
using System.Net.Http;
using System.Net.Sockets;
using Zoba.Settings;

namespace Zoba.Windows.Tests;

public class UpdateTests
{
    [Theory]
    [InlineData("/releases/tag/v0.6.0", "0.6.0")]
    [InlineData("/releases/tag/v1.2", "1.2")]
    // Where GitHub sends you while nothing has been published.
    [InlineData("/releases", null)]
    [InlineData("/releases/tag/v0.6.0-beta", null)]
    [InlineData("/releases/tag/nightly", null)]
    public async Task The_newest_version_is_in_the_address_that_GitHub_sends_you_to(string address, string? version)
    {
        using var gitHub = new FakeGitHub(address);
        Assert.Equal(version, (await Releases.NewestAsync(gitHub.Project))?.ToString());
        Assert.Equal("HEAD Zoba", gitHub.Question);
    }

    [Fact]
    public async Task A_project_that_is_not_there_has_no_versions()
    {
        using var gitHub = new FakeGitHub(status: HttpStatusCode.NotFound);
        Assert.Null(await Releases.NewestAsync(gitHub.Project));
    }

    [Fact]
    public async Task Trouble_is_not_taken_for_an_answer()
    {
        using (var gitHub = new FakeGitHub(status: HttpStatusCode.ServiceUnavailable))
            await Assert.ThrowsAsync<HttpRequestException>(() => Releases.NewestAsync(gitHub.Project));
        await Assert.ThrowsAsync<HttpRequestException>(() => Releases.NewestAsync($"http://localhost:{FreePort()}/nobody/there"));
    }

    [Fact]
    public void The_files_have_the_names_that_are_published()
    {
        var version = new Version(0, 6, 0);
        Assert.Equal("https://github.com/Azab28/Zoba/releases/tag/v0.6.0", Releases.Page(version));
        Assert.Equal("https://github.com/Azab28/Zoba/releases/download/v0.6.0/ZobaPC-Setup-0.6.0.exe", Releases.Setup(version));
        Assert.Matches(@"^https://github\.com/Azab28/Zoba/issues/new\?template=bug_report\.yml&version=Zoba%20PC%20\d+\.\d+\.\d+&system=Windows%201[01]%2C%20build%20\d+$",
            Releases.Report());
    }

    /// <summary>Answers like GitHub, on this computer.</summary>
    private sealed class FakeGitHub : IDisposable
    {
        private readonly HttpListener _listener = new();

        public string Project { get; }
        public string? Question { get; private set; }

        public FakeGitHub(string latest = "/releases", HttpStatusCode status = HttpStatusCode.OK)
        {
            var server = $"http://localhost:{FreePort()}";
            Project = server + "/Somebody/Something";
            _listener.Prefixes.Add(server + "/");
            _listener.Start();
            _ = Task.Run(async () =>
            {
                while (_listener.IsListening)
                {
                    var context = await _listener.GetContextAsync();
                    var isFirst = context.Request.RawUrl == "/Somebody/Something/releases/latest";
                    if (isFirst) Question = $"{context.Request.HttpMethod} {context.Request.UserAgent}";
                    if (isFirst && status == HttpStatusCode.OK) context.Response.Redirect(Project + latest);
                    else context.Response.StatusCode = (int)status;
                    context.Response.Close();
                }
            });
        }

        public void Dispose() => _listener.Close();
    }

    private static int FreePort()
    {
        using var listener = new TcpListener(IPAddress.Loopback, 0);
        listener.Start();
        return ((IPEndPoint)listener.LocalEndpoint).Port;
    }
}
