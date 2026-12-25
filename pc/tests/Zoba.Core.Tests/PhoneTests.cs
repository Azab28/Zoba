using System.Buffers.Text;
using System.Net;
using System.Net.Security;
using System.Net.Sockets;
using System.Security.Authentication;
using System.Security.Cryptography;
using System.Text;
using Microsoft.Extensions.Logging.Abstractions;
using Zoba.Core;

namespace Zoba.Core.Tests;

/// <summary>A phone's key, made the way Android makes it.</summary>
internal sealed class PhoneKey : IDisposable
{
    private readonly ECDsa _key = ECDsa.Create(ECCurve.NamedCurves.nistP256);
    public byte[] Public => _key.ExportSubjectPublicKeyInfo();
    public string Sign(byte[] text) =>
        Base64Url.EncodeToString(_key.SignData(text, HashAlgorithmName.SHA256, DSASignatureFormat.Rfc3279DerSequence));
    public void Dispose() => _key.Dispose();

    public static byte[] NewPublic()
    {
        using var key = new PhoneKey();
        return key.Public;
    }
}

public sealed class PhoneTests : IDisposable
{
    private readonly MemorySecrets _secrets = new();
    private readonly CredentialStore _credentials;
    private readonly UnlockBroker _broker;
    private readonly PcIdentity _identity;
    private readonly PhoneBook _phones;
    private readonly PairingDesk _desk = new();
    private readonly RequestLog _log;
    private readonly FakePower _power = new();
    private readonly PhoneSession _session;
    private readonly PhoneKey _tap = new();
    private readonly PhoneKey _finger = new();

    public PhoneTests()
    {
        _credentials = new CredentialStore(_secrets);
        _broker = new UnlockBroker(_credentials, NullLogger<UnlockBroker>.Instance, TimeSpan.FromSeconds(5));
        _identity = PcIdentity.LoadOrCreate(_secrets);
        _phones = new PhoneBook(_secrets);
        _log = new RequestLog(_secrets);
        _session = new PhoneSession(
            _identity, _phones, _desk, _broker, _credentials, _log, _power, NullLogger<PhoneSession>.Instance, TimeSpan.FromSeconds(2));
        using var credential = new Credential("S-1-5-21-1-2-3-1001", "DEMO-PC", "Demo", "secret");
        _credentials.Save(credential);
    }

    public void Dispose()
    {
        _identity.Dispose();
        _tap.Dispose();
        _finger.Dispose();
    }

    /// <summary>The phone's end of one conversation.</summary>
    private async Task<T> TalkAsync<T>(Func<Stream, Task<T>> phone)
    {
        var (server, client) = await Duplex.CreateAsync();
        await using (client)
        {
            var serving = Task.Run(async () =>
            {
                await using (server) await _session.ServeAsync(server, default);
            });
            try { return await phone(client); }
            finally
            {
                client.Dispose();
                await serving.ContinueWith(_ => { }).WaitAsync(TimeSpan.FromSeconds(10));
            }
        }
    }

    private static async Task<PhoneMessage> AskAsync(Stream pc, PhoneMessage message)
    {
        await message.WriteAsync(pc, default);
        return await PhoneMessage.ReadAsync(pc, default);
    }

    private Task<PhoneMessage> PairAsync(string secret, string old = "", bool finger = true) => TalkAsync(pc => AskAsync(pc,
        new PhoneMessage("pair", ("secret", secret), ("name", "تلفون الشغل"),
            ("tap", Base64Url.EncodeToString(_tap.Public)),
            ("finger", finger ? Base64Url.EncodeToString(_finger.Public) : ""), ("old", old))));

    private Task<PhoneMessage> UnlockAsync(
        string phoneId, PhoneKey signer, string key, string path = "home", Func<string, string>? changeNonce = null) =>
        RequestAsync("unlock", phoneId, signer, key, path, changeNonce);

    /// <param name="signed">What the signature is for, when that is not the same.</param>
    private Task<PhoneMessage> RequestAsync(
        string what, string phoneId, PhoneKey signer, string key, string path = "home", Func<string, string>? changeNonce = null,
        string? signed = null) =>
        TalkAsync(async pc =>
        {
            var state = await AskAsync(pc, new PhoneMessage("hello", ("phone", phoneId)));
            if (state.Type != "state") return state;
            var nonce = changeNonce?.Invoke(state["nonce"]) ?? state["nonce"];
            var signature = signer.Sign(PhoneSession.SignedText(signed ?? what, _identity.Pin, phoneId, key, path, nonce));
            return await AskAsync(pc, new PhoneMessage(what, ("key", key), ("path", path), ("sig", signature)));
        });

    [Fact]
    public async Task A_paired_phone_unlocks_with_either_key()
    {
        var id = (await PairAsync(_desk.Open()))["phone"];
        foreach (var (signer, key) in new[] { (_finger, "finger"), (_tap, "tap") })
        {
            using var screen = await FakeScreen.ConnectAsync(_broker);
            var unlocking = UnlockAsync(id, signer, key);
            using var received = await screen.ReceiveAsync();
            Assert.Equal("secret", received.Password.ToString());
            await screen.ResultAsync(0);
            Assert.Equal("unlocked", (await unlocking)["outcome"]);
        }
        Assert.Equal([LogAction.UnlockWithTap, LogAction.UnlockWithFinger, LogAction.PhonePaired], _log.Entries.Select(entry => entry.Action));
        Assert.All(_log.Entries, entry => Assert.Equal("تلفون الشغل", entry.Who));
        Assert.NotNull(_phones.All[0].LastUsed);
    }

    [Fact]
    public async Task A_request_that_is_not_the_phones_own_is_refused()
    {
        var id = (await PairAsync(_desk.Open()))["phone"];
        using var stranger = new PhoneKey();
        using var screen = await FakeScreen.ConnectAsync(_broker);
        string? seen = null;

        Assert.Equal("signature", (await UnlockAsync(id, stranger, "finger"))["why"]);
        Assert.Equal("signature", (await UnlockAsync(id, _tap, "finger"))["why"]);
        Assert.Equal("signature", (await UnlockAsync(id, _tap, "tap", path: "away"))["why"]);
        Assert.Equal("signature", (await UnlockAsync(id, _tap, "tap", changeNonce: _ => "AAAA"))["why"]);
        // A signature recorded from one conversation is worth nothing in the next.
        await TalkAsync(async pc => seen = (await AskAsync(pc, new PhoneMessage("hello", ("phone", id))))["nonce"]);
        Assert.Equal("signature", (await UnlockAsync(id, _tap, "tap", changeNonce: _ => seen!))["why"]);
        Assert.Equal("unpaired", (await UnlockAsync("someone-else", _tap, "tap"))["why"]);
        Assert.True(_broker.ScreenIsWaiting);
    }

    [Fact]
    public async Task From_outside_only_a_fingerprint_unlocks()
    {
        var id = (await PairAsync(_desk.Open()))["phone"];
        using var screen = await FakeScreen.ConnectAsync(_broker);
        Assert.Equal("signature", (await UnlockAsync(id, _tap, "tap", path: "away"))["why"]);

        var unlocking = UnlockAsync(id, _finger, "finger", path: "away");
        using var received = await screen.ReceiveAsync();
        await screen.ResultAsync(0);
        Assert.Equal("unlocked", (await unlocking)["outcome"]);
        // The owner has to be able to see it afterwards.
        Assert.Equal((LogAction.UnlockFromOutside, "تلفون الشغل"), (_log.Entries[0].Action, _log.Entries[0].Who));
    }

    [Fact]
    public async Task A_paired_phone_locks_the_computer_puts_it_to_sleep_and_shuts_it_down()
    {
        var id = (await PairAsync(_desk.Open()))["phone"];
        _power.OnLock = () => _ = FakeScreen.ConnectAsync(_broker);

        Assert.Equal("done", (await RequestAsync("lock", id, _tap, "tap"))["outcome"]);
        Assert.True(_broker.ScreenIsWaiting);
        // Nothing is left to do then, and that is fine.
        Assert.Equal("done", (await RequestAsync("lock", id, _tap, "tap"))["outcome"]);
        Assert.Equal("done", (await RequestAsync("sleep", id, _tap, "tap"))["outcome"]);
        Assert.Equal("done", (await RequestAsync("off", id, _tap, "tap"))["outcome"]);

        Assert.Equal(["lock", "sleep", "off"], _power.Done);
        Assert.Equal(
            [LogAction.ShutDown, LogAction.Sleep, LogAction.Lock, LogAction.Lock, LogAction.PhonePaired],
            _log.Entries.Select(entry => entry.Action));
        Assert.All(_log.Entries, entry => Assert.Equal("تلفون الشغل", entry.Who));
        Assert.NotNull(_phones.All[0].LastUsed);
    }

    [Fact]
    public async Task From_outside_a_tap_locks_and_does_nothing_else()
    {
        var id = (await PairAsync(_desk.Open()))["phone"];
        _power.OnLock = () => _ = FakeScreen.ConnectAsync(_broker);
        Assert.Equal("done", (await RequestAsync("lock", id, _tap, "tap", path: "away"))["outcome"]);
        Assert.Equal("signature", (await RequestAsync("sleep", id, _tap, "tap", path: "away"))["why"]);
        Assert.Equal("signature", (await RequestAsync("off", id, _tap, "tap", path: "away"))["why"]);
        Assert.Equal(["lock"], _power.Done);

        Assert.Equal("done", (await RequestAsync("sleep", id, _finger, "finger", path: "away"))["outcome"]);
        Assert.Equal("done", (await RequestAsync("off", id, _finger, "finger", path: "away"))["outcome"]);
    }

    [Fact]
    public async Task A_signature_for_one_thing_is_worth_nothing_for_another()
    {
        var id = (await PairAsync(_desk.Open()))["phone"];
        using var screen = await FakeScreen.ConnectAsync(_broker);
        foreach (var (asked, signed) in new[] { ("unlock", "lock"), ("off", "lock"), ("sleep", "off"), ("lock", "unlock") })
            Assert.Equal("signature", (await RequestAsync(asked, id, _tap, "tap", signed: signed))["why"]);
        Assert.Empty(_power.Done);
        Assert.True(_broker.ScreenIsWaiting);
    }

    [Fact]
    public async Task The_phone_hears_what_Windows_did_not_do()
    {
        var id = (await PairAsync(_desk.Open()))["phone"];
        // Windows took it, but no sign-in screen came up.
        Assert.Equal("failed", (await RequestAsync("lock", id, _tap, "tap"))["outcome"]);
        _power.CanSleep = false;
        Assert.Equal("failed", (await RequestAsync("sleep", id, _tap, "tap"))["outcome"]);
        Assert.Equal(["lock"], _power.Done);

        (_power.Refuses, _power.CanSleep) = (true, true);
        foreach (var what in new[] { "lock", "sleep", "off" })
            Assert.Equal("failed", (await RequestAsync(what, id, _tap, "tap"))["outcome"]);
        // The window only shows what did happen. The event log has the rest.
        Assert.Equal(LogAction.PhonePaired, Assert.Single(_log.Entries).Action);
    }

    [Fact]
    public async Task A_removed_phone_is_refused()
    {
        var id = (await PairAsync(_desk.Open()))["phone"];
        Assert.True(_phones.Remove(id));
        Assert.Equal("unpaired", (await UnlockAsync(id, _tap, "tap"))["why"]);
    }

    [Fact]
    public async Task A_phone_removed_while_it_waits_for_the_finger_is_refused()
    {
        var id = (await PairAsync(_desk.Open()))["phone"];
        var answer = await TalkAsync(async pc =>
        {
            var state = await AskAsync(pc, new PhoneMessage("hello", ("phone", id)));
            Assert.True(_phones.Remove(id));
            var signature = _finger.Sign(PhoneSession.SignedText("unlock", _identity.Pin, id, "finger", "home", state["nonce"]));
            return await AskAsync(pc, new PhoneMessage("unlock", ("key", "finger"), ("path", "home"), ("sig", signature)));
        });
        Assert.Equal("refused", answer.Type);
        Assert.Equal("unpaired", answer["why"]);
        // The settings window reads a rejection with a name as a wrong signature, which this is not.
        Assert.Equal((LogAction.Rejected, ""), (_log.Entries[0].Action, _log.Entries[0].Who));
    }

    [Fact]
    public async Task A_phone_without_a_fingerprint_has_only_the_tap_key()
    {
        var id = (await PairAsync(_desk.Open(), finger: false))["phone"];
        Assert.Equal("signature", (await UnlockAsync(id, _finger, "finger"))["why"]);
        Assert.Equal("not-locked", (await UnlockAsync(id, _tap, "tap"))["outcome"]);
    }

    [Fact]
    public async Task A_pairing_code_works_once_and_not_after_five_wrong_tries()
    {
        var code = _desk.Open();
        Assert.Equal("paired", (await PairAsync(code)).Type);
        Assert.Equal("code", (await PairAsync(code))["why"]);

        code = _desk.Open();
        for (var i = 0; i < 5; i++) await PairAsync("wrong");
        Assert.Equal("code", (await PairAsync(code))["why"]);

        var expired = new PairingDesk(TimeSpan.Zero);
        Assert.False(expired.Redeem(expired.Open()));
    }

    [Fact]
    public async Task Pairing_again_replaces_the_phone_and_survives_a_restart()
    {
        var first = (await PairAsync(_desk.Open()))["phone"];
        var second = (await PairAsync(_desk.Open(), old: first))["phone"];
        Assert.Equal(second, Assert.Single(new PhoneBook(_secrets).All).Id);
        Assert.Equal(_identity.Pin, PcIdentity.LoadOrCreate(_secrets).Pin);
        Assert.Equal(2, new RequestLog(_secrets).Entries.Count);
    }

    [Fact]
    public async Task The_phone_hears_what_state_the_computer_is_in()
    {
        var id = (await PairAsync(_desk.Open()))["phone"];
        Task<(string, string)> StateAsync() => TalkAsync(async pc =>
        {
            var state = await AskAsync(pc, new PhoneMessage("hello", ("phone", id)));
            return (state["lock"], state["ready"]);
        });
        Assert.Equal(("open", "yes"), await StateAsync());
        // Older versions do not say this, and refuse the way in from outside.
        Task<string> SaysAsync(string field) => TalkAsync(async pc => (await AskAsync(pc, new PhoneMessage("hello", ("phone", id))))[field]);
        Assert.Equal("finger", await SaysAsync("away"));
        // What the phone may offer besides unlocking. Older versions do not say this either.
        Assert.Equal("hear,lock,off,sleep", await SaysAsync("can"));
        _power.CanSleep = false;
        Assert.Equal("hear,lock,off", await SaysAsync("can"));
        using var screen = await FakeScreen.ConnectAsync(_broker);
        _credentials.Delete();
        Assert.Equal(("locked", "no-password"), await StateAsync());
    }

    [Theory]
    [InlineData("zoba1 hello\nphone=1\nphone=2\n")]
    [InlineData("zoba1 hello\nphone=1")]
    [InlineData("zoba1 hello\nphone\n")]
    [InlineData("zoba1 hello\nphone=1\r\n")]
    [InlineData("zoba2 hello\nphone=1\n")]
    [InlineData("")]
    public void Malformed_messages_are_turned_down(string text) =>
        Assert.Throws<InvalidDataException>(() => PhoneMessage.Decode(Encoding.UTF8.GetBytes(text)));

    [Fact]
    public void Messages_match_the_phones_half()
    {
        // The same texts are checked in android/core/src/test. Change both or neither.
        Assert.Equal("zoba1 hello\nphone=a=b\nname=تلفون\n",
            Encoding.UTF8.GetString(new PhoneMessage("hello", ("phone", "a=b"), ("name", "تلفون")).Encode()));
        Assert.Equal("zoba1 unlock\npc=P\nphone=I\nkey=tap\npath=home\nnonce=N\n",
            Encoding.UTF8.GetString(PhoneSession.SignedText("unlock", "P", "I", "tap", "home", "N")));
        Assert.Equal("zoba1 off\npc=P\nphone=I\nkey=finger\npath=away\nnonce=N\n",
            Encoding.UTF8.GetString(PhoneSession.SignedText("off", "P", "I", "finger", "away", "N")));
        Assert.Equal("ZOBA1?n=Demo%20%26%20PC&a=192.168.1.9&p=47820&m=001A2B3C4D5E&k=PIN&s=SECRET",
            PairingCode.Build("Demo & PC", new HomeAddress(IPAddress.Parse("192.168.1.9"), "001A2B3C4D5E"), 47820, "PIN", "SECRET"));
    }

    [Fact]
    public async Task Works_over_the_network_with_the_key_from_the_code()
    {
        using var stop = new CancellationTokenSource();
        var port = FreePort();
        var running = new PhoneServer(
            _identity, _session, NullLogger<PhoneServer>.Instance, () => new HomeAddress(IPAddress.Loopback, "001A2B3C4D5E"), "DEMO-PC")
            .RunAsync(IPAddress.Loopback, port, stop.Token);
        var id = _phones.Add("Pixel", _tap.Public, null, "").Id;

        string? pin = null;
        using (var tcp = await ConnectAsync(port))
        await using (var tls = new SslStream(tcp.GetStream(), false, (_, certificate, _, _) =>
        {
            var key = ((System.Security.Cryptography.X509Certificates.X509Certificate2)certificate!).PublicKey;
            pin = Base64Url.EncodeToString(SHA256.HashData(key.ExportSubjectPublicKeyInfo()));
            return true;
        }))
        {
            await tls.AuthenticateAsClientAsync("zoba");
            Assert.True(tls.SslProtocol is SslProtocols.Tls12 or SslProtocols.Tls13);
            Assert.Equal("state", (await AskAsync(tls, new PhoneMessage("hello", ("phone", id)))).Type);
        }
        Assert.Equal(_identity.Pin, pin);

        using var udp = new UdpClient(new IPEndPoint(IPAddress.Loopback, 0));
        var server = new IPEndPoint(IPAddress.Loopback, port);
        await udp.SendAsync(Encoding.UTF8.GetBytes("rubbish"), server);
        await udp.SendAsync(new PhoneMessage("find", ("pc", "another")).Encode(), server);
        await udp.SendAsync(new PhoneMessage("find", ("pc", _identity.Pin)).Encode(), server);
        var answer = PhoneMessage.Decode((await udp.ReceiveAsync().WaitAsync(TimeSpan.FromSeconds(5))).Buffer);
        Assert.Equal(("here", _identity.Pin), (answer.Type, answer["pc"]));
        // A phone that looks for any computer has nothing to ask for by name.
        await udp.SendAsync(new PhoneMessage("find").Encode(), server);
        answer = PhoneMessage.Decode((await udp.ReceiveAsync().WaitAsync(TimeSpan.FromSeconds(5))).Buffer);
        Assert.Equal(
            ("here", _identity.Pin, "DEMO-PC", "001A2B3C4D5E"), (answer.Type, answer["pc"], answer["name"], answer["mac"]));

        await stop.CancelAsync();
        await running.WaitAsync(TimeSpan.FromSeconds(5));
    }

    [Fact]
    public async Task It_tells_the_phone_that_it_heard_the_wake_signal()
    {
        using var stop = new CancellationTokenSource();
        var port = FreePort();
        var here = new HomeAddress(IPAddress.Loopback, "001A2B3C4D5E");
        var running = new PhoneServer(_identity, _session, NullLogger<PhoneServer>.Instance, () => here, "DEMO-PC")
            .RunAsync(IPAddress.Loopback, port, stop.Token);
        using (await ConnectAsync(port)) { }
        using var phone = new UdpClient(new IPEndPoint(IPAddress.Loopback, 0));

        async Task<(string, string, string)> SignalAsync(string card)
        {
            await phone.SendAsync(Signal(card), new IPEndPoint(IPAddress.Loopback, port));
            var answer = PhoneMessage.Decode((await phone.ReceiveAsync().WaitAsync(TimeSpan.FromSeconds(5))).Buffer);
            return (answer.Type, answer["pc"], answer["card"]);
        }
        Assert.Equal(("heard", _identity.Pin, "cable"), await SignalAsync("001A2B3C4D5E"));
        Assert.Equal(("heard", _identity.Pin, "other"), await SignalAsync("001A2B3C4D5F"));
        // Few computers can be turned on that way.
        here = here with { IsWired = false };
        Assert.Equal(("heard", _identity.Pin, "wifi"), await SignalAsync("001A2B3C4D5E"));

        await stop.CancelAsync();
        await running.WaitAsync(TimeSpan.FromSeconds(5));
    }

    private static byte[] Signal(string card) =>
        [.. Enumerable.Repeat((byte)0xFF, 6), .. Enumerable.Repeat(Convert.FromHexString(card), 16).SelectMany(mac => mac)];

    [Fact]
    public void Only_a_whole_wake_signal_counts()
    {
        var signal = Signal("001A2B3C4D5E");
        Assert.Equal("001A2B3C4D5E", MagicPacket.Target(signal));
        Assert.Null(MagicPacket.Target(signal.AsSpan(0, 101)));
        Assert.Null(MagicPacket.Target([.. signal, 0]));
        Assert.Null(MagicPacket.Target([]));
        for (var i = 0; i < signal.Length; i += 5)
        {
            byte[] broken = [.. signal];
            broken[i] ^= 1;
            Assert.Null(MagicPacket.Target(broken));
        }
    }

    private static async Task<TcpClient> ConnectAsync(int port)
    {
        for (var attempt = 0; ; attempt++)
        {
            var client = new TcpClient();
            try
            {
                await client.ConnectAsync(IPAddress.Loopback, port);
                return client;
            }
            catch (SocketException) when (attempt < 50)
            {
                client.Dispose();
                await Task.Delay(50);
            }
        }
    }

    private static int FreePort()
    {
        using var probe = new TcpListener(IPAddress.Loopback, 0);
        probe.Start();
        return ((IPEndPoint)probe.LocalEndpoint).Port;
    }
}
