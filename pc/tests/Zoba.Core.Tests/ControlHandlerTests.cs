using System.Net;
using Microsoft.Extensions.Logging.Abstractions;
using Zoba.Core;

namespace Zoba.Core.Tests;

public class ControlHandlerTests
{
    private readonly MemorySecrets _secrets = new();
    private readonly MemoryStore _store = new();
    private readonly UnlockBroker _broker;
    private readonly PhoneBook _phones;
    private readonly PairingDesk _desk = new();
    private readonly ControlHandler _handler;
    private HomeAddress? _address = new(IPAddress.Parse("192.168.1.9"), "001A2B3C4D5E");

    public ControlHandlerTests()
    {
        _broker = new UnlockBroker(_store, NullLogger<UnlockBroker>.Instance, TimeSpan.FromSeconds(5));
        _phones = new PhoneBook(_secrets);
        _handler = new ControlHandler(
            _broker, _store, new FakeValidator("right"), _secrets, PcIdentity.LoadOrCreate(_secrets), _phones, _desk,
            new RequestLog(_secrets), NullLogger<ControlHandler>.Instance, () => _address);
    }

    private async Task<ControlResponse> AskAsync(ControlRequest request, string? password = null)
    {
        var (server, client) = await Duplex.CreateAsync();
        await using (server)
        await using (client)
        {
            var handling = _handler.HandleAsync(server, default);
            await ControlProtocol.WriteAsync(client, request, default);
            if (password is not null)
            {
                using var typed = new Credential("-", "DEMO-PC", "Demo", password);
                await Frames.WriteAsync(client, typed.Encode(), default);
            }
            var response = await ControlProtocol.ReadAsync<ControlResponse>(client, default);
            await handling;
            return response;
        }
    }

    private async Task<Overview> LookAsync() => (await AskAsync(new(ControlCommand.Overview))).Overview!;

    [Fact]
    public async Task Saves_a_password_only_after_Windows_accepts_it()
    {
        Assert.Equal(ControlError.WrongPassword, (await AskAsync(new(ControlCommand.SaveCredential), "wrong")).Error);
        Assert.Null((await LookAsync()).Account);

        Assert.True((await AskAsync(new(ControlCommand.SaveCredential), "right")).Ok);
        Assert.Equal(@"DEMO-PC\Demo", (await LookAsync()).Account);
        using var saved = _store.Load();
        Assert.Equal("S-1-5-21-1-2-3-1001", saved!.Sid);
    }

    [Fact]
    public async Task Forgets_the_password()
    {
        await AskAsync(new(ControlCommand.SaveCredential), "right");
        Assert.True((await AskAsync(new(ControlCommand.ForgetCredential))).Ok);
        Assert.Null((await LookAsync()).Account);
    }

    [Fact]
    public async Task Runs_a_test_unlock_and_remembers_how_it_went()
    {
        Assert.Equal(ControlError.NoPassword, (await AskAsync(new(ControlCommand.TestUnlock))).Error);
        await AskAsync(new(ControlCommand.SaveCredential), "right");
        Assert.Equal(ControlError.BadDelay, (await AskAsync(new(ControlCommand.TestUnlock, 9999))).Error);

        using var screen = await FakeScreen.ConnectAsync(_broker);
        Assert.True((await AskAsync(new(ControlCommand.TestUnlock))).Ok);
        (await screen.ReceiveAsync()).Dispose();
        await screen.ResultAsync(0);
        for (var i = 0; i < 200 && (await LookAsync()).TestIsRunning; i++) await Task.Delay(10);
        var newest = (await LookAsync()).Log[0];
        Assert.Equal((LogAction.UnlockTest, UnlockOutcome.Unlocked), (newest.Action, newest.Outcome));
    }

    [Fact]
    public async Task Shows_a_pairing_code_until_it_is_closed()
    {
        var code = (await AskAsync(new(ControlCommand.OpenPairing))).PairingCode!;
        Assert.StartsWith("ZOBA1?", code);
        Assert.Contains("&a=192.168.1.9&p=47820&m=001A2B3C4D5E&k=", code);
        Assert.NotNull((await LookAsync()).PairingExpires);
        await AskAsync(new(ControlCommand.ClosePairing));
        Assert.Null((await LookAsync()).PairingExpires);

        _address = null;
        Assert.Equal(ControlError.NoNetwork, (await AskAsync(new(ControlCommand.OpenPairing))).Error);
    }

    [Fact]
    public async Task Lists_and_removes_phones()
    {
        var phone = _phones.Add("Pixel", PhoneKey.NewPublic(), null, "");
        var shown = Assert.Single((await LookAsync()).Phones);
        Assert.Equal(("Pixel", false), (shown.Name, shown.HasFinger));
        Assert.True((await AskAsync(new(ControlCommand.RemovePhone, PhoneId: phone.Id))).Ok);
        Assert.Empty((await LookAsync()).Phones);
        Assert.Equal(ControlError.UnknownPhone, (await AskAsync(new(ControlCommand.RemovePhone, PhoneId: phone.Id))).Error);
    }

    [Fact]
    public async Task Erasing_leaves_no_secret_behind()
    {
        _phones.Add("Pixel", PhoneKey.NewPublic(), null, "");
        Assert.True((await AskAsync(new(ControlCommand.Erase))).Ok);
        Assert.Null(_secrets.Load("Phones"));
        Assert.Null(_secrets.Load("Identity"));
    }
}
