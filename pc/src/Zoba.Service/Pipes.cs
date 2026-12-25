using System.IO.Pipes;
using System.Security.AccessControl;
using System.Security.Principal;
using Microsoft.Extensions.Hosting;
using Microsoft.Extensions.Logging;
using Zoba.Core;

namespace Zoba.Service;

/// <summary>Keeps one instance of a named pipe waiting, and serves each client on its own task.</summary>
internal abstract class PipeWorker(string name, ILogger logger, params WellKnownSidType[] allowed) : BackgroundService
{
    private const int MaxClients = 8;

    protected abstract Task ServeAsync(Stream client, CancellationToken cancel);

    protected override async Task ExecuteAsync(CancellationToken stoppingToken)
    {
        var first = true;
        while (!stoppingToken.IsCancellationRequested)
        {
            NamedPipeServerStream? server = null;
            try
            {
                server = Create(first);
                first = false;
                await server.WaitForConnectionAsync(stoppingToken);
                _ = ServeAndCloseAsync(server, stoppingToken);
            }
            catch (OperationCanceledException)
            {
                server?.Dispose();
                return;
            }
            catch (Exception e) when (e is IOException or UnauthorizedAccessException)
            {
                server?.Dispose();
                logger.LogWarning(e, "The pipe {Name} is not available. Trying again.", name);
                await Task.Delay(TimeSpan.FromSeconds(1), stoppingToken).ConfigureAwait(ConfigureAwaitOptions.SuppressThrowing);
            }
        }
    }

    private async Task ServeAndCloseAsync(NamedPipeServerStream server, CancellationToken cancel)
    {
        await using (server)
        {
            try
            {
                await ServeAsync(server, cancel);
            }
            catch (OperationCanceledException) { }
            catch (Exception e)
            {
                logger.LogWarning(e, "A client of the pipe {Name} failed.", name);
            }
        }
    }

    private NamedPipeServerStream Create(bool first)
    {
        var security = new PipeSecurity();
        security.SetAccessRuleProtection(isProtected: true, preserveInheritance: false);
        // Named pipes are reachable over the network unless the network is turned away.
        security.AddAccessRule(new PipeAccessRule(Sid(WellKnownSidType.NetworkSid), PipeAccessRights.FullControl, AccessControlType.Deny));
        security.AddAccessRule(new PipeAccessRule(Sid(WellKnownSidType.LocalSystemSid), PipeAccessRights.FullControl, AccessControlType.Allow));
        foreach (var type in allowed)
            security.AddAccessRule(new PipeAccessRule(Sid(type), PipeAccessRights.ReadWrite, AccessControlType.Allow));

        // FirstPipeInstance refuses to share the name with a pipe some other program made before us.
        var options = PipeOptions.Asynchronous | (first ? PipeOptions.FirstPipeInstance : PipeOptions.None);
        return NamedPipeServerStreamAcl.Create(
            name, PipeDirection.InOut, MaxClients, PipeTransmissionMode.Byte, options, 0, 0, security);
    }

    private static SecurityIdentifier Sid(WellKnownSidType type) => new(type, null);
}

/// <summary>For the lock screen. It runs as SYSTEM, and nobody else may connect.</summary>
internal sealed class ProviderPipe(UnlockBroker broker, ILogger<ProviderPipe> logger)
    : PipeWorker(ProviderProtocol.PipeName, logger)
{
    protected override Task ServeAsync(Stream client, CancellationToken cancel) => broker.ServeScreenAsync(client, cancel);
}

/// <summary>For the settings programs. Only one running as administrator may connect.</summary>
internal sealed class ControlPipe(ControlHandler handler, ILogger<ControlPipe> logger)
    : PipeWorker(ControlProtocol.PipeName, logger, WellKnownSidType.BuiltinAdministratorsSid)
{
    protected override Task ServeAsync(Stream client, CancellationToken cancel) => handler.HandleAsync(client, cancel);
}
