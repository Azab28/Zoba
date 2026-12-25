using System.Runtime.InteropServices;
using System.Security.Cryptography;
using Zoba.Core;

const string Usage = """
    zoba status             What the service knows and how the last test went
    zoba set-password       Save the Windows password that unlocks this computer
    zoba forget-password    Delete the saved password
    zoba test-unlock [sec]  Unlock after a delay (default 15). Press Win+L right after running it
    zoba erase              Delete the password, the paired phones and this computer's key
    """;

try
{
    switch (args)
    {
        case ["status"]:
            var overview = (await ControlClient.AskAsync(new(ControlCommand.Overview))).Overview!;
            var test = overview.Log.FirstOrDefault(entry => entry.Action == LogAction.UnlockTest);
            Console.WriteLine($"Saved account:       {overview.Account ?? "none"}");
            Console.WriteLine($"Paired phones:       {(overview.Phones.Count == 0 ? "none" : string.Join(", ", overview.Phones.Select(phone => phone.Name)))}");
            Console.WriteLine($"Sign-in screen up:   {(overview.ScreenIsWaiting ? "yes" : "no")}");
            Console.WriteLine($"Last test:           {(overview.TestIsRunning ? "running" : test?.Outcome?.ToString() ?? "not run")}");
            if (overview.PasswordRefused)
                Console.WriteLine("Windows refused the saved password. Run: zoba set-password");
            return 0;

        case ["set-password"]:
            return await SetPasswordAsync();

        case ["forget-password"]:
            return Report(await ControlClient.AskAsync(new(ControlCommand.ForgetCredential)), "The saved password is gone.");

        case ["erase"]:
            return Report(await ControlClient.AskAsync(new(ControlCommand.Erase)), "Everything Zoba saved is gone. Restart the service before using it again.");

        case ["test-unlock", .. var rest] when rest.Length <= 1:
            var delay = 15;
            if (rest is [var text] && !int.TryParse(text, out delay)) goto default;
            return Report(
                await ControlClient.AskAsync(new(ControlCommand.TestUnlock, delay)),
                $"Press Win+L now. The computer unlocks by itself in {delay} seconds. Then run: zoba status");

        default:
            Console.WriteLine(Usage);
            return 2;
    }
}
catch (TimeoutException)
{
    Console.Error.WriteLine("The Zoba service is not running.");
    return 1;
}
catch (UnauthorizedAccessException)
{
    Console.Error.WriteLine("Run this as administrator.");
    return 1;
}

static async Task<int> SetPasswordAsync()
{
    var (domain, user) = ControlClient.CurrentAccount();
    Console.WriteLine($@"Account: {domain}\{user}");
    Console.Write("Windows password (not the PIN): ");
    var password = ReadPassword();
    try { return Report(await ControlClient.SavePasswordAsync(password), "Saved."); }
    finally { CryptographicOperations.ZeroMemory(MemoryMarshal.AsBytes(password.AsSpan())); }
}

static int Report(ControlResponse response, string success)
{
    if (response.Ok) Console.WriteLine(success);
    else
    {
        Console.Error.WriteLine(response.Error switch
        {
            ControlError.WrongPassword => "Windows did not accept that password.",
            ControlError.NoPassword => "No password is saved yet.",
            ControlError.BadDelay => $"The delay must be 0 to {ControlHandler.MaxDelaySeconds} seconds.",
            _ => "The service could not do that. See the Windows event log.",
        });
    }
    return response.Ok ? 0 : 1;
}

static char[] ReadPassword()
{
    var typed = new char[256];
    var length = 0;
    while (true)
    {
        var key = Console.ReadKey(intercept: true);
        if (key.Key == ConsoleKey.Enter) break;
        if (key.Key == ConsoleKey.Backspace)
        {
            if (length > 0) typed[--length] = '\0';
        }
        else if (!char.IsControl(key.KeyChar) && length < typed.Length) typed[length++] = key.KeyChar;
    }
    Console.WriteLine();
    var password = typed.AsSpan(0, length).ToArray();
    CryptographicOperations.ZeroMemory(MemoryMarshal.AsBytes(typed.AsSpan()));
    return password;
}
