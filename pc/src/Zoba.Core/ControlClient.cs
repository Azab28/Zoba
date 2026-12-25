using System.IO.Pipes;
using System.Runtime.Versioning;
using System.Security.Cryptography;
using System.Security.Principal;

namespace Zoba.Core;

/// <summary>Asks the service from another program on this computer, which has to run as administrator.</summary>
[SupportedOSPlatform("windows")]
public static class ControlClient
{
    private static readonly TimeSpan Limit = TimeSpan.FromSeconds(30);

    /// <exception cref="TimeoutException">The service is not running.</exception>
    /// <exception cref="UnauthorizedAccessException">This program is not elevated, or something else holds the pipe.</exception>
    public static async Task<ControlResponse> AskAsync(ControlRequest request, ReadOnlyMemory<byte> secret = default)
    {
        using var cancel = new CancellationTokenSource(Limit);
        await using var pipe = new NamedPipeClientStream(
            ".", ControlProtocol.PipeName, PipeDirection.InOut, PipeOptions.Asynchronous, TokenImpersonationLevel.Identification);
        await pipe.ConnectAsync(3000, cancel.Token);
        ThrowUnlessTrusted(pipe);
        await ControlProtocol.WriteAsync(pipe, request, cancel.Token);
        if (!secret.IsEmpty) await Frames.WriteAsync(pipe, secret, cancel.Token);
        return await ControlProtocol.ReadAsync<ControlResponse>(pipe, cancel.Token);
    }

    /// <summary>Saves the password of the account this program runs as. The caller wipes <paramref name="password"/>.</summary>
    public static async Task<ControlResponse> SavePasswordAsync(ReadOnlyMemory<char> password)
    {
        var (domain, user) = CurrentAccount();
        using var typed = new Credential("-", domain, user, password.Span);
        var secret = typed.Encode();
        try { return await AskAsync(new(ControlCommand.SaveCredential), secret); }
        finally { CryptographicOperations.ZeroMemory(secret); }
    }

    /// <summary>The elevated account. It is the person's own unless another administrator signed in to the UAC prompt.</summary>
    public static (string Domain, string User) CurrentAccount()
    {
        var parts = WindowsIdentity.GetCurrent().Name.Split('\\', 2);
        return (parts[0], parts[1]);
    }

    /// <summary>
    /// Another program could create the pipe name while the service is down and wait for a password.
    /// An ordinary program cannot make SYSTEM or the administrators the owner of its pipe, so the
    /// owner shows whether the listener can be trusted.
    /// </summary>
    public static void ThrowUnlessTrusted(NamedPipeClientStream pipe)
    {
        var owner = pipe.GetAccessControl().GetOwner(typeof(SecurityIdentifier)) as SecurityIdentifier;
        if (owner is null ||
            !(owner.IsWellKnown(WellKnownSidType.LocalSystemSid) || owner.IsWellKnown(WellKnownSidType.BuiltinAdministratorsSid)))
            throw new UnauthorizedAccessException("The pipe does not belong to the Zoba service.");
    }
}
