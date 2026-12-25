# Zoba

[![Build test](https://github.com/Azab28/Zoba/actions/workflows/build-test.yml/badge.svg)](https://github.com/Azab28/Zoba/actions/workflows/build-test.yml)

[English](../README.md) · [العربية](README.ar.md) · [Deutsch](README.de.md) · [Español](README.es.md) · [Français](README.fr.md) · [हिन्दी](README.hi.md) · **Italiano** · [日本語](README.ja.md) · [Português (BR)](README.pt-BR.md) · [Русский](README.ru.md) · [Türkçe](README.tr.md) · [简体中文](README.zh-CN.md)

Accendi e sblocca il tuo PC Windows dal telefono Android, con la tua impronta.

<p>
  <img src="images/it/home.webp" width="200" alt="Zoba Remote: un grande pulsante che accende il computer e lo sblocca">
  <img src="images/it/widgets.webp" width="200" alt="Widget di Zoba di dimensioni, forme e colori diversi nella schermata Home">
  <img src="images/it/widget-page.webp" width="200" alt="La scelta di dimensione, forma, colore e stile di un widget">
  <img src="images/it/looks.webp" width="200" alt="La stessa pagina in blu, viola, arancione e rosa, chiara, scura e nera">
</p>

- **Un tocco.** Il telefono accende il computer, aspetta la schermata di blocco, chiede la tua impronta, e Windows esegue l’accesso.
- **Bloccare, sospendere e spegnere.** Lo fa lo stesso telefono, a casa o da ovunque.
- **Widget.** Ogni computer ha i suoi: accendere e sbloccare, solo accendere o solo sbloccare. Piccoli come l’icona di un’app o più grandi, con la forma, il colore e lo stile che preferisci.
- **Accanto al pulsante Wi-Fi.** Un pulsante nelle impostazioni rapide del telefono accende un computer e lo sblocca, anche dalla schermata di blocco.
- **Più computer.** Associane uno scansionando un codice, oppure cerca nella rete per aggiungerne uno che il telefono deve solo accendere.
- **Da ovunque.** Un vecchio telefono che resta a casa inoltra le tue richieste: direttamente tramite il router, oppure con il tuo ponte Cloudflare gratuito, Tailscale o un’altra VPN. Poi può aprirsi da sola l’app con cui controlli il computer.
- **Aiuto con Wake-on-LAN.** Zoba prova se il segnale arriva al computer, riconosce la tua scheda madre, mostra le sue impostazioni del BIOS e avvisa quando l’Avvio rapido è d’intralcio.
- **Come piace a te.** Chiaro, scuro o nero, nel colore che scegli o nei colori del tuo sfondo.
- **12 lingue.** Arabo, cinese, francese, giapponese, hindi, inglese, italiano, portoghese, russo, spagnolo, tedesco e turco.
- **Niente account e niente cloud.** A casa il telefono parla solo con i tuoi dispositivi. L’unica cosa che interroga internet è la ricerca di aggiornamenti, e puoi disattivarla. Da fuori, le tue richieste passano per il modo che scegli tu, e nessuno lungo la strada può leggerle.

<img src="images/it/pc.webp" width="830" alt="Zoba PC sul computer, chiaro e scuro: password, telefoni, Wake-on-LAN, ultime richieste, colori e aggiornamenti">

## Cosa ti serve

| | |
|---|---|
| **Il computer** | Windows 10 o 11 con un processore Intel o AMD, e un account Windows con una password. Il PIN da solo non basta. Per accenderlo dal telefono servono anche un cavo di rete e una scheda madre con Wake-on-LAN |
| **Il tuo telefono** | Android 11 o successivo, con un’impronta se vuoi che venga chiesta |
| **Un secondo telefono** | Solo per l’uso fuori casa. Android 11 o successivo |

## Installazione

Scarica i file da [Releases](https://github.com/Azab28/Zoba/releases):

| File | Dove va |
|---|---|
| `ZobaPC-Setup-….exe` | Il computer |
| `ZobaPC-….msi` | Lo stesso programma come pacchetto Windows Installer, per esempio per `msiexec /qn` |
| `ZobaRemote-….apk` | Il tuo telefono |
| `ZobaHost-….apk` | Il secondo telefono |

I file non sono firmati con un certificato a pagamento. Windows mostra «PC protetto da Windows»: fai clic su **Ulteriori informazioni** e poi su **Esegui comunque**. Un computer con Smart App Control attivo non esegue affatto programmi di questo tipo. Android ti chiede di consentire le app dal browser o dal gestore di file con cui apri l’APK.

### Associare e sbloccare

<img src="images/it/pc-pairing.webp" width="260" align="right" alt="Zoba PC con un codice di associazione">

1. Sul computer, apri **Zoba PC** dal menu Start e salva la tua password di Windows.
2. Fai clic su **Associa un telefono**. Sul telefono, apri Zoba Remote, tocca **Associa al computer** e scansiona il codice.
3. Blocca il computer e tocca **Sblocca**.

L’accesso a Windows con password e PIN resta dov’è. Zoba è un modo in più per entrare e non li sostituisce.

<br clear="right">

### Accenderlo dal telefono

Per Wake-on-LAN, Windows e il BIOS devono essere d’accordo. Zoba Remote lo spiega in **Impostazioni > Aiuto per l’accensione**, e Zoba PC lo mostra per la tua scheda madre, con un pulsante che disattiva l’Avvio rapido.

Per capire se il computer è in ascolto, spegnilo e aspetta mezzo minuto. Una luce accanto alla porta di rete è un buon segno.

Non si avvia? Accendi il computer a mano e tocca **Prova il segnale** nella stessa pagina di Zoba Remote. Ti dice se il segnale arriva. **Da sospeso** e **Da spento** provano poi da soli tutto il percorso.

### Usarlo fuori casa

<img src="images/it/host.webp" width="200" align="right" alt="Zoba Host su un secondo telefono, con un codice di associazione">

1. Sul secondo telefono, apri **Zoba Host** e attivalo. Lascialo a casa, in carica e sul Wi-Fi di casa.
2. Lì tocca **Associa un telefono**. Sul tuo telefono, vai in **Impostazioni > Telefono host** e scansiona il codice.
3. In Zoba Host, imposta come il tuo telefono lo trova da fuori. Basta uno di questi quattro modi:
   - **Diretto, tramite il router:** nessuno in mezzo. Il router deve avere un indirizzo pubblico tutto suo e inoltrare la porta TCP 47830 al secondo telefono. [DuckDNS](https://www.duckdns.org) dà a casa tua un nome gratuito, e Zoba Host lo tiene aggiornato.
   - **Ponte Cloudflare:** un piccolo programma sul tuo account Cloudflare gratuito. Il router resta com’è. Il pulsante che lo crea è in [relay/README.md](../relay/README.md).
   - **Tailscale:** installa [Tailscale](https://tailscale.com/download) su entrambi i telefoni e accedi con lo stesso account.
   - **Un’altra VPN:** una qualsiasi che porti alla rete di casa.
4. A casa, apri ancora una volta **Impostazioni > Telefono host** in Zoba Remote. Così il tuo telefono impara il nuovo modo.

A casa non cambia nulla. Fuori, Zoba Remote passa dall’host da solo. Per sbloccare, sospendere e spegnere chiede allora sempre la tua impronta.

Per usare il computer anche da fuori, scegli un’app come AnyDesk in **Impostazioni > Telefono host**. Si apre da sola dopo lo sblocco.

Due consigli per il secondo telefono: senza blocco schermo torna a funzionare da solo dopo un riavvio, e alcuni produttori fermano le app in background, un problema per cui aiuta [dontkillmyapp.com](https://dontkillmyapp.com).

<br clear="right">

### Aggiornamenti

Zoba cerca una nuova versione una volta al giorno e mostra una notifica con il download. Non installa nulla da solo. Installa i file nuovi sopra quelli vecchi: la password, i telefoni associati e i widget restano.

Per disattivare questa ricerca, apri **Impostazioni > Informazioni e aggiornamenti** in Zoba Remote, **Informazioni e aggiornamenti** in Zoba Host, oppure **Zoba PC**.

## È sicuro?

- **La tua password** non lascia mai il computer. È cifrata con una chiave del servizio di Windows, in un posto che solo l’account SYSTEM apre. Chi è amministratore del computer può arrivarci.
- **Ogni richiesta è firmata** da una chiave che non può lasciare il telefono. La chiave dell’impronta firma solo dopo la tua impronta, e una richiesta registrata in seguito non vale più nulla.
- **Telefono e computer si riconoscono** dalle chiavi che si sono scambiati con il codice di associazione. Tutto ciò che passa tra loro è cifrato.
- **Zoba PC ascolta solo sulla rete locale**, sulla porta 47820.
- **Né Zoba Host né un ponte possono sbloccare nulla.** Inoltrano ciò che non possono leggere. Il progetto è descritto in [host.md](host.md).
- **Hai perso il telefono?** Rimuovilo in Zoba PC. Ha effetto subito.
- **Niente avviene di nascosto.** Zoba PC mostra le ultime richieste, e il Visualizzatore eventi le conserva sotto `ZobaPc`.
- **La ricerca di aggiornamenti** apre la pagina dell’ultima versione su GitHub, come farebbe un browser. Non invia nulla su di te o sui tuoi computer.

A casa, per bloccare, sospendere e spegnere basta un tocco, senza impronta. Lì puoi disattivare l’impronta anche per lo sblocco. In quel caso chiunque abbia in mano il tuo telefono sbloccato può sbloccare il computer.

## Se qualcosa va storto

- **Il telefono dice che il computer è spento, ma è acceso:** devono essere entrambi sulla stessa rete, e non su una rete per ospiti.
- **Hai cambiato la password di Windows:** salva quella nuova in Zoba PC. Zoba prova una password sbagliata una volta sola.
- **Vuoi toglierlo:** disinstalla Zoba PC in **Impostazioni > App**. Porta via con sé la password e i telefoni associati.
- **È proprio la schermata di accesso a dare problemi:** avvia Windows in modalità provvisoria, accedi con la password ed elimina questa chiave del Registro di sistema. È l’unico legame tra Zoba e la schermata di accesso. Per arrivare alla modalità provvisoria, tieni premuto Maiusc mentre fai clic su Riavvia nella schermata di accesso, poi scegli **Risoluzione dei problemi > Opzioni avanzate > Impostazioni di avvio**.

  ```text
  HKEY_LOCAL_MACHINE\SOFTWARE\Microsoft\Windows\CurrentVersion\Authentication\Credential Providers\{FDBBD106-9417-481A-BB45-92E84580FD81}
  ```

- **Per qualsiasi altra cosa:** tocca **Segnala un bug** in una delle due app o in Zoba PC. Si apre qui un modulo con la tua versione già inserita.

## A che punto è

Zoba è giovane. Lo sblocco con l’impronta funziona su un telefono vero e Windows 11 con un account locale. Non ancora confermati su dispositivi veri: l’accensione del computer, la sospensione, Zoba Host da fuori casa, Windows 10 e gli account Microsoft. Se provi una di queste cose, è gradita una issue che racconti com’è andata.

Zoba è stato scritto in inglese e arabo. Nessun madrelingua ha ancora controllato le altre dieci lingue, né nelle app né qui, quindi anche le correzioni sono benvenute.

## Compilarlo

**La parte del computer** richiede .NET 10 SDK e Visual Studio Build Tools 2022 o successivo con C++. Questo comando esegue tutti i test e lascia i programmi di installazione in `pc\out`. Non installa nulla.

```powershell
powershell -ExecutionPolicy Bypass -File pc\scripts\build.ps1
```

**La parte del telefono** richiede JDK 17 e l’SDK Android 37:

```powershell
cd android
.\gradlew :core:test :remote:assembleRelease :host:assembleRelease
```

Gli APK sono firmati con la tua chiave di debug, quindi Android non li installa sopra quelli di Releases.

GitHub fa tutto questo dopo ogni push, poi installa Zoba PC, lo prova e lo rimuove, e avvia entrambe le app su un emulatore Android. [build-test.yml](../.github/workflows/build-test.yml) dice come.

| Cartella | Cosa contiene |
|---|---|
| `pc` | Il servizio di Windows, la finestra, la parte nella schermata di accesso e i programmi di installazione. Altro in [pc/README.md](../pc/README.md) |
| `android/core` | Il protocollo e Wake-on-LAN, senza codice Android |
| `android/home` | Ciò che le due app fanno nella rete di casa |
| `android/remote` | Zoba Remote |
| `android/host` | Zoba Host |
| `relay` | Ponte Cloudflare |
| `shared/wake-on-lan.txt` | Le impostazioni del BIOS di ogni produttore di schede madri. Entrambe le parti leggono questo file. Le correzioni sono benvenute |

### Aggiungere una lingua

- **Le due app:** traduci `src/main/res/values/strings.xml` di `android/home`, `android/remote` e `android/host` in `values-xx/strings.xml`, dove `xx` è il codice della lingua. Poi compare da sola nelle impostazioni del telefono.
- **Zoba PC:** traduci `pc/src/Zoba.Settings/Languages/en.xaml` in un `xx.xaml` accanto, e aggiungi una riga per la lingua all’inizio di `Texts.cs`.
- **Questa pagina:** traduci `README.md` in `docs/README.xx.md`, e aggiungilo all’elenco delle lingue all’inizio di ogni versione.

`.\gradlew lint` e i test di Zoba PC segnalano se manca una frase.

## Fatto con

[.NET](https://github.com/dotnet/runtime) e [QRCoder](https://github.com/Shane32/QRCoder) (MIT), [Kotlin](https://kotlinlang.org), [Jetpack Compose](https://developer.android.com/compose) e [ZXing](https://github.com/zxing/zxing) (Apache 2.0), lo scanner di codici di Google e [WiX Toolset](https://wixtoolset.org) (MS-RL).

Progettato da [Azab](https://github.com/Azab28).

## Licenza

[MIT](../LICENSE). Puoi usare Zoba, modificarlo e condividerlo, purché la licenza resti con lui.
