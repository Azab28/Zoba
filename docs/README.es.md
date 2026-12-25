# Zoba

[![Build test](https://github.com/Azab28/Zoba/actions/workflows/build-test.yml/badge.svg)](https://github.com/Azab28/Zoba/actions/workflows/build-test.yml)

[English](../README.md) · [العربية](README.ar.md) · [Deutsch](README.de.md) · **Español** · [Français](README.fr.md) · [हिन्दी](README.hi.md) · [Italiano](README.it.md) · [日本語](README.ja.md) · [Português (BR)](README.pt-BR.md) · [Русский](README.ru.md) · [Türkçe](README.tr.md) · [简体中文](README.zh-CN.md)

Enciende y desbloquea tu PC con Windows desde tu teléfono Android, con tu huella.

<p>
  <img src="images/es/home.webp" width="200" alt="Zoba Remote: un botón grande que enciende el equipo y lo desbloquea">
  <img src="images/es/widgets.webp" width="200" alt="Widgets de Zoba de distintos tamaños, formas y colores en la pantalla de inicio">
  <img src="images/es/widget-page.webp" width="200" alt="Elegir el tamaño, la forma, el color y el estilo de un widget">
  <img src="images/es/looks.webp" width="200" alt="La misma página en azul, violeta, naranja y rosa, en claro, oscuro y negro">
</p>

- **Un toque.** El teléfono enciende el equipo, espera a la pantalla de bloqueo, te pide la huella y Windows inicia sesión.
- **Bloquear, suspender y apagar.** El mismo teléfono también lo hace, en casa o desde cualquier lugar.
- **Widgets.** Cada equipo tiene los suyos: encender y desbloquear, solo encender o solo desbloquear. Tan pequeños como el icono de una app o más grandes, con la forma, el color y el estilo que quieras.
- **Junto al botón de Wi-Fi.** Un botón en los ajustes rápidos del teléfono enciende un equipo y lo desbloquea, incluso desde la pantalla de bloqueo.
- **Varios equipos.** Vincula uno escaneando un código, o busca en la red para añadir otro que el teléfono solo tenga que encender.
- **Desde cualquier lugar.** Un teléfono viejo que se queda en casa transmite tus solicitudes: directamente por tu router, o por tu propio puente gratuito de Cloudflare, Tailscale u otra VPN. Después, la aplicación con la que controlas el equipo puede abrirse sola.
- **Ayuda con Wake-on-LAN.** Zoba prueba si la señal llega al equipo, reconoce tu placa base, muestra sus ajustes de BIOS y avisa cuando el Inicio rápido estorba.
- **A tu gusto.** Claro, oscuro o negro, en el color que elijas o en los colores de tu fondo de pantalla.
- **12 idiomas.** Alemán, árabe, chino, español, francés, hindi, inglés, italiano, japonés, portugués, ruso y turco.
- **Sin cuenta y sin nube.** En casa, tu teléfono habla solo con tus propios dispositivos. Lo único que consulta internet es la búsqueda de actualizaciones, y puedes desactivarla. Desde fuera, tus solicitudes van por donde tú elijas, y nadie en el camino puede leerlas.

<img src="images/es/pc.webp" width="830" alt="Zoba PC en el equipo, en claro y oscuro: contraseña, teléfonos, Wake-on-LAN, últimas solicitudes, colores y actualizaciones">

## Qué necesitas

| | |
|---|---|
| **El equipo** | Windows 10 u 11 con un procesador Intel o AMD, y una cuenta de Windows con contraseña. Con un PIN no basta. Para encenderlo desde el teléfono, además, un cable de red y una placa base con Wake-on-LAN |
| **Tu teléfono** | Android 11 o posterior, con huella si quieres que te la pida |
| **Un segundo teléfono** | Solo para usarlo fuera de casa. Android 11 o posterior |

## Instalación

Descarga los archivos de [Releases](https://github.com/Azab28/Zoba/releases):

| Archivo | Dónde va |
|---|---|
| `ZobaPC-Setup-….exe` | El equipo |
| `ZobaPC-….msi` | Lo mismo como paquete de Windows Installer, por ejemplo para `msiexec /qn` |
| `ZobaRemote-….apk` | Tu teléfono |
| `ZobaHost-….apk` | El segundo teléfono |

Los archivos no están firmados con un certificado de pago. Windows dice «Windows protegió su PC»: haz clic en **Más información** y después en **Ejecutar de todas formas**. Un equipo con Smart App Control activado no ejecuta este tipo de programas. Android te pide que permitas instalar apps desde el navegador o el gestor de archivos con el que abras el APK.

### Vincular y desbloquear

<img src="images/es/pc-pairing.webp" width="260" align="right" alt="Zoba PC mostrando un código de vinculación">

1. En el equipo, abre **Zoba PC** desde el menú Inicio y guarda tu contraseña de Windows.
2. Haz clic en **Vincular un teléfono**. En el teléfono, abre Zoba Remote, toca **Vincular con el equipo** y escanea el código.
3. Bloquea el equipo y toca **Desbloquear**.

El inicio de sesión de Windows con contraseña y PIN sigue donde estaba. Zoba es una forma más de entrar y no los sustituye.

<br clear="right">

### Encenderlo desde el teléfono

Para Wake-on-LAN, Windows y la BIOS tienen que estar de acuerdo. Zoba Remote lo explica en **Ajustes > Ayuda con el encendido**, y Zoba PC lo muestra para tu propia placa base, con un botón que desactiva el Inicio rápido.

Para saber si el equipo está a la escucha, apágalo y espera medio minuto. Una luz en su puerto de red es buena señal.

¿No arranca? Enciende el equipo a mano y toca **Probar la señal** en la misma página de Zoba Remote. Te dirá si la señal llega. **Desde suspensión** y **Desde apagado** prueban después todo el camino por sí solos.

### Usarlo fuera de casa

<img src="images/es/host.webp" width="200" align="right" alt="Zoba Host en un segundo teléfono, con un código de vinculación">

1. En el segundo teléfono, abre **Zoba Host** y actívalo. Déjalo en casa, en su cargador y en el Wi-Fi de casa.
2. Toca allí **Vincular un teléfono**. En tu propio teléfono, ve a **Ajustes > Teléfono host** y escanea el código.
3. En Zoba Host, configura cómo lo encuentra tu teléfono desde fuera. Basta con una de estas cuatro formas:
   - **Directo, por el router:** sin nadie en medio. El router necesita una dirección pública propia y redirige el puerto TCP 47830 al segundo teléfono. [DuckDNS](https://www.duckdns.org) le da a tu casa un nombre gratis, y Zoba Host lo mantiene al día.
   - **Puente de Cloudflare:** un pequeño programa en tu propia cuenta gratuita de Cloudflare. El router se queda como está. El botón que lo crea está en [relay/README.md](../relay/README.md).
   - **Tailscale:** instala [Tailscale](https://tailscale.com/download) en los dos teléfonos e inicia sesión con la misma cuenta.
   - **Otra VPN:** cualquiera que lleve a la red de tu casa.
4. En casa, abre una vez más **Ajustes > Teléfono host** en Zoba Remote. Así tu teléfono aprende la nueva forma de llegar.

En casa no cambia nada. Fuera, Zoba Remote pasa por el host sin que hagas nada. Para desbloquear, suspender o apagar siempre te pide la huella.

Para usar también el equipo desde fuera, elige una aplicación como AnyDesk en **Ajustes > Teléfono host**. Se abre sola después del desbloqueo.

Dos consejos para el segundo teléfono: sin bloqueo de pantalla vuelve a funcionar por sí solo después de reiniciarse, y algunos fabricantes detienen las apps en segundo plano, algo con lo que ayuda [dontkillmyapp.com](https://dontkillmyapp.com).

<br clear="right">

### Actualizaciones

Zoba busca una versión nueva una vez al día y muestra una notificación con la descarga. No instala nada por su cuenta. Instala los archivos nuevos encima de los anteriores: tu contraseña, los teléfonos vinculados y los widgets se conservan.

Para desactivarlo, abre **Ajustes > Información y actualizaciones** en Zoba Remote, **Información y actualizaciones** en Zoba Host, o **Zoba PC**.

## ¿Es seguro?

- **Tu contraseña** nunca sale del equipo. Está cifrada con una clave del servicio de Windows, en un lugar que solo abre la cuenta SYSTEM. Quien sea administrador del equipo puede llegar a ella.
- **Cada solicitud va firmada** con una clave que no puede salir del teléfono. La clave de la huella solo firma después de que pongas el dedo, y una solicitud grabada no sirve de nada más tarde.
- **El teléfono y el equipo se conocen** por las claves que intercambiaron con el código de vinculación. Todo lo que hablan va cifrado.
- **Zoba PC solo escucha en la red local**, en el puerto 47820.
- **Ni Zoba Host ni un puente pueden desbloquear nada.** Transmiten lo que no pueden leer. El diseño está en [host.md](host.md).
- **¿Has perdido el teléfono?** Quítalo en Zoba PC. Tiene efecto al momento.
- **Nada ocurre en secreto.** Zoba PC muestra las últimas solicitudes, y el Visor de eventos las guarda como `ZobaPc`.
- **La búsqueda de actualizaciones** abre la página de la última versión en GitHub, como haría un navegador. No envía nada sobre ti ni sobre tus equipos.

En casa, bloquear, suspender y apagar solo requieren un toque, sin huella. Allí también puedes desactivar la huella para desbloquear. Entonces, cualquiera que tenga en la mano tu teléfono desbloqueado puede desbloquear el equipo.

## Si algo va mal

- **El teléfono dice que el equipo está apagado, pero está encendido:** los dos tienen que estar en la misma red, y no en una red de invitados.
- **Has cambiado tu contraseña de Windows:** guarda la nueva en Zoba PC. Zoba prueba una contraseña incorrecta una sola vez.
- **Quieres quitarlo:** desinstala Zoba PC en **Configuración > Aplicaciones**. Se lleva consigo la contraseña y los teléfonos vinculados.
- **Falla la propia pantalla de inicio de sesión:** inicia Windows en modo seguro, entra con tu contraseña y borra esta clave del Registro. Es la única conexión entre Zoba y la pantalla de inicio de sesión. Para llegar al modo seguro, mantén pulsada la tecla Mayús mientras haces clic en Reiniciar en la pantalla de inicio de sesión, y elige **Solucionar problemas > Opciones avanzadas > Configuración de inicio**.

  ```text
  HKEY_LOCAL_MACHINE\SOFTWARE\Microsoft\Windows\CurrentVersion\Authentication\Credential Providers\{FDBBD106-9417-481A-BB45-92E84580FD81}
  ```

- **Cualquier otra cosa:** toca **Informar de un error** en cualquiera de las dos apps o en Zoba PC. Se abre aquí un formulario con tu versión ya escrita.

## En qué punto está

Zoba es joven. El desbloqueo con huella funciona en un teléfono real y Windows 11 con una cuenta local. Todavía sin confirmar en dispositivos reales: encender el equipo, suspenderlo, Zoba Host desde fuera de casa, Windows 10 y las cuentas de Microsoft. Si pruebas algo de esto, será bienvenida una issue que cuente cómo te fue.

Zoba se escribió en inglés y árabe. Ningún hablante nativo ha revisado todavía los otros diez idiomas, ni en las apps ni aquí, así que las correcciones también son bienvenidas.

## Compilarlo

**La parte del equipo** necesita el SDK de .NET 10 y Visual Studio Build Tools 2022 o posterior con C++. Esto ejecuta todas las pruebas y deja los instaladores en `pc\out`. No instala nada.

```powershell
powershell -ExecutionPolicy Bypass -File pc\scripts\build.ps1
```

**La parte del teléfono** necesita JDK 17 y el SDK de Android 37:

```powershell
cd android
.\gradlew :core:test :remote:assembleRelease :host:assembleRelease
```

Los APK se firman con tu propia clave de depuración, así que Android no los instala encima de los de Releases.

GitHub hace todo esto después de cada push; luego instala Zoba PC, lo prueba y lo desinstala, y abre las dos apps en un emulador de Android. [build-test.yml](../.github/workflows/build-test.yml) dice cómo.

| Carpeta | Qué contiene |
|---|---|
| `pc` | El servicio de Windows, la ventana, la parte de la pantalla de inicio de sesión y los instaladores. Más en [pc/README.md](../pc/README.md) |
| `android/core` | El protocolo y Wake-on-LAN, sin nada de código de Android |
| `android/home` | Lo que hacen las dos apps en la red de casa |
| `android/remote` | Zoba Remote |
| `android/host` | Zoba Host |
| `relay` | Puente de Cloudflare |
| `shared/wake-on-lan.txt` | Los ajustes de BIOS de cada fabricante de placas base. Las dos partes leen este archivo. Las correcciones son bienvenidas |

### Añadir un idioma

- **Las dos apps:** traduce `src/main/res/values/strings.xml` de `android/home`, `android/remote` y `android/host` en `values-xx/strings.xml`, donde `xx` es el código del idioma. Después aparece por sí solo en los ajustes del teléfono.
- **Zoba PC:** traduce `pc/src/Zoba.Settings/Languages/en.xaml` en un `xx.xaml` a su lado, y añade una línea para él al principio de `Texts.cs`.
- **Esta página:** traduce `README.md` en `docs/README.xx.md`, y añádelo a la lista de idiomas del principio de cada versión.

`.\gradlew lint` y las pruebas de Zoba PC avisan si falta alguna frase.

## Hecho con

[.NET](https://github.com/dotnet/runtime) y [QRCoder](https://github.com/Shane32/QRCoder) (MIT), [Kotlin](https://kotlinlang.org), [Jetpack Compose](https://developer.android.com/compose) y [ZXing](https://github.com/zxing/zxing) (Apache 2.0), el escáner de códigos de Google y [WiX Toolset](https://wixtoolset.org) (MS-RL).

Diseñado por [Azab](https://github.com/Azab28).

## Licencia

[MIT](../LICENSE). Puedes usar Zoba, modificarlo y compartirlo, siempre que la licencia lo acompañe.
