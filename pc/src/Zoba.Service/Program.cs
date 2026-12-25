using Microsoft.Extensions.DependencyInjection;
using Microsoft.Extensions.Hosting;
using Microsoft.Extensions.Logging;
using Microsoft.Extensions.Logging.EventLog;
using Zoba.Core;
using Zoba.Service;

var builder = Host.CreateApplicationBuilder(args);
builder.Services.AddWindowsService(options => options.ServiceName = "ZobaPc");
builder.Services.Configure<EventLogSettings>(settings => settings.SourceName = "ZobaPc");
// The event log is the record of who asked to unlock, so it keeps more than warnings.
builder.Logging.AddFilter<EventLogLoggerProvider>("Zoba", LogLevel.Information);

builder.Services.AddSingleton<ISecretStore, RegistrySecretStore>();
builder.Services.AddSingleton<ICredentialStore, CredentialStore>();
builder.Services.AddSingleton<ICredentialValidator, WindowsCredentialValidator>();
builder.Services.AddSingleton<IPower, WindowsPower>();
builder.Services.AddSingleton(services => new UnlockBroker(
    services.GetRequiredService<ICredentialStore>(), services.GetRequiredService<ILogger<UnlockBroker>>()));
builder.Services.AddSingleton(services => PcIdentity.LoadOrCreate(services.GetRequiredService<ISecretStore>()));
builder.Services.AddSingleton<PhoneBook>();
builder.Services.AddSingleton(new PairingDesk());
builder.Services.AddSingleton<RequestLog>();
builder.Services.AddSingleton<PhoneSession>();
builder.Services.AddSingleton<PhoneServer>();
builder.Services.AddSingleton<ControlHandler>();
builder.Services.AddHostedService<ProviderPipe>();
builder.Services.AddHostedService<ControlPipe>();
builder.Services.AddHostedService<PhoneWorker>();

builder.Build().Run();
