# Zoba

[![Build test](https://github.com/Azab28/Zoba/actions/workflows/build-test.yml/badge.svg)](https://github.com/Azab28/Zoba/actions/workflows/build-test.yml)

[English](../README.md) · [العربية](README.ar.md) · **Deutsch** · [Español](README.es.md) · [Français](README.fr.md) · [हिन्दी](README.hi.md) · [Italiano](README.it.md) · [日本語](README.ja.md) · [Português (BR)](README.pt-BR.md) · [Русский](README.ru.md) · [Türkçe](README.tr.md) · [简体中文](README.zh-CN.md)

Schalte deinen Windows-PC vom Android-Handy aus ein und entsperre ihn mit deinem Fingerabdruck.

<p>
  <img src="images/de/home.webp" width="200" alt="Zoba Remote: ein großer Knopf, der den Computer einschaltet und entsperrt">
  <img src="images/de/widgets.webp" width="200" alt="Zoba-Widgets in verschiedenen Größen, Formen und Farben auf dem Startbildschirm">
  <img src="images/de/widget-page.webp" width="200" alt="Größe, Form, Farbe und Stil eines Widgets auswählen">
  <img src="images/de/looks.webp" width="200" alt="Dieselbe Seite in Blau, Violett, Orange und Rosa, hell, dunkel und schwarz">
</p>

- **Einmal tippen.** Das Handy schaltet den Computer ein, wartet auf den Sperrbildschirm, fragt nach deinem Fingerabdruck, und Windows meldet dich an.
- **Sperren, Energie sparen, Herunterfahren.** Auch das macht das Handy, zu Hause oder von überall.
- **Widgets.** Jeder Computer hat seine eigenen: einschalten und entsperren, nur einschalten oder nur entsperren. So klein wie ein App-Symbol oder größer, in der Form, der Farbe und dem Stil, die dir gefallen.
- **Neben der WLAN-Taste.** Eine Taste in den Schnelleinstellungen des Handys schaltet einen Computer ein und entsperrt ihn, sogar vom Sperrbildschirm aus.
- **Mehrere Computer.** Kopple einen, indem du einen Code scannst, oder durchsuche das Netzwerk und füge einen hinzu, den das Handy nur einschalten soll.
- **Von überall.** Ein altes Handy, das zu Hause bleibt, gibt deine Anfragen weiter: direkt über deinen Router oder über dein eigenes kostenloses Cloudflare-Relay, Tailscale oder ein anderes VPN. Die App, mit der du den Computer steuerst, kann sich danach von selbst öffnen.
- **Hilfe bei Wake-on-LAN.** Zoba testet, ob das Signal beim Computer ankommt, nennt dein Mainboard, zeigt seine BIOS-Einstellungen und sagt dir, wenn der Schnellstart im Weg ist.
- **Dein Aussehen.** Hell, dunkel oder schwarz, in der Farbe deiner Wahl oder in den Farben deines Hintergrundbilds.
- **12 Sprachen.** Arabisch, Chinesisch, Deutsch, Englisch, Französisch, Hindi, Italienisch, Japanisch, Portugiesisch, Russisch, Spanisch und Türkisch.
- **Kein Konto und keine Cloud.** Zu Hause spricht dein Handy nur mit deinen eigenen Geräten. Allein die Suche nach Updates fragt im Internet nach, und die kannst du abschalten. Von unterwegs nehmen deine Anfragen den Weg, den du wählst, und niemand darauf kann sie lesen.

<img src="images/de/pc.webp" width="830" alt="Zoba PC auf dem Computer, hell und dunkel: Kennwort, Handys, Wake-on-LAN, letzte Anfragen, Farben und Updates">

## Was du brauchst

| | |
|---|---|
| **Der Computer** | Windows 10 oder 11 auf einem Prozessor von Intel oder AMD und ein Windows-Konto mit Kennwort. Eine PIN allein reicht nicht. Zum Einschalten vom Handy aus außerdem ein Netzwerkkabel und ein Mainboard mit Wake-on-LAN |
| **Dein Handy** | Android 11 oder neuer, mit Fingerabdruck, wenn danach gefragt werden soll |
| **Ein zweites Handy** | Nur für unterwegs. Android 11 oder neuer |

## Installieren

Die Dateien gibt es unter [Releases](https://github.com/Azab28/Zoba/releases):

| Datei | Wohin damit |
|---|---|
| `ZobaPC-Setup-….exe` | Der Computer |
| `ZobaPC-….msi` | Dasselbe als Windows-Installer-Paket, zum Beispiel für `msiexec /qn` |
| `ZobaRemote-….apk` | Dein Handy |
| `ZobaHost-….apk` | Das zweite Handy |

Die Dateien sind nicht mit einem bezahlten Zertifikat signiert. Windows meldet „Der Computer wurde durch Windows geschützt“: Klicke auf **Weitere Informationen** und dann auf **Trotzdem ausführen**. Ein Computer, auf dem Smart App Control eingeschaltet ist, startet solche Programme gar nicht. Android bittet dich, Apps aus dem Browser oder Dateimanager zuzulassen, mit dem du die APK öffnest.

### Koppeln und entsperren

<img src="images/de/pc-pairing.webp" width="260" align="right" alt="Zoba PC zeigt einen Kopplungscode">

1. Öffne am Computer **Zoba PC** über das Startmenü und speichere dein Windows-Kennwort.
2. Klicke auf **Handy koppeln**. Öffne am Handy Zoba Remote, tippe auf **Mit dem Computer koppeln** und scanne den Code.
3. Sperre den Computer und tippe auf **Entsperren**.

Die Anmeldung mit Kennwort und PIN bleibt in Windows, wie sie ist. Zoba ist ein weiterer Weg hinein und ersetzt sie nicht.

<br clear="right">

### Vom Handy aus einschalten

Für Wake-on-LAN müssen Windows und das BIOS mitspielen. Zoba Remote erklärt es unter **Einstellungen > Hilfe beim Einschalten**, und Zoba PC zeigt es für dein eigenes Mainboard, mit einer Schaltfläche, die den Schnellstart ausschaltet.

Ob der Computer auf das Signal wartet, siehst du so: Fahr ihn herunter und warte eine halbe Minute. Leuchtet dann ein Lämpchen am Netzwerkanschluss, ist das ein gutes Zeichen.

Er startet nicht? Schalte den Computer von Hand ein und tippe auf derselben Seite von Zoba Remote auf **Signal testen**. Dann siehst du, ob das Signal ankommt. **Aus dem Standby** und **Ausgeschaltet** probieren danach von selbst den ganzen Weg aus.

### Von unterwegs benutzen

<img src="images/de/host.webp" width="200" align="right" alt="Zoba Host auf einem zweiten Handy, mit einem Kopplungscode">

1. Öffne auf dem zweiten Handy **Zoba Host** und schalte ihn ein. Lass das Handy zu Hause, am Ladegerät und im WLAN.
2. Tippe dort auf **Handy koppeln**. Geh auf deinem eigenen Handy zu **Einstellungen > Host-Handy** und scanne den Code.
3. Richte in Zoba Host ein, wie dein Handy es von unterwegs findet. Einer dieser vier Wege genügt:
   - **Direkt über den Router:** niemand dazwischen. Der Router braucht eine eigene öffentliche Adresse und leitet den TCP-Port 47830 an das zweite Handy weiter. [DuckDNS](https://www.duckdns.org) gibt deinem Zuhause einen kostenlosen Namen, und Zoba Host hält ihn aktuell.
   - **Cloudflare-Relay:** ein kleines Programm in deinem eigenen kostenlosen Cloudflare-Konto. Der Router bleibt, wie er ist. Den Knopf, der es erstellt, findest du in [relay/README.md](../relay/README.md).
   - **Tailscale:** Installiere [Tailscale](https://tailscale.com/download) auf beiden Handys und melde dich mit demselben Konto an.
   - **Ein anderes VPN:** jedes, das in dein Heimnetz führt.
4. Öffne zu Hause noch einmal **Einstellungen > Host-Handy** in Zoba Remote. So lernt dein Handy den neuen Weg kennen.

Zu Hause ändert sich nichts. Unterwegs nimmt Zoba Remote von selbst den Weg über den Host. Entsperren, Energiesparen und Herunterfahren verlangen dann immer deinen Fingerabdruck.

Willst du den Computer unterwegs auch benutzen, wähle unter **Einstellungen > Host-Handy** eine App wie AnyDesk aus. Sie öffnet sich nach dem Entsperren von selbst.

Zwei Tipps für das zweite Handy: Ohne Displaysperre ist es nach einem Neustart von selbst wieder bereit. Und manche Hersteller beenden Apps im Hintergrund, dabei hilft [dontkillmyapp.com](https://dontkillmyapp.com).

<br clear="right">

### Updates

Zoba sucht einmal am Tag nach einer neuen Version und zeigt eine Benachrichtigung mit dem Download. Von selbst installiert es nichts. Installiere die neuen Dateien über die alten: Dein Kennwort, die gekoppelten Handys und die Widgets bleiben.

Abschalten kannst du das in Zoba Remote unter **Einstellungen > Info und Updates**, in Zoba Host unter **Info und Updates** und in **Zoba PC**.

## Ist das sicher?

- **Dein Kennwort** verlässt den Computer nie. Es ist mit einem Schlüssel des Windows-Dienstes verschlüsselt und liegt an einem Ort, den nur das Konto SYSTEM öffnet. Wer auf dem Computer Administrator ist, kann trotzdem herankommen.
- **Jede Anfrage ist signiert**, mit einem Schlüssel, der das Handy nicht verlassen kann. Der Schlüssel für den Finger signiert erst nach deinem Fingerabdruck, und eine aufgezeichnete Anfrage ist später nichts mehr wert.
- **Handy und Computer erkennen einander** an den Schlüsseln, die sie über den Kopplungscode getauscht haben. Alles zwischen ihnen ist verschlüsselt.
- **Zoba PC lauscht nur im lokalen Netzwerk**, auf Port 47820.
- **Weder Zoba Host noch ein Relay kann etwas entsperren.** Sie geben weiter, was sie nicht lesen können. Wie das gedacht ist, steht in [host.md](host.md).
- **Handy verloren?** Entferne es in Zoba PC. Das wirkt sofort.
- **Nichts geschieht heimlich.** Zoba PC zeigt die letzten Anfragen, und die Ereignisanzeige bewahrt sie unter `ZobaPc` auf.
- **Die Suche nach Updates** öffnet die Seite der neuesten Version auf GitHub, so wie ein Browser. Über dich oder deine Computer wird nichts mitgeschickt.

Zu Hause genügt zum Sperren, Energiesparen und Herunterfahren ein Tippen, ohne Fingerabdruck. Auch für das Entsperren kannst du ihn dort abschalten. Dann kann jeder, der dein entsperrtes Handy in der Hand hat, den Computer entsperren.

## Wenn etwas nicht klappt

- **Das Handy sagt, der Computer sei aus, aber er ist an:** Beide müssen im selben Netzwerk sein und nicht in einem Gastnetz.
- **Du hast dein Windows-Kennwort geändert:** Speichere das neue in Zoba PC. Ein falsches Kennwort probiert Zoba nur einmal.
- **Du willst es loswerden:** Deinstalliere Zoba PC unter **Einstellungen > Apps**. Das Kennwort und die gekoppelten Handys verschwinden mit.
- **Der Anmeldebildschirm selbst macht Probleme:** Starte Windows im abgesicherten Modus, melde dich mit deinem Kennwort an und lösche diesen Registrierungsschlüssel. Er ist die einzige Verbindung zwischen Zoba und dem Anmeldebildschirm. In den abgesicherten Modus kommst du, wenn du auf dem Anmeldebildschirm die Umschalttaste gedrückt hältst, während du auf „Neu starten“ klickst, und dann **Problembehandlung > Erweiterte Optionen > Starteinstellungen** wählst.

  ```text
  HKEY_LOCAL_MACHINE\SOFTWARE\Microsoft\Windows\CurrentVersion\Authentication\Credential Providers\{FDBBD106-9417-481A-BB45-92E84580FD81}
  ```

- **Alles andere:** Tippe in einer der beiden Apps oder in Zoba PC auf **Fehler melden**. Das öffnet hier ein Formular, in dem deine Version schon steht.

## Wie weit es ist

Zoba ist jung. Das Entsperren mit dem Fingerabdruck funktioniert auf einem echten Handy und Windows 11 mit einem lokalen Konto. Noch nicht auf echten Geräten bestätigt sind das Einschalten des Computers, der Energiesparmodus, Zoba Host von unterwegs, Windows 10 und Microsoft-Konten. Wenn du etwas davon ausprobierst, ist ein Issue darüber willkommen, wie es lief.

Zoba wurde auf Englisch und Arabisch geschrieben. Die anderen zehn Sprachen hat noch kein Muttersprachler geprüft, weder in den Apps noch hier. Auch Korrekturen sind also willkommen.

## Selbst bauen

**Die Computerseite** braucht das .NET 10 SDK und die Visual Studio Build Tools 2022 oder neuer mit C++. Dieser Befehl führt alle Tests aus und legt die Installationsdateien in `pc\out` ab. Installiert wird dabei nichts.

```powershell
powershell -ExecutionPolicy Bypass -File pc\scripts\build.ps1
```

**Die Handyseite** braucht das JDK 17 und das Android SDK 37:

```powershell
cd android
.\gradlew :core:test :remote:assembleRelease :host:assembleRelease
```

Die APKs werden mit deinem eigenen Debug-Schlüssel signiert. Android installiert sie deshalb nicht über die von Releases.

GitHub macht das alles nach jedem Push, installiert danach Zoba PC, probiert es aus und entfernt es wieder, und startet beide Apps in einem Android-Emulator. Wie das geht, steht in [build-test.yml](../.github/workflows/build-test.yml).

| Ordner | Was darin ist |
|---|---|
| `pc` | Der Windows-Dienst, das Fenster, der Teil auf dem Anmeldebildschirm und die Installationsprogramme. Mehr in [pc/README.md](../pc/README.md) |
| `android/core` | Das Protokoll und Wake-on-LAN, ganz ohne Android-Code |
| `android/home` | Was beide Apps im Heimnetz tun |
| `android/remote` | Zoba Remote |
| `android/host` | Zoba Host |
| `relay` | Cloudflare-Relay |
| `shared/wake-on-lan.txt` | Die BIOS-Einstellungen der einzelnen Mainboard-Hersteller. Beide Seiten lesen diese Datei. Korrekturen sind willkommen |

### Eine Sprache hinzufügen

- **Beide Apps:** Übersetze `src/main/res/values/strings.xml` aus `android/home`, `android/remote` und `android/host` nach `values-xx/strings.xml`; `xx` ist das Kürzel der Sprache. Sie erscheint dann von selbst in den Einstellungen des Handys.
- **Zoba PC:** Übersetze `pc/src/Zoba.Settings/Languages/en.xaml` in eine Datei `xx.xaml` daneben und ergänze oben in `Texts.cs` eine Zeile dafür.
- **Diese Seite:** Übersetze `README.md` nach `docs/README.xx.md` und nimm sie oben in jeder Fassung in die Liste der Sprachen auf.

`.\gradlew lint` und die Tests von Zoba PC melden, wenn ein Satz fehlt.

## Gemacht mit

[.NET](https://github.com/dotnet/runtime) und [QRCoder](https://github.com/Shane32/QRCoder) (MIT), [Kotlin](https://kotlinlang.org), [Jetpack Compose](https://developer.android.com/compose) und [ZXing](https://github.com/zxing/zxing) (Apache 2.0), dem Code-Scanner von Google und dem [WiX Toolset](https://wixtoolset.org) (MS-RL).

Gestaltet von [Azab](https://github.com/Azab28).

## Lizenz

[MIT](../LICENSE). Du darfst Zoba benutzen, ändern und weitergeben, solange die Lizenz dabei bleibt.
