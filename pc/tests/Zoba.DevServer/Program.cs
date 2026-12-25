// The real phone side of the service with a pretend lock screen behind it, to test the phone app
// against without installing anything. Everything is made up and gone when it stops.
//
//   dotnet run --project tests/Zoba.DevServer -- [address the phone uses] [port]
//
// It prints a pairing code, and a new one each time a phone has paired. The pretend screen locks
// itself again a few seconds after each unlock. Two of them on different ports are two computers.
using System.IO.Pipes;
using System.Net;
using Microsoft.Extensions.Logging;
using Zoba.Core;

var address = args.Length > 0 ? IPAddress.Parse(args[0]) : IPAddress.Loopback;
var port = args.Length > 1 ? int.Parse(args[1]) : PhoneServer.DefaultPort;
// An emulator reaches this computer's loopback as 10.0.2.2. Listening only there keeps the Windows
// firewall from asking about it; a real phone needs the network, and the question.
var listenOn = IPAddress.IsLoopback(address) || address.Equals(IPAddress.Parse("10.0.2.2")) ? IPAddress.Loopback : IPAddress.Any;
var lockAgainAfter = TimeSpan.FromSeconds(5);

using var stop = new CancellationTokenSource();
Console.CancelKeyPress += (_, e) =>
{
    e.Cancel = true;
    stop.Cancel();
};
using var logging = LoggerFactory.Create(builder => builder.AddSimpleConsole(options => options.SingleLine = true).SetMinimumLevel(LogLevel.Debug));

var secrets = new MemorySecrets();
var credentials = new CredentialStore(secrets);
using (var madeUp = new Credential("S-1-5-21-1-2-3-1001", "DEV-PC", "nobody", "not a real password")) credentials.Save(madeUp);
var identity = PcIdentity.LoadOrCreate(secrets);
var phones = new PhoneBook(secrets);
var desk = new PairingDesk(TimeSpan.FromHours(1));
var broker = new UnlockBroker(credentials, logging.CreateLogger<UnlockBroker>());
var session = new PhoneSession(identity, phones, desk, broker, credentials, new RequestLog(secrets), logging.CreateLogger<PhoneSession>());
var here = new HomeAddress(address, $"02000000{port:X4}");
var server = new PhoneServer(identity, session, logging.CreateLogger<PhoneServer>(), () => here, $"DEV-PC-{port}");

await Task.WhenAll(server.RunAsync(listenOn, port, stop.Token), OfferCodesAsync(), PretendScreenAsync());

async Task OfferCodesAsync()
{
    while (!stop.IsCancellationRequested)
    {
        if (desk.Expires is null)
            Console.WriteLine("CODE " + PairingCode.Build($"DEV-PC-{port}", here, port, identity.Pin, desk.Open()));
        await Task.Delay(200, stop.Token).ConfigureAwait(ConfigureAwaitOptions.SuppressThrowing);
    }
}

async Task PretendScreenAsync()
{
    while (!stop.IsCancellationRequested)
    {
        try
        {
            var name = "zoba-dev-" + Guid.NewGuid().ToString("N");
            await using var service = new NamedPipeServerStream(name, PipeDirection.InOut, 1, PipeTransmissionMode.Byte, PipeOptions.Asynchronous);
            await using var screen = new NamedPipeClientStream(".", name, PipeDirection.InOut, PipeOptions.Asynchronous);
            await Task.WhenAll(service.WaitForConnectionAsync(stop.Token), screen.ConnectAsync(stop.Token));
            var serving = broker.ServeScreenAsync(service, stop.Token);
            await ProviderProtocol.WriteAsync(screen, ProviderMessage.Hello, new byte[4], stop.Token);
            Console.WriteLine("SCREEN locked");
            if (await ProviderProtocol.ReadAsync(screen, stop.Token) is { Type: ProviderMessage.Unlock })
            {
                await ProviderProtocol.WriteAsync(screen, ProviderMessage.Submitted, default, stop.Token);
                await ProviderProtocol.WriteAsync(screen, ProviderMessage.Result, new byte[8], stop.Token);
                Console.WriteLine("SCREEN unlocked");
            }
            screen.Dispose();
            await serving;
            await Task.Delay(lockAgainAfter, stop.Token);
        }
        catch (OperationCanceledException) { }
    }
}

internal sealed class MemorySecrets : ISecretStore
{
    private readonly Dictionary<string, byte[]> _saved = [];
    public byte[]? Load(string name) => _saved.GetValueOrDefault(name)?.ToArray();
    public void Save(string name, ReadOnlySpan<byte> secret) => _saved[name] = secret.ToArray();
    public void Delete(string name) => _saved.Remove(name);
    public void DeleteAll() => _saved.Clear();
}
