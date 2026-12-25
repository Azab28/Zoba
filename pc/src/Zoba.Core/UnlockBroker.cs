using System.Buffers.Binary;
using System.Security.Cryptography;
using Microsoft.Extensions.Logging;

namespace Zoba.Core;

public enum UnlockOutcome
{
    Unlocked,
    /// <summary>No sign-in screen is showing, so there is nothing to unlock.</summary>
    NotLocked,
    NoCredential,
    /// <summary>Windows refused the stored password. Nothing is tried again until it is saved anew.</summary>
    WrongPassword,
    /// <summary>Windows refused for another reason, such as a disabled account.</summary>
    Refused,
    TimedOut,
}

/// <summary>
/// Hands the stored credential to the sign-in screen, once per request. The password leaves the
/// store only while a request is being served, and only towards a screen that is waiting for it.
/// </summary>
public sealed class UnlockBroker(ICredentialStore store, ILogger<UnlockBroker> logger, TimeSpan? timeout = null)
{
    private const int StatusWrongPassword = unchecked((int)0xC000006A);
    private const int StatusLogonFailure = unchecked((int)0xC000006D);

    private readonly TimeSpan _timeout = timeout ?? TimeSpan.FromSeconds(20);
    private readonly SemaphoreSlim _oneAtATime = new(1, 1);
    private readonly Lock _gate = new();
    private readonly List<Screen> _screens = [];
    private volatile bool _passwordRefused;

    public bool ScreenIsWaiting
    {
        get { lock (_gate) return _screens.Count > 0; }
    }

    public bool PasswordRefused => _passwordRefused;

    /// <returns>Whether a sign-in screen came up in time.</returns>
    public async Task<bool> WaitForScreenAsync(TimeSpan limit, CancellationToken cancel)
    {
        var deadline = DateTime.UtcNow + limit;
        while (!ScreenIsWaiting && DateTime.UtcNow < deadline) await Task.Delay(250, cancel);
        return ScreenIsWaiting;
    }

    /// <summary>Call after a new credential is saved: the old refusal no longer applies.</summary>
    public void CredentialChanged() => _passwordRefused = false;

    /// <summary>Serves one sign-in screen until it goes away.</summary>
    public async Task ServeScreenAsync(Stream stream, CancellationToken cancel)
    {
        var hello = await ProviderProtocol.ReadAsync(stream, cancel);
        if (hello is not { Type: ProviderMessage.Hello }) throw new InvalidDataException("Expected a hello.");

        var screen = new Screen(stream);
        lock (_gate) _screens.Add(screen);
        logger.LogInformation("A sign-in screen is waiting.");
        try
        {
            while (await ProviderProtocol.ReadAsync(stream, cancel) is var (type, payload))
            {
                if (type == ProviderMessage.Submitted) screen.Submitted = true;
                else if (type == ProviderMessage.Result && payload.Length >= 8)
                    screen.Finish(Interpret(
                        BinaryPrimitives.ReadInt32LittleEndian(payload),
                        BinaryPrimitives.ReadInt32LittleEndian(payload.AsSpan(4))));
                else throw new InvalidDataException($"Unexpected message {type}.");
            }
        }
        finally
        {
            lock (_gate) _screens.Remove(screen);
            // Windows may tear the screen down before it reports success. A refusal keeps it up,
            // so a screen that vanished after taking the credential did unlock.
            screen.Finish(screen.Submitted ? UnlockOutcome.Unlocked : UnlockOutcome.TimedOut);
            logger.LogInformation("The sign-in screen is gone.");
        }
    }

    public async Task<UnlockOutcome> UnlockAsync(string source, CancellationToken cancel)
    {
        await _oneAtATime.WaitAsync(cancel);
        try
        {
            var outcome = await TryUnlockAsync(cancel);
            if (outcome == UnlockOutcome.WrongPassword) _passwordRefused = true;
            logger.LogInformation("Unlock request from {Source}: {Outcome}.", source, outcome);
            return outcome;
        }
        finally
        {
            _oneAtATime.Release();
        }
    }

    private async Task<UnlockOutcome> TryUnlockAsync(CancellationToken cancel)
    {
        // Repeating a refused password could lock the account out.
        if (_passwordRefused) return UnlockOutcome.WrongPassword;

        Screen? screen;
        lock (_gate) screen = _screens.LastOrDefault();
        if (screen is null) return UnlockOutcome.NotLocked;

        using var credential = store.Load();
        if (credential is null) return UnlockOutcome.NoCredential;

        var answer = screen.Begin();
        var payload = credential.Encode();
        // On Windows the write itself waits until the screen reads it, so it needs the time limit too.
        using var writeLimit = CancellationTokenSource.CreateLinkedTokenSource(cancel);
        writeLimit.CancelAfter(_timeout);
        try
        {
            await ProviderProtocol.WriteAsync(screen.Stream, ProviderMessage.Unlock, payload, writeLimit.Token);
        }
        catch (IOException)
        {
            return UnlockOutcome.NotLocked;
        }
        catch (OperationCanceledException) when (!cancel.IsCancellationRequested)
        {
            return UnlockOutcome.TimedOut;
        }
        finally
        {
            CryptographicOperations.ZeroMemory(payload);
        }

        try
        {
            return await answer.WaitAsync(_timeout, cancel);
        }
        catch (TimeoutException)
        {
            return UnlockOutcome.TimedOut;
        }
    }

    private static UnlockOutcome Interpret(int status, int subStatus) => status switch
    {
        >= 0 => UnlockOutcome.Unlocked,
        StatusWrongPassword or StatusLogonFailure => UnlockOutcome.WrongPassword,
        _ => subStatus == StatusWrongPassword ? UnlockOutcome.WrongPassword : UnlockOutcome.Refused,
    };

    private sealed class Screen(Stream stream)
    {
        private TaskCompletionSource<UnlockOutcome>? _answer;

        public Stream Stream { get; } = stream;
        public volatile bool Submitted;

        public Task<UnlockOutcome> Begin()
        {
            Submitted = false;
            var answer = new TaskCompletionSource<UnlockOutcome>(TaskCreationOptions.RunContinuationsAsynchronously);
            Volatile.Write(ref _answer, answer);
            return answer.Task;
        }

        public void Finish(UnlockOutcome outcome) => Volatile.Read(ref _answer)?.TrySetResult(outcome);
    }
}
