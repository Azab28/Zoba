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
        _session = new PhoneSession(_identity, _phones, _desk, _broker, _credentials, _log, NullLogger<PhoneSession>.Instance);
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
        TalkAsync(async pc =>
        {
            var state = await AskAsync(pc, new PhoneMessage("hello", ("phone", phoneId)));
            if (state.Type != "state") return state;
            var nonce = changeNonce?.Invoke(state["nonce"]) ?? state["nonce"];
            var signature = signer.Sign(PhoneSession.SignedText(_identity.Pin, phoneId, key, path, nonce));
            return await AskAsync(pc, new PhoneMessage("unlock", ("key", key), ("path", path), ("sig", signature)));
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
            var signature = _finger.Sign(PhoneSession.SignedText(_identity.Pin, id, "finger", "home", state["nonce"]));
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
        Assert.Equal("finger", await TalkAsync(async pc => (await AskAsync(pc, new PhoneMessage("hello", ("phone", id))))["away"]));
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
            Encoding.UTF8.GetString(PhoneSession.SignedText("P", "I", "tap", "home", "N")));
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
