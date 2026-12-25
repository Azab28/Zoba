using System.Net;
using Microsoft.Extensions.Hosting;
using Zoba.Core;

namespace Zoba.Service;

internal sealed class PhoneWorker(PhoneServer server) : BackgroundService
{
    protected override Task ExecuteAsync(CancellationToken stoppingToken) =>
        server.RunAsync(IPAddress.Any, PhoneServer.DefaultPort, stoppingToken);
}
