using System.ComponentModel;
using System.IO;
using System.IO.Pipes;
using System.Security.AccessControl;
using System.Security.Principal;
using Microsoft.Extensions.Logging;
using Microsoft.Extensions.Logging.Abstractions;
using Zoba.Core;
using Zoba.Service;

namespace Zoba.Windows.Tests;

/// <summary>
/// The Windows-only parts, as far as an ordinary user can check them: nothing here is installed,
/// saved or signed in to. What needs SYSTEM is checked in the virtual machine instead.
/// </summary>
public class WindowsTests
{
    private readonly string _pipeName = $"zoba.test.{Guid.NewGuid():N}";

    private sealed class EchoPipe(string name, ILogger logger, params WellKnownSidType[] allowed)
        : PipeWorker(name, logger, allowed)
    {
        protected override async Task ServeAsync(Stream client, CancellationToken cancel)
        {
            var one = new byte[1];
            await client.ReadExactlyAsync(one, cancel);
            await client.WriteAsync(one, cancel);
        }
    }

    private NamedPipeClientStream Client() => new(
        ".", _pipeName, PipeDirection.InOut, PipeOptions.Asynchronous, TokenImpersonationLevel.Identification);

    [Fact]
    public async Task A_client_on_the_list_can_talk_and_the_pipe_comes_back_for_the_next_one()
    {
        // Only SYSTEM may open a second instance next to a live one. Here that is refused, so this
        // also shows the pipe recovering by itself.
        using var pipe = new EchoPipe(_pipeName, NullLogger.Instance, WellKnownSidType.AuthenticatedUserSid);
        await pipe.StartAsync(default);
        for (byte i = 1; i <= 3; i++)
        {
            await using var client = Client();
            await client.ConnectAsync(5000);
            await client.WriteAsync(new[] { i });
            Assert.Equal(i, client.ReadByte());
        }
        await pipe.StopAsync(default);
    }

    [Fact]
    public async Task The_pipe_turns_the_network_away()
    {
        using var pipe = new EchoPipe(_pipeName, NullLogger.Instance, WellKnownSidType.AuthenticatedUserSid);
        await pipe.StartAsync(default);
        await using var client = Client();
        await client.ConnectAsync(5000);
        var rules = client.GetAccessControl().GetAccessRules(true, true, typeof(SecurityIdentifier)).Cast<PipeAccessRule>().ToList();
        Assert.Contains(rules, rule =>
            rule.AccessControlType == AccessControlType.Deny && ((SecurityIdentifier)rule.IdentityReference).IsWellKnown(WellKnownSidType.NetworkSid));
        Assert.Equal(3, rules.Count);
        await pipe.StopAsync(default);
    }

    [Fact]
    public async Task An_ordinary_program_cannot_connect_to_a_system_only_pipe()
    {
        using var pipe = new EchoPipe(_pipeName, NullLogger.Instance);
        await pipe.StartAsync(default);
        await using var client = Client();
        await Assert.ThrowsAsync<UnauthorizedAccessException>(() => client.ConnectAsync(5000));
        await pipe.StopAsync(default);
    }

    [Fact]
    public async Task The_tool_will_not_give_a_password_to_a_pipe_of_an_ordinary_program()
    {
        // It says whose it is, because GitHub runs this as administrator, and what such a program makes belongs to
        // the administrators.
        var me = WindowsIdentity.GetCurrent().User!;
        var security = new PipeSecurity();
        security.SetOwner(me);
        security.AddAccessRule(new PipeAccessRule(me, PipeAccessRights.FullControl, AccessControlType.Allow));
        await using var pipe = NamedPipeServerStreamAcl.Create(
            _pipeName, PipeDirection.InOut, 1, PipeTransmissionMode.Byte, PipeOptions.Asynchronous, 0, 0, security);
        await using var client = Client();
        await client.ConnectAsync(5000);
        Assert.Throws<UnauthorizedAccessException>(() => ControlClient.ThrowUnlessTrusted(client));
    }

    /// <summary>Only that Windows knows the calls. As SYSTEM the second one would lock the screen.</summary>
    [Fact]
    public void Only_SYSTEM_may_lock_the_screen_of_somebody_else()
    {
        var power = new WindowsPower(NullLogger<WindowsPower>.Instance);
        _ = power.CanSleep;
        Assert.Equal(1314, Assert.Throws<Win32Exception>(power.Lock).NativeErrorCode);
    }

    [Fact]
    public void A_wrong_account_is_not_accepted() =>
        Assert.Null(new WindowsCredentialValidator().FindSid(".", "zoba-no-such-user", "not a password"));
}
