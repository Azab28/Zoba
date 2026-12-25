# Zoba PC

Unlocks the Windows lock screen when a paired phone asks for it, and locks the computer, puts it to sleep or shuts it down. Requests
come from the local network only.

| Part | What it does |
|---|---|
| `src/Zoba.Settings` | The window, `ZobaSettings.exe`: saves the password, pairs and removes phones, helps with Wake-on-LAN, and shows the latest requests. With `--updates` it only looks for a new version, which Windows starts at every sign-in |
| `src/Zoba.Service` | The Windows service `ZobaPc`. It answers phones, keeps the password encrypted, and hands it over once for each request. It also has Windows lock, sleep and shut down, and says when the wake signal reaches the computer |
| `provider` | A DLL that the sign-in screen loads (a credential provider). It shows nothing until there is a request |
| `src/Zoba.Cli` | `zoba.exe` does the same as the window from a command line, as an administrator |
| `src/Zoba.Core` | The logic and the messages that the parts share |
| `installer` | The msi, and the exe around it |
| `provider/harness` | Plays the sign-in screen and the service, to test the DLL without installing it. The installers run it too, before the sign-in screen hears about Zoba |
| `tests/Zoba.DevServer` | The code that answers phones, with a pretend lock screen behind it, to try the phone app without installing anything |

## Build

```powershell
powershell -ExecutionPolicy Bypass -File scripts\build.ps1
```

It runs every test and leaves these in `out`:

- `ZobaPC-….msi` and `ZobaPC-Setup-….exe`.
- `ZobaPC`, a folder with the same files and `install.ps1` and `uninstall.ps1`, which do the same as the msi step by step.

It installs nothing and needs no administrator. When a step fails, the last good package stays as it was.

## Try the installers

`scripts\test-installers.ps1` installs Zoba with each of them, checks that it works, removes it, and checks that nothing is
left. Run it as an administrator on a computer that nobody needs, such as Windows Sandbox. GitHub does it after every push.

## Try it without installing

- The window with made-up data: `out\ZobaPC\app\ZobaSettings.exe --demo`
- The side that answers phones: `dotnet run --project tests\Zoba.DevServer -- <the computer's address on the network>`

## How the password is kept

- It is encrypted with the key of the SYSTEM account (DPAPI), under a registry key that only SYSTEM may open. An
  administrator can still get to it by acting as SYSTEM.
- It leaves the service only while the sign-in screen is up and there is a request, and it works once.
- When Windows refuses it, it is not tried again until somebody saves it again or the service restarts.
- The pipes between the parts refuse everybody who comes from the network, and the DLL listens only to a service that runs as
  SYSTEM.

## How requests are checked

- Everything is inside TLS. The phone knows the computer by the fingerprint of its key, which was in the pairing code.
- A phone has two keys in the Android Keystore. One works only after a fingerprint, the other after a tap. The computer has the
  public halves only.
- Every request is a signature over what it asks for and a new random number from the computer. It works once, and for nothing else.
- A request that came through Zoba Host is signed as one from outside. The computer accepts that only from the fingerprint key,
  except to lock.
- A pairing code works once and for 3 minutes, and stops after 5 wrong tries.
- A phone that is removed is out at once, even in the middle of a request.

## What to try by hand after a change to the sign-in part

On a virtual machine first. Turn off Hyper-V's enhanced session, because it has a sign-in screen of its own.

| # | Do this | This should happen |
|---|---|---|
| 1 | Install, and lock the screen | Password and PIN are there as before, and nothing else |
| 2 | Save a wrong password, then the right one | The wrong one is refused and not saved |
| 3 | Click "Try it" and lock the screen without touching anything | It unlocks by itself, even with the lock screen picture up |
| 4 | Restart, and unlock from the phone before anybody signs in | It signs in |
| 5 | Change the Windows password without telling Zoba | One attempt only. The new password works by hand |
| 6 | Stop the service and lock the screen | Signing in by hand works |
| 7 | Open anything as administrator | The question from Windows (UAC) looks as always |
| 8 | Start in Safe Mode | Signing in by hand works |
| 9 | Remove the phone, and unlock from it | It is refused |
| 10 | Lock from the phone, at the computer itself and over Remote Desktop | The screen locks in a few seconds |
| 11 | Put it to sleep and shut it down from the phone, and turn it on again | It does both, and answers the phone afterwards |
| 12 | Uninstall | No service, files, registry keys, firewall rules or shortcut are left |
