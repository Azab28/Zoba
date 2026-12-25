using System.Net;
using System.Net.Security;
using System.Net.Sockets;
using System.Security.Authentication;
using System.Security.Cryptography.X509Certificates;
using Microsoft.Extensions.Logging;

namespace Zoba.Core;

/// <summary>
/// Listens for phones on the home network. The Windows firewall rule keeps everyone else out; what
/// gets through is encrypted, and still has to belong to a paired phone.
/// </summary>
/// <param name="findAddress">Tells a phone that looks for any computer which network card to wake.</param>
/// <param name="name">What that phone calls this computer. Its Windows name unless a test says otherwise.</param>
public sealed class PhoneServer(
    PcIdentity identity, PhoneSession session, ILogger<PhoneServer> logger, Func<HomeAddress?>? findAddress = null, string? name = null)
{
    public const int DefaultPort = 47820;
    private const int MaxClients = 16;
    private static readonly TimeSpan HandshakeLimit = TimeSpan.FromSeconds(10);
    private static readonly TimeSpan RetryDelay = TimeSpan.FromSeconds(5);

    private readonly Func<HomeAddress?> _findAddress = findAddress ?? HomeAddress.Find;
    private readonly SemaphoreSlim _places = new(MaxClients, MaxClients);
    private readonly SslServerAuthenticationOptions _tls = new()
    {
        // Self-signed: there is no chain to look up on the internet.
        ServerCertificateContext = SslStreamCertificateContext.Create(identity.Certificate, additionalCertificates: null, offline: true),
        EnabledSslProtocols = SslProtocols.Tls12 | SslProtocols.Tls13,
        CertificateRevocationCheckMode = X509RevocationMode.NoCheck,
    };

    public Task RunAsync(IPAddress address, int port, CancellationToken cancel) => Task.WhenAll(
        KeepTryingAsync("phone port", () => AcceptAsync(address, port, cancel), cancel),
        KeepTryingAsync("search port", () => AnswerSearchesAsync(address, port, cancel), cancel));

    private async Task AcceptAsync(IPAddress address, int port, CancellationToken cancel)
    {
        using var listener = new TcpListener(address, port);
        // No other program may listen on the same port next to this one.
        if (OperatingSystem.IsWindows()) listener.ExclusiveAddressUse = true;
        listener.Start();
        logger.LogInformation("Waiting for phones on port {Port}.", port);
        while (true)
        {
            await _places.WaitAsync(cancel);
            TcpClient client;
            try { client = await listener.AcceptTcpClientAsync(cancel); }
            catch
            {
                _places.Release();
                throw;
            }
            _ = ServeAsync(client, cancel);
        }
    }

    private async Task ServeAsync(TcpClient client, CancellationToken cancel)
    {
        try
        {
            using (client)
            {
                client.NoDelay = true;
                await using var stream = new SslStream(client.GetStream());
                using (var limit = CancellationTokenSource.CreateLinkedTokenSource(cancel))
                {
                    limit.CancelAfter(HandshakeLimit);
                    await stream.AuthenticateAsServerAsync(_tls, limit.Token);
                }
                await session.ServeAsync(stream, cancel);
                await stream.ShutdownAsync();
            }
        }
        // Phones walk out of range, and anyone on the network can send rubbish. Neither is an error here.
        catch (Exception e) when (e is IOException or AuthenticationException or InvalidDataException or OperationCanceledException or SocketException)
        {
            logger.LogDebug(e, "A phone connection ended early.");
        }
        catch (Exception e)
        {
            logger.LogError(e, "A phone connection failed.");
        }
        finally
        {
            _places.Release();
        }
    }

    /// <summary>
    /// The router may give this computer a new address, so phones that cannot find it shout its name. A
    /// phone that looks for computers to add shouts no name, and hears what it needs to turn this one on.
    /// Answering proves nothing by itself; the phone checks the key when it connects.
    ///
    /// The signal that wakes this computer arrives here too while it is on. Saying so tells the phone that the
    /// network lets it through, so that whatever keeps the computer from waking up is in Windows or the BIOS.
    /// </summary>
    private async Task AnswerSearchesAsync(IPAddress address, int port, CancellationToken cancel)
    {
        using var socket = new UdpClient(new IPEndPoint(address, port));
        while (true)
        {
            try
            {
                var question = await socket.ReceiveAsync(cancel);
                var answer = MagicPacket.Target(question.Buffer) is { } card ? Heard(card)
                    : PhoneMessage.Decode(question.Buffer) is { Type: "find" } message ? AnswerTo(message["pc"]) : null;
                if (answer is not null) await socket.SendAsync(answer.Encode(), question.RemoteEndPoint, cancel);
            }
            catch (InvalidDataException) { }
            // Windows reports here that an earlier answer did not arrive.
            catch (SocketException e) when (e.SocketErrorCode == SocketError.ConnectionReset) { }
        }
    }

    private PhoneMessage? AnswerTo(string wanted)
    {
        if (wanted == identity.Pin) return new PhoneMessage("here", ("pc", identity.Pin));
        if (wanted.Length > 0 || _findAddress() is not { } address) return null;
        return new PhoneMessage("here", ("pc", identity.Pin), ("name", name ?? Environment.MachineName), ("mac", address.Mac));
    }

    /// <summary>Tells whether the signal is for the card that this computer is on the network with.</summary>
    private PhoneMessage Heard(string card) => new(
        "heard", ("pc", identity.Pin),
        ("card", _findAddress() is not { } address || address.Mac != card ? "other" : address.IsWired ? "cable" : "wifi"));

    private async Task KeepTryingAsync(string what, Func<Task> run, CancellationToken cancel)
    {
        while (!cancel.IsCancellationRequested)
        {
            try { await run(); }
            catch (OperationCanceledException) when (cancel.IsCancellationRequested) { return; }
            catch (SocketException e)
            {
                logger.LogWarning(e, "The {What} is not available. Trying again.", what);
                await Task.Delay(RetryDelay, cancel).ConfigureAwait(ConfigureAwaitOptions.SuppressThrowing);
            }
        }
    }
}
