# Zoba

[![Build test](https://github.com/Azab28/Zoba/actions/workflows/build-test.yml/badge.svg)](https://github.com/Azab28/Zoba/actions/workflows/build-test.yml)

[English](../README.md) · [العربية](README.ar.md) · [Deutsch](README.de.md) · [Español](README.es.md) · **Français** · [हिन्दी](README.hi.md) · [Italiano](README.it.md) · [日本語](README.ja.md) · [Português (BR)](README.pt-BR.md) · [Русский](README.ru.md) · [Türkçe](README.tr.md) · [简体中文](README.zh-CN.md)

Allumez et déverrouillez votre PC Windows depuis votre téléphone Android, avec votre empreinte.

<p>
  <img src="images/fr/home.webp" width="200" alt="Zoba Remote : un grand bouton qui allume l’ordinateur et le déverrouille">
  <img src="images/fr/widgets.webp" width="200" alt="Des widgets Zoba de tailles, de formes et de couleurs différentes sur l’écran d’accueil">
  <img src="images/fr/widget-page.webp" width="200" alt="Le choix de la taille, de la forme, de la couleur et du style d’un widget">
  <img src="images/fr/looks.webp" width="200" alt="La même page en bleu, violet, orange et rose, en clair, sombre et noir">
</p>

- **Un seul geste.** Le téléphone allume l’ordinateur, attend l’écran de verrouillage, demande votre empreinte, et Windows ouvre votre session.
- **Verrouiller, mettre en veille, éteindre.** Le même téléphone le fait aussi, à la maison ou de n’importe où.
- **Des widgets.** Chaque ordinateur a les siens : allumer et déverrouiller, seulement allumer ou seulement déverrouiller. Aussi petits qu’une icône d’application ou plus grands, avec la forme, la couleur et le style que vous aimez.
- **À côté du bouton Wi-Fi.** Un bouton dans les réglages rapides du téléphone allume un ordinateur et le déverrouille, même depuis l’écran de verrouillage.
- **Plusieurs ordinateurs.** Associez-en un en scannant un code, ou cherchez sur le réseau pour en ajouter un que le téléphone doit seulement allumer.
- **De n’importe où.** Un vieux téléphone qui reste à la maison transmet vos demandes : directement par votre box, ou par votre propre relais Cloudflare gratuit, Tailscale ou un autre VPN. L’application avec laquelle vous contrôlez l’ordinateur peut ensuite s’ouvrir d’elle-même.
- **De l’aide pour Wake-on-LAN.** Zoba vérifie si le signal parvient à l’ordinateur, reconnaît votre carte mère, montre ses réglages BIOS et signale quand le Démarrage rapide gêne.
- **À votre goût.** Clair, sombre ou noir, dans la couleur de votre choix ou celles de votre fond d’écran.
- **12 langues.** Allemand, anglais, arabe, chinois, espagnol, français, hindi, italien, japonais, portugais, russe et turc.
- **Ni compte ni cloud.** À la maison, votre téléphone ne parle qu’à vos propres appareils. Seule la recherche de mises à jour interroge Internet, et vous pouvez la désactiver. De l’extérieur, vos demandes passent par le moyen que vous choisissez, et personne en chemin ne peut les lire.

<img src="images/fr/pc.webp" width="830" alt="Zoba PC sur l’ordinateur, en clair et en sombre : mot de passe, téléphones, Wake-on-LAN, dernières demandes, couleurs et mises à jour">

## Ce qu’il vous faut

| | |
|---|---|
| **L’ordinateur** | Windows 10 ou 11 avec un processeur Intel ou AMD, et un compte Windows avec un mot de passe. Un code PIN seul ne suffit pas. Pour l’allumer depuis le téléphone, il faut aussi un câble réseau et une carte mère avec Wake-on-LAN |
| **Votre téléphone** | Android 11 ou plus récent, avec une empreinte si vous voulez qu’elle soit demandée |
| **Un second téléphone** | Seulement pour l’utilisation hors de chez vous. Android 11 ou plus récent |

## Installation

Téléchargez les fichiers depuis [Releases](https://github.com/Azab28/Zoba/releases) :

| Fichier | Où l’installer |
|---|---|
| `ZobaPC-Setup-….exe` | L’ordinateur |
| `ZobaPC-….msi` | La même chose sous forme de paquet Windows Installer, par exemple pour `msiexec /qn` |
| `ZobaRemote-….apk` | Votre téléphone |
| `ZobaHost-….apk` | Le second téléphone |

Les fichiers ne sont pas signés avec un certificat payant. Windows affiche « Windows a protégé votre ordinateur » : cliquez sur **Informations complémentaires**, puis sur **Exécuter quand même**. Un ordinateur où Smart App Control est activé n’exécute pas du tout ce genre de programmes. Android vous demande d’autoriser les applications provenant du navigateur ou du gestionnaire de fichiers avec lequel vous ouvrez l’APK.

### Associer et déverrouiller

<img src="images/fr/pc-pairing.webp" width="260" align="right" alt="Zoba PC affichant un code d’association">

1. Sur l’ordinateur, ouvrez **Zoba PC** depuis le menu Démarrer et enregistrez votre mot de passe Windows.
2. Cliquez sur **Associer un téléphone**. Sur le téléphone, ouvrez Zoba Remote, touchez **Associer à l’ordinateur** et scannez le code.
3. Verrouillez l’ordinateur, puis touchez **Déverrouiller**.

La connexion à Windows par mot de passe et par code PIN reste où elle est. Zoba est un moyen de plus d’entrer et ne les remplace pas.

<br clear="right">

### L’allumer depuis le téléphone

Pour Wake-on-LAN, Windows et le BIOS doivent être d’accord. Zoba Remote l’explique sous **Paramètres > Aide pour l’allumage**, et Zoba PC le montre pour votre propre carte mère, avec un bouton qui désactive le Démarrage rapide.

Pour savoir si l’ordinateur est à l’écoute, éteignez-le et attendez une demi-minute. Un voyant allumé près de sa prise réseau est bon signe.

Il ne démarre pas ? Allumez l’ordinateur à la main et touchez **Tester le signal** sur la même page de Zoba Remote. Vous saurez si le signal lui parvient. **Depuis la veille** et **Depuis l’arrêt** essaient ensuite tout le parcours d’eux-mêmes.

### L’utiliser hors de chez vous

<img src="images/fr/host.webp" width="200" align="right" alt="Zoba Host sur un second téléphone, avec un code d’association">

1. Sur le second téléphone, ouvrez **Zoba Host** et activez-le. Laissez-le chez vous, sur son chargeur et sur le Wi-Fi de la maison.
2. Touchez-y **Associer un téléphone**. Sur votre propre téléphone, allez dans **Paramètres > Téléphone hôte** et scannez le code.
3. Dans Zoba Host, réglez la façon dont votre téléphone le trouve de l’extérieur. Un seul de ces quatre moyens suffit :
   - **Direct, par le routeur :** personne entre les deux. La box doit avoir sa propre adresse publique et rediriger le port TCP 47830 vers le second téléphone. [DuckDNS](https://www.duckdns.org) donne à votre maison un nom gratuit, et Zoba Host le tient à jour.
   - **Relais Cloudflare :** un petit programme sur votre propre compte Cloudflare gratuit. La box reste telle quelle. Le bouton qui le crée se trouve dans [relay/README.md](../relay/README.md).
   - **Tailscale :** installez [Tailscale](https://tailscale.com/download) sur les deux téléphones et connectez-vous au même compte.
   - **Un autre VPN :** n’importe lequel, s’il mène au réseau de votre maison.
4. À la maison, ouvrez encore une fois **Paramètres > Téléphone hôte** dans Zoba Remote. C’est ainsi que votre téléphone apprend le nouveau moyen.

À la maison, rien ne change. Dehors, Zoba Remote passe par l’hôte de lui-même. Déverrouiller, mettre en veille et éteindre demandent alors toujours votre empreinte.

Pour utiliser aussi l’ordinateur à distance, choisissez une application comme AnyDesk dans **Paramètres > Téléphone hôte**. Elle s’ouvre d’elle-même après le déverrouillage.

Deux conseils pour le second téléphone : sans verrouillage de l’écran, il se remet en service tout seul après un redémarrage, et certains fabricants arrêtent les applications en arrière-plan, ce à quoi [dontkillmyapp.com](https://dontkillmyapp.com) peut aider.

<br clear="right">

### Mises à jour

Zoba cherche une nouvelle version une fois par jour et affiche une notification avec le téléchargement. Il n’installe rien de lui-même. Installez les nouveaux fichiers par-dessus les anciens : votre mot de passe, les téléphones associés et les widgets restent.

Pour désactiver cette recherche, ouvrez **Paramètres > À propos et mises à jour** dans Zoba Remote, **À propos et mises à jour** dans Zoba Host, ou **Zoba PC**.

## Est-ce sûr ?

- **Votre mot de passe** ne quitte jamais l’ordinateur. Il est chiffré avec une clé du service Windows, à un endroit que seul le compte SYSTEM ouvre. Une personne administratrice de l’ordinateur peut y accéder.
- **Chaque demande est signée** par une clé qui ne peut pas quitter le téléphone. La clé de l’empreinte ne signe qu’après votre empreinte, et une demande enregistrée ne vaut plus rien ensuite.
- **Le téléphone et l’ordinateur se reconnaissent** grâce aux clés échangées avec le code d’association. Tout ce qui passe entre eux est chiffré.
- **Zoba PC n’écoute que sur le réseau local**, sur le port 47820.
- **Ni Zoba Host ni un relais ne peuvent déverrouiller quoi que ce soit.** Ils transmettent ce qu’ils ne peuvent pas lire. Leur conception est décrite dans [host.md](host.md).
- **Téléphone perdu ?** Retirez-le dans Zoba PC. L’effet est immédiat.
- **Rien ne se passe en cachette.** Zoba PC montre les dernières demandes, et l’Observateur d’événements les conserve sous `ZobaPc`.
- **La recherche de mises à jour** ouvre la page de la dernière version sur GitHub, comme le ferait un navigateur. Rien sur vous ni sur vos ordinateurs n’est envoyé.

À la maison, verrouiller, mettre en veille et éteindre ne demandent qu’une touche, sans empreinte. Vous pouvez aussi y désactiver l’empreinte pour le déverrouillage. Toute personne qui tient votre téléphone déverrouillé peut alors déverrouiller l’ordinateur.

## En cas de problème

- **Le téléphone dit que l’ordinateur est éteint alors qu’il est allumé :** les deux doivent être sur le même réseau, et pas sur un réseau invité.
- **Vous avez changé votre mot de passe Windows :** enregistrez le nouveau dans Zoba PC. Zoba n’essaie un mauvais mot de passe qu’une seule fois.
- **Vous n’en voulez plus :** désinstallez Zoba PC sous **Paramètres > Applications**. Le mot de passe et les téléphones associés partent avec.
- **L’écran de connexion lui-même se comporte mal :** démarrez Windows en mode sans échec, connectez-vous avec votre mot de passe et supprimez cette clé du Registre. C’est le seul lien entre Zoba et l’écran de connexion. Pour arriver au mode sans échec, maintenez la touche Maj enfoncée pendant que vous cliquez sur Redémarrer sur l’écran de connexion, puis choisissez **Dépannage > Options avancées > Paramètres de démarrage**.

  ```text
  HKEY_LOCAL_MACHINE\SOFTWARE\Microsoft\Windows\CurrentVersion\Authentication\Credential Providers\{FDBBD106-9417-481A-BB45-92E84580FD81}
  ```

- **Pour tout le reste :** touchez **Signaler un bug** dans l’une des deux applications ou dans Zoba PC. Un formulaire s’ouvre ici, avec votre version déjà remplie.

## Où en est le projet

Zoba est jeune. Le déverrouillage par empreinte fonctionne sur un vrai téléphone et Windows 11 avec un compte local. Pas encore confirmé sur de vrais appareils : l’allumage de l’ordinateur, sa mise en veille, Zoba Host depuis l’extérieur, Windows 10 et les comptes Microsoft. Si vous essayez l’un d’eux, une issue qui raconte comment cela s’est passé est la bienvenue.

Zoba a été écrit en anglais et en arabe. Les dix autres langues n’ont encore été relues par aucune personne dont c’est la langue maternelle, ni dans les applications ni ici. Les corrections sont donc aussi les bienvenues.

## Le compiler

**La partie ordinateur** demande le SDK .NET 10 et Visual Studio Build Tools 2022 ou plus récent avec C++. Cette commande lance tous les tests et laisse les installateurs dans `pc\out`. Elle n’installe rien.

```powershell
powershell -ExecutionPolicy Bypass -File pc\scripts\build.ps1
```

**La partie téléphone** demande JDK 17 et le SDK Android 37 :

```powershell
cd android
.\gradlew :core:test :remote:assembleRelease :host:assembleRelease
```

Les APK sont signés avec votre propre clé de débogage. Android ne les installe donc pas par-dessus ceux de Releases.

GitHub fait tout cela après chaque push, puis installe Zoba PC, l’essaie et le retire, et lance les deux applications dans un émulateur Android. [build-test.yml](../.github/workflows/build-test.yml) dit comment.

| Dossier | Ce qu’il contient |
|---|---|
| `pc` | Le service Windows, la fenêtre, la partie sur l’écran de connexion et les installateurs. Plus de détails dans [pc/README.md](../pc/README.md) |
| `android/core` | Le protocole et Wake-on-LAN, sans aucun code Android |
| `android/home` | Ce que font les deux applications sur le réseau de la maison |
| `android/remote` | Zoba Remote |
| `android/host` | Zoba Host |
| `relay` | Relais Cloudflare |
| `shared/wake-on-lan.txt` | Les réglages BIOS de chaque fabricant de cartes mères. Les deux parties lisent ce fichier. Les corrections sont les bienvenues |

### Ajouter une langue

- **Les deux applications :** traduisez `src/main/res/values/strings.xml` de `android/home`, `android/remote` et `android/host` dans `values-xx/strings.xml`, où `xx` est le code de la langue. Elle apparaît ensuite d’elle-même dans les paramètres du téléphone.
- **Zoba PC :** traduisez `pc/src/Zoba.Settings/Languages/en.xaml` dans un `xx.xaml` à côté, et ajoutez une ligne pour lui en haut de `Texts.cs`.
- **Cette page :** traduisez `README.md` dans `docs/README.xx.md`, et ajoutez-le à la liste des langues en haut de chaque version.

`.\gradlew lint` et les tests de Zoba PC signalent les phrases manquantes.

## Fait avec

[.NET](https://github.com/dotnet/runtime) et [QRCoder](https://github.com/Shane32/QRCoder) (MIT), [Kotlin](https://kotlinlang.org), [Jetpack Compose](https://developer.android.com/compose) et [ZXing](https://github.com/zxing/zxing) (Apache 2.0), le lecteur de codes de Google et [WiX Toolset](https://wixtoolset.org) (MS-RL).

Conçu par [Azab](https://github.com/Azab28).

## Licence

[MIT](../LICENSE). Vous pouvez utiliser Zoba, le modifier et le partager, tant que sa licence l’accompagne.
