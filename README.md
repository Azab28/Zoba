# Zoba

[![Build test](https://github.com/Azab28/Zoba/actions/workflows/build-test.yml/badge.svg)](https://github.com/Azab28/Zoba/actions/workflows/build-test.yml)

**English** · [العربية](docs/README.ar.md) · [Deutsch](docs/README.de.md) · [Español](docs/README.es.md) · [Français](docs/README.fr.md) · [हिन्दी](docs/README.hi.md) · [Italiano](docs/README.it.md) · [日本語](docs/README.ja.md) · [Português (BR)](docs/README.pt-BR.md) · [Русский](docs/README.ru.md) · [Türkçe](docs/README.tr.md) · [简体中文](docs/README.zh-CN.md)

Turn on and unlock your Windows PC from your Android phone, with your fingerprint.

<p>
  <img src="docs/images/en/home.webp" width="200" alt="Zoba Remote: one big button that turns the computer on and unlocks it">
  <img src="docs/images/en/widgets.webp" width="200" alt="Zoba widgets in different sizes, shapes and colors on the home screen">
  <img src="docs/images/en/widget-page.webp" width="200" alt="Choosing the size, shape, color and style of a widget">
  <img src="docs/images/en/looks.webp" width="200" alt="The same page in blue, violet, orange and rose, light, dark and black">
</p>

- **One tap.** The phone turns the computer on, waits for the lock screen, asks for your fingerprint, and Windows signs in.
- **Lock, sleep and shut down.** The same phone does that too, at home or from anywhere.
- **Widgets.** Each computer has its own: turn on and unlock, only turn on, or only unlock. As small as an app icon or larger,
  in the shape, color and style you like.
- **Next to the Wi-Fi button.** A button in the phone's quick settings turns a computer on and unlocks it, even from the lock
  screen.
- **Several computers.** Pair one by scanning a code, or search the network to add one that the phone should only turn on.
- **From anywhere.** An old phone that stays at home passes your requests on: directly through your router, or over your own
  free Cloudflare relay, Tailscale or another VPN. The app you control the computer with can then open by itself.
- **Help with Wake-on-LAN.** Zoba tests whether the signal reaches the computer, names your motherboard, shows its BIOS
  settings, and says when Fast Startup is in the way.
- **Your look.** Light, dark or black, in the color you choose or the colors of your wallpaper.
- **12 languages.** Arabic, Chinese, English, French, German, Hindi, Italian, Japanese, Portuguese, Russian, Spanish and
  Turkish.
- **No account and no cloud.** At home, your phone talks to your own devices only. The only thing that asks the internet is
  the check for updates, and you can turn it off. From outside, your requests go the way you choose, and nobody on it can read
  them.

<img src="docs/images/en/pc.webp" width="830" alt="Zoba PC on the computer, light and dark: password, phones, Wake-on-LAN, recent requests, colors and updates">

## What you need

| | |
|---|---|
| **The computer** | Windows 10 or 11 on an Intel or AMD processor, and a Windows account with a password. A PIN alone is not enough. To turn it on from the phone, also a network cable and a motherboard with Wake-on-LAN |
| **Your phone** | Android 11 or newer, with a fingerprint if you want one asked for |
| **A second phone** | Only for use outside your home. Android 11 or newer |

## Install

Get the files from [Releases](https://github.com/Azab28/Zoba/releases):

| File | Where it goes |
|---|---|
| `ZobaPC-Setup-….exe` | The computer |
| `ZobaPC-….msi` | The same as a Windows Installer package, for example for `msiexec /qn` |
| `ZobaRemote-….apk` | Your phone |
| `ZobaHost-….apk` | The second phone |

The files are not signed with a paid certificate. Windows says "Windows protected your PC": click **More info**, then **Run
anyway**. A computer with Smart App Control turned on does not run such programs at all. Android asks you to allow apps from
the browser or file manager that you open the APK with.

### Pair and unlock

<img src="docs/images/en/pc-pairing.webp" width="260" align="right" alt="Zoba PC showing a pairing code">

1. On the computer, open **Zoba PC** from the Start menu, and save your Windows password.
2. Click **Pair a phone**. On the phone, open Zoba Remote, tap **Pair with the computer**, and scan the code.
3. Lock the computer, and tap **Unlock**.

The password and PIN sign-in of Windows stay where they are. Zoba is one more way in, and does not replace them.

<br clear="right">

### Turn it on from the phone

Wake-on-LAN needs Windows and the BIOS to agree. Zoba Remote explains it under **Settings > Help with turning on**, and Zoba
PC shows it for your own motherboard, with a button that turns Fast Startup off.

To see whether the computer is listening, shut it down and wait half a minute. A light at its network port is a good sign.

Does it not start? Turn the computer on by hand, and tap **Test the signal** on the same page of Zoba Remote. It tells you
whether the signal gets through. **From sleep** and **From off** then try the whole way by themselves.

### Use it from outside your home

<img src="docs/images/en/host.webp" width="200" align="right" alt="Zoba Host on a second phone, with a pairing code">

1. On the second phone, open **Zoba Host** and turn it on. Leave it at home, on its charger and on the home Wi-Fi.
2. Tap **Pair a phone** there. On your own phone, go to **Settings > Host phone** and scan the code.
3. In Zoba Host, set up how your phone finds it from outside. One of these four ways is enough:
   - **Direct, through the router:** nobody in between. The router needs a public address of its own and forwards TCP port 47830 to the second phone. [DuckDNS](https://www.duckdns.org) gives your home a free name, and Zoba Host keeps it up to date.
   - **Cloudflare relay:** a small program on your own free Cloudflare account. The router stays as it is. [relay/README.md](relay/README.md) has the button that makes it.
   - **Tailscale:** install [Tailscale](https://tailscale.com/download) on both phones and sign in to the same account.
   - **Another VPN:** any that leads to your home network.
4. At home, open **Settings > Host phone** in Zoba Remote once more. That is how your phone learns the new way.

At home nothing changes. Outside, Zoba Remote goes through the host by itself. Unlocking, sleep and shutting down then always
ask for your fingerprint.

To use the computer from outside as well, choose an app such as AnyDesk under **Settings > Host phone**. It opens by itself
after the unlock.

Two tips for the second phone: without a screen lock it comes back by itself after a restart, and some makers stop apps in the
background, which [dontkillmyapp.com](https://dontkillmyapp.com) helps with.

<br clear="right">

### Updates

Zoba looks for a new version once a day and shows a notification with the download. It installs nothing by itself. Install the
new files over the old ones: your password, paired phones and widgets stay.

To turn this off, open **Settings > About and updates** in Zoba Remote, **About and updates** in Zoba Host, or **Zoba PC**.

## Is it safe?

- **Your password** never leaves the computer. It is encrypted with a key of the Windows service, in a place that only the
  SYSTEM account opens. Someone who is an administrator on the computer can get to it.
- **Every request is signed** by a key that cannot leave the phone. The fingerprint key signs only after your fingerprint, and
  a recorded request is worth nothing later.
- **Phone and computer know each other** by the keys they swapped through the pairing code. Everything between them is
  encrypted.
- **Zoba PC listens on the local network only**, on port 47820.
- **Neither Zoba Host nor a relay can unlock anything.** They pass on what they cannot read. [docs/host.md](docs/host.md) has
  the design.
- **Lost your phone?** Remove it in Zoba PC. That works at once.
- **Nothing happens in secret.** Zoba PC shows the latest requests, and the Event Viewer keeps them under `ZobaPc`.
- **The check for updates** opens the page of the latest release on GitHub, like a browser would. Nothing about you or your
  computers goes with it.

At home, locking, sleep and shutting down take one tap, without a fingerprint. You can turn the fingerprint for unlocking off
there too. Then anyone who holds your unlocked phone can unlock the computer.

## If something goes wrong

- **The phone says the computer is off, but it is on:** both have to be on the same network, and not on a guest network.
- **You changed your Windows password:** save the new one in Zoba PC. Zoba tries a wrong password only once.
- **You want it gone:** uninstall Zoba PC under **Settings > Apps**. It takes the password and the paired phones with it.
- **The sign-in screen itself misbehaves:** start Windows in Safe Mode, sign in with your password, and delete this registry
  key. It is the only link between Zoba and the sign-in screen. To get to Safe Mode, hold Shift while you click Restart on the
  sign-in screen, then choose **Troubleshoot > Advanced options > Startup Settings**.

  ```text
  HKEY_LOCAL_MACHINE\SOFTWARE\Microsoft\Windows\CurrentVersion\Authentication\Credential Providers\{FDBBD106-9417-481A-BB45-92E84580FD81}
  ```

- **Anything else:** tap **Report a bug** in either app or in Zoba PC. It opens a form here with your version filled in.

## How far it is

Zoba is young. Unlocking with a fingerprint works on a real phone and Windows 11 with a local account. Not confirmed on real
devices yet: turning the computer on, putting it to sleep, Zoba Host from outside your home, Windows 10, and Microsoft
accounts. If you try one of them, an issue about how it went is welcome.

Zoba was written in English and Arabic. No native speaker has checked the other ten languages yet, neither in the apps nor
here, so corrections are welcome too.

## Build it

**The computer's side** needs the .NET 10 SDK and Visual Studio Build Tools 2022 or newer with C++. This runs every test and
leaves the installers in `pc\out`. It installs nothing.

```powershell
powershell -ExecutionPolicy Bypass -File pc\scripts\build.ps1
```

**The phone's side** needs JDK 17 and the Android SDK 37:

```powershell
cd android
.\gradlew :core:test :remote:assembleRelease :host:assembleRelease
```

The APKs are signed with your own debug key, so Android does not install them over the ones from Releases.

GitHub does all of this after every push, then installs Zoba PC, tries it and removes it again, and starts both apps on an
Android emulator. [build-test.yml](.github/workflows/build-test.yml) says how.

| Folder | What is in it |
|---|---|
| `pc` | The Windows service, the window, the part on the sign-in screen, and the installers. More in [pc/README.md](pc/README.md) |
| `android/core` | The protocol and Wake-on-LAN, without any Android code |
| `android/home` | What both apps do on the home network |
| `android/remote` | Zoba Remote |
| `android/host` | Zoba Host |
| `relay` | Cloudflare relay |
| `shared/wake-on-lan.txt` | The BIOS settings of each motherboard maker. Both sides read this file. Corrections are welcome |

### Add a language

- **Both apps:** translate `src/main/res/values/strings.xml` of `android/home`, `android/remote` and `android/host` into
  `values-xx/strings.xml`, where `xx` is the code of the language. It then appears in the phone's settings by itself.
- **Zoba PC:** translate `pc/src/Zoba.Settings/Languages/en.xaml` into `xx.xaml` next to it, and add a line for it at the top
  of `Texts.cs`.
- **This page:** translate `README.md` into `docs/README.xx.md`, and add it to the list of languages at the top of each one.

`.\gradlew lint` and the tests of Zoba PC say when a sentence is missing.

## Made with

[.NET](https://github.com/dotnet/runtime) and [QRCoder](https://github.com/Shane32/QRCoder) (MIT),
[Kotlin](https://kotlinlang.org), [Jetpack Compose](https://developer.android.com/compose) and
[ZXing](https://github.com/zxing/zxing) (Apache 2.0), Google's code scanner, and the [WiX Toolset](https://wixtoolset.org)
(MS-RL).

Designed by [Azab](https://github.com/Azab28).

## License

[MIT](LICENSE). Use Zoba, change it and pass it on, as long as its license stays with it.
