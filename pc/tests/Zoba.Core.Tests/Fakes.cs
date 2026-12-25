using System.Buffers.Binary;
using System.ComponentModel;
using System.IO.Pipes;
using Zoba.Core;

namespace Zoba.Core.Tests;

internal sealed class MemorySecrets : ISecretStore
{
    private readonly Dictionary<string, byte[]> _saved = [];
    public byte[]? Load(string name) => _saved.GetValueOrDefault(name)?.ToArray();
    public void Save(string name, ReadOnlySpan<byte> secret) => _saved[name] = secret.ToArray();
    public void Delete(string name) => _saved.Remove(name);
    public void DeleteAll() => _saved.Clear();
}

internal sealed class MemoryStore : ICredentialStore
{
    private readonly CredentialStore _inner = new(new MemorySecrets());
    public int Loads { get; private set; }
    public void Save(Credential credential) => _inner.Save(credential);
    public void Delete() => _inner.Delete();
    public Credential? Load()
    {
        Loads++;
        return _inner.Load();
    }
}

internal sealed class FakeValidator(string goodPassword) : ICredentialValidator
{
    public string? FindSid(string domain, string user, ReadOnlySpan<char> password) =>
        password.SequenceEqual(goodPassword) ? "S-1-5-21-1-2-3-1001" : null;
}

/// <summary>Writes down what it was told to do.</summary>
internal sealed class FakePower : IPower
{
    public List<string> Done { get; } = [];
    public bool CanSleep { get; set; } = true;
    public bool Refuses { get; set; }
    /// <summary>What makes the sign-in screen come up.</summary>
    public Action OnLock { get; set; } = () => { };

    public void Lock()
    {
        Do("lock");
        OnLock();
    }
    public void Sleep() => Do("sleep");
    public void ShutDown() => Do("off");

    private void Do(string what)
    {
        if (Refuses) throw new Win32Exception(5);
        Done.Add(what);
    }
}

/// <summary>Two connected streams, standing in for the Windows named pipe.</summary>
internal static class Duplex
{
    public static async Task<(Stream Server, Stream Client)> CreateAsync()
    {
        var name = "zoba-test-" + Guid.NewGuid().ToString("N");
        var server = new NamedPipeServerStream(name, PipeDirection.InOut, 1, PipeTransmissionMode.Byte, PipeOptions.Asynchronous);
        var client = new NamedPipeClientStream(".", name, PipeDirection.InOut, PipeOptions.Asynchronous);
        await Task.WhenAll(server.WaitForConnectionAsync(), client.ConnectAsync(5000));
        return (server, client);
    }
}

/// <summary>Plays the lock-screen part.</summary>
internal sealed class FakeScreen(Stream stream) : IDisposable
{
    public static async Task<FakeScreen> ConnectAsync(UnlockBroker broker, CancellationToken cancel = default)
    {
        var (server, client) = await Duplex.CreateAsync();
        var screen = new FakeScreen(client);
        screen.Served = Serve(broker, server, cancel);
        await ProviderProtocol.WriteAsync(client, ProviderMessage.Hello, new byte[4], default);
        while (!broker.ScreenIsWaiting) await Task.Delay(5, cancel);
        return screen;
    }

    private static async Task Serve(UnlockBroker broker, Stream server, CancellationToken cancel)
    {
        await using (server) await broker.ServeScreenAsync(server, cancel);
    }

    public Task Served { get; private set; } = Task.CompletedTask;

    public async Task<Credential> ReceiveAsync()
    {
        var message = await ProviderProtocol.ReadAsync(stream, default);
        Assert.Equal(ProviderMessage.Unlock, message!.Value.Type);
        return Credential.Decode(message.Value.Payload);
    }

    public Task SubmittedAsync() => ProviderProtocol.WriteAsync(stream, ProviderMessage.Submitted, default, default);

    public Task ResultAsync(uint status, uint subStatus = 0)
    {
        var payload = new byte[8];
        BinaryPrimitives.WriteUInt32LittleEndian(payload, status);
        BinaryPrimitives.WriteUInt32LittleEndian(payload.AsSpan(4), subStatus);
        return ProviderProtocol.WriteAsync(stream, ProviderMessage.Result, payload, default);
    }

    public void Dispose() => stream.Dispose();
}
