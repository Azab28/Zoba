using Microsoft.Extensions.Logging.Abstractions;
using Zoba.Core;

namespace Zoba.Core.Tests;

public class UnlockBrokerTests
{
    private readonly MemoryStore _store = new();

    private UnlockBroker Broker(int timeoutMs = 5000) =>
        new(_store, NullLogger<UnlockBroker>.Instance, TimeSpan.FromMilliseconds(timeoutMs));

    private void SavePassword()
    {
        using var credential = new Credential("S-1-5-21-1-2-3-1001", "DEMO-PC", "Demo", "pä$$ كلمة");
        _store.Save(credential);
    }

    [Fact]
    public async Task Sends_the_credential_once_and_reports_success()
    {
        SavePassword();
        var broker = Broker();
        using var screen = await FakeScreen.ConnectAsync(broker);
        var unlock = broker.UnlockAsync("test", default);
        using var received = await screen.ReceiveAsync();
        Assert.Equal(@"DEMO-PC\Demo", received.Account);
        Assert.Equal("S-1-5-21-1-2-3-1001", received.Sid);
        Assert.Equal("pä$$ كلمة", received.Password.ToString());
        await screen.SubmittedAsync();
        await screen.ResultAsync(0);
        Assert.Equal(UnlockOutcome.Unlocked, await unlock);
        Assert.Equal(1, _store.Loads);
    }

    [Fact]
    public async Task Never_reads_the_password_when_nothing_is_locked()
    {
        SavePassword();
        Assert.Equal(UnlockOutcome.NotLocked, await Broker().UnlockAsync("test", default));
        Assert.Equal(0, _store.Loads);
    }

    [Fact]
    public async Task Says_when_no_password_is_saved()
    {
        var broker = Broker();
        using var screen = await FakeScreen.ConnectAsync(broker);
        Assert.Equal(UnlockOutcome.NoCredential, await broker.UnlockAsync("test", default));
    }

    [Theory]
    [InlineData(0xC000006D, 0xC000006A, UnlockOutcome.WrongPassword)]
    [InlineData(0xC000006A, 0, UnlockOutcome.WrongPassword)]
    [InlineData(0xC000006E, 0xC0000072, UnlockOutcome.Refused)]
    public async Task Tells_a_wrong_password_from_other_refusals(uint status, uint subStatus, UnlockOutcome expected)
    {
        SavePassword();
        var broker = Broker();
        using var screen = await FakeScreen.ConnectAsync(broker);
        var unlock = broker.UnlockAsync("test", default);
        (await screen.ReceiveAsync()).Dispose();
        await screen.SubmittedAsync();
        await screen.ResultAsync(status, subStatus);
        Assert.Equal(expected, await unlock);
    }

    [Fact]
    public async Task Does_not_repeat_a_refused_password_until_a_new_one_is_saved()
    {
        SavePassword();
        var broker = Broker();
        using var screen = await FakeScreen.ConnectAsync(broker);
        var first = broker.UnlockAsync("test", default);
        (await screen.ReceiveAsync()).Dispose();
        await screen.ResultAsync(0xC000006D, 0xC000006A);
        Assert.Equal(UnlockOutcome.WrongPassword, await first);

        Assert.Equal(UnlockOutcome.WrongPassword, await broker.UnlockAsync("test", default));
        Assert.Equal(1, _store.Loads);

        broker.CredentialChanged();
        var second = broker.UnlockAsync("test", default);
        (await screen.ReceiveAsync()).Dispose();
        await screen.ResultAsync(0);
        Assert.Equal(UnlockOutcome.Unlocked, await second);
    }

    [Fact]
    public async Task A_screen_that_vanishes_after_taking_the_credential_did_unlock()
    {
        SavePassword();
        var broker = Broker();
        var screen = await FakeScreen.ConnectAsync(broker);
        var unlock = broker.UnlockAsync("test", default);
        (await screen.ReceiveAsync()).Dispose();
        await screen.SubmittedAsync();
        screen.Dispose();
        Assert.Equal(UnlockOutcome.Unlocked, await unlock);
        await screen.Served;
        Assert.False(broker.ScreenIsWaiting);
    }

    [Fact]
    public async Task A_screen_that_vanishes_before_that_did_not()
    {
        SavePassword();
        var broker = Broker();
        var screen = await FakeScreen.ConnectAsync(broker);
        var unlock = broker.UnlockAsync("test", default);
        (await screen.ReceiveAsync()).Dispose();
        screen.Dispose();
        Assert.Equal(UnlockOutcome.TimedOut, await unlock);
    }

    [Fact]
    public async Task Gives_up_on_a_screen_that_never_answers()
    {
        SavePassword();
        var broker = Broker(timeoutMs: 100);
        using var screen = await FakeScreen.ConnectAsync(broker);
        Assert.Equal(UnlockOutcome.TimedOut, await broker.UnlockAsync("test", default));
    }

    [Fact]
    public async Task Rejects_a_client_that_does_not_speak_the_protocol()
    {
        var (server, client) = await Duplex.CreateAsync();
        var serving = Broker().ServeScreenAsync(server, default);
        await client.WriteAsync(new byte[ProviderProtocol.HeaderSize]);
        await Assert.ThrowsAsync<InvalidDataException>(() => serving);
    }

    [Fact]
    public void Rejects_a_damaged_credential()
    {
        using var credential = new Credential("S-1-5-21-1", "", "Demo", "secret");
        var data = credential.Encode();
        Assert.Throws<InvalidDataException>(() => Credential.Decode(data.AsSpan(0, data.Length - 1)));
        Assert.Throws<InvalidDataException>(() => Credential.Decode([.. data, 0]));
    }
}
