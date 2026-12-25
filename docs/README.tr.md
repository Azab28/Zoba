# Zoba

[![Build test](https://github.com/Azab28/Zoba/actions/workflows/build-test.yml/badge.svg)](https://github.com/Azab28/Zoba/actions/workflows/build-test.yml)

[English](../README.md) · [العربية](README.ar.md) · [Deutsch](README.de.md) · [Español](README.es.md) · [Français](README.fr.md) · [हिन्दी](README.hi.md) · [Italiano](README.it.md) · [日本語](README.ja.md) · [Português (BR)](README.pt-BR.md) · [Русский](README.ru.md) · **Türkçe** · [简体中文](README.zh-CN.md)

Windows bilgisayarınızı Android telefonunuzdan başlatın ve parmak izinizle kilidini açın.

<p>
  <img src="images/tr/home.webp" width="200" alt="Zoba Remote: bilgisayarı başlatan ve kilidini açan tek büyük düğme">
  <img src="images/tr/widgets.webp" width="200" alt="Ana ekranda farklı boyut, şekil ve renklerde Zoba widget’ları">
  <img src="images/tr/widget-page.webp" width="200" alt="Bir widget’ın boyutunu, şeklini, rengini ve stilini seçme">
  <img src="images/tr/looks.webp" width="200" alt="Aynı sayfa mavi, mor, turuncu ve pembe; açık, koyu ve siyah">
</p>

- **Tek dokunuş.** Telefon bilgisayarı başlatır, kilit ekranını bekler, parmak izinizi ister ve Windows oturumu açar.
- **Kilitleme, uyku ve kapatma.** Bunları da aynı telefon yapar, evde ya da her yerden.
- **Widget’lar.** Her bilgisayarın kendi widget’ları vardır: başlatıp kilidini açan, yalnızca başlatan ya da yalnızca kilidini açan. Bir uygulama simgesi kadar küçük ya da daha büyük; şekli, rengi ve stili size kalmış.
- **Wi-Fi düğmesinin yanında.** Telefonun hızlı ayarlarındaki bir düğme, kilit ekranından bile bilgisayarı başlatır ve kilidini açar.
- **Birden fazla bilgisayar.** Kod tarayarak bir bilgisayarı eşleyin ya da telefonun yalnızca başlatacağı bir bilgisayarı ağda arayıp ekleyin.
- **Her yerden.** Evde kalan eski bir telefon isteklerinizi iletir: doğrudan modeminiz üzerinden ya da kendi ücretsiz Cloudflare aktarıcınız, Tailscale veya başka bir VPN ile. Ardından bilgisayarı yönettiğiniz uygulama kendiliğinden açılabilir.
- **Wake-on-LAN için yardım.** Zoba sinyalin bilgisayara ulaşıp ulaşmadığını test eder, anakartınızı tanır, BIOS ayarlarını gösterir ve Hızlı başlatma engel olduğunda söyler.
- **Sizin görünümünüz.** Açık, koyu ya da siyah; seçtiğiniz renkte ya da duvar kâğıdınızın renklerinde.
- **12 dil.** Almanca, Arapça, Çince, Fransızca, Hintçe, İngilizce, İspanyolca, İtalyanca, Japonca, Portekizce, Rusça ve Türkçe.
- **Hesap yok, bulut yok.** Evde telefonunuz yalnızca kendi cihazlarınızla konuşur. İnternete soran tek şey güncelleme denetimidir ve onu kapatabilirsiniz. Dışarıdan istekleriniz seçtiğiniz yoldan gider ve yolda kimse onları okuyamaz.

<img src="images/tr/pc.webp" width="830" alt="Bilgisayarda Zoba PC, açık ve koyu: parola, telefonlar, Wake-on-LAN, son istekler, renkler ve güncellemeler">

## Neler gerekiyor

| | |
|---|---|
| **Bilgisayar** | Intel ya da AMD işlemcide Windows 10 veya 11 ve parolası olan bir Windows hesabı. Tek başına PIN yetmez. Telefondan başlatmak için ayrıca bir ağ kablosu ve Wake-on-LAN destekleyen bir anakart |
| **Telefonunuz** | Android 11 veya üstü; parmak izi sorulsun istiyorsanız kayıtlı bir parmak izi |
| **İkinci bir telefon** | Yalnızca ev dışında kullanmak için. Android 11 veya üstü |

## Kurulum

Dosyaları [Releases](https://github.com/Azab28/Zoba/releases) sayfasından indirin:

| Dosya | Nereye kurulur |
|---|---|
| `ZobaPC-Setup-….exe` | Bilgisayara |
| `ZobaPC-….msi` | Aynı programın Windows Installer paketi, örneğin `msiexec /qn` için |
| `ZobaRemote-….apk` | Telefonunuza |
| `ZobaHost-….apk` | İkinci telefona |

Dosyalar ücretli bir sertifikayla imzalı değil. Windows “Windows kişisel bilgisayarınızı korudu” der: önce **Ek bilgi**, sonra **Yine de çalıştır** seçeneğine tıklayın. Smart App Control açık olan bir bilgisayar böyle programları hiç çalıştırmaz. Android, APK’yı açtığınız tarayıcıdan ya da dosya yöneticisinden uygulama yüklemeye izin vermenizi ister.

### Eşleme ve kilit açma

<img src="images/tr/pc-pairing.webp" width="260" align="right" alt="Eşleme kodu gösteren Zoba PC">

1. Bilgisayarda Başlat menüsünden **Zoba PC** programını açın ve Windows parolanızı kaydedin.
2. **Telefon eşle** düğmesine tıklayın. Telefonda Zoba Remote’u açın, **Bilgisayarla eşle** düğmesine dokunun ve kodu tarayın.
3. Bilgisayarı kilitleyin ve **Kilidi aç** düğmesine dokunun.

Windows’ta parola ve PIN ile oturum açma olduğu gibi kalır. Zoba ek bir giriş yoludur, onların yerini almaz.

<br clear="right">

### Telefondan başlatma

Wake-on-LAN için hem Windows’un hem BIOS’un ayarlanması gerekir. Zoba Remote bunu **Ayarlar > Başlatma yardımı** altında anlatır. Zoba PC ise kendi anakartınızın ayarlarını gösterir ve Hızlı başlatma’yı kapatan bir düğme sunar.

Bilgisayarın sinyal bekleyip beklemediğini görmek için onu kapatın ve yarım dakika bekleyin. Ağ girişinin yanında yanan bir ışık iyi bir işarettir.

Başlamıyor mu? Bilgisayarı elle açın ve Zoba Remote’un aynı sayfasında **Sinyali test et** düğmesine dokunun. Sinyalin ulaşıp ulaşmadığını söyler. Ardından **Uykudan** ve **Kapalıyken** bütün yolu kendiliğinden dener.

### Ev dışında kullanma

<img src="images/tr/host.webp" width="200" align="right" alt="İkinci bir telefonda, eşleme koduyla Zoba Host">

1. İkinci telefonda **Zoba Host** uygulamasını açın ve etkinleştirin. Telefonu evde, şarjda ve evdeki Wi-Fi’a bağlı bırakın.
2. Orada **Telefon eşle** düğmesine dokunun. Kendi telefonunuzda **Ayarlar > Host telefonu** bölümüne gidin ve kodu tarayın.
3. Telefonunuzun onu dışarıdan nasıl bulacağını Zoba Host’ta ayarlayın. Bu dört yoldan biri yeterli:
   - **Doğrudan, modem üzerinden:** arada kimse yok. Modemin kendine ait genel bir adresi olmalı ve 47830 numaralı TCP portunu ikinci telefona yönlendirmeli. [DuckDNS](https://www.duckdns.org) evinize ücretsiz bir ad verir, Zoba Host da onu güncel tutar.
   - **Cloudflare aktarıcısı:** kendi ücretsiz Cloudflare hesabınızda küçük bir program. Modem olduğu gibi kalır. Onu oluşturan düğme [relay/README.md](../relay/README.md) sayfasında.
   - **Tailscale:** iki telefona da [Tailscale](https://tailscale.com/download) kurun ve aynı hesapla giriş yapın.
   - **Başka bir VPN:** ev ağınıza ulaştıran herhangi biri.
4. Evdeyken Zoba Remote’ta **Ayarlar > Host telefonu** bölümünü bir kez daha açın. Telefonunuz yeni yolu böyle öğrenir.

Evde hiçbir şey değişmez. Dışarıda Zoba Remote kendiliğinden host üzerinden gider. Kilit açmak, uykuya almak ve kapatmak için o zaman her zaman parmak izinizi ister.

Bilgisayarı dışarıdan kullanmak da isterseniz **Ayarlar > Host telefonu** altında AnyDesk gibi bir uygulama seçin. Kilit açıldıktan sonra kendiliğinden açılır.

İkinci telefon için iki öneri: ekran kilidi yoksa yeniden başlatıldıktan sonra kendiliğinden çalışmaya devam eder. Bazı üreticiler arka plandaki uygulamaları durdurur; bu konuda [dontkillmyapp.com](https://dontkillmyapp.com) yardımcı olur.

<br clear="right">

### Güncellemeler

Zoba günde bir kez yeni sürüm arar ve indirme bağlantısıyla bir bildirim gösterir. Kendiliğinden hiçbir şey kurmaz. Yeni dosyaları eskilerin üzerine kurun: parolanız, eşlenen telefonlar ve widget’lar yerinde kalır.

Bunu kapatmak için Zoba Remote’ta **Ayarlar > Hakkında ve güncellemeler**, Zoba Host’ta **Hakkında ve güncellemeler** bölümünü ya da **Zoba PC** programını açın.

## Güvenli mi?

- **Parolanız** bilgisayardan asla çıkmaz. Windows hizmetinin bir anahtarıyla şifrelenir ve yalnızca SYSTEM hesabının açtığı bir yerde durur. O bilgisayarda yönetici olan biri ona ulaşabilir.
- **Her istek imzalıdır** ve imza anahtarı telefondan çıkamaz. Parmak izi anahtarı ancak parmak izinizden sonra imzalar; kaydedilmiş bir istek de sonradan işe yaramaz.
- **Telefon ve bilgisayar birbirini tanır**, çünkü eşleme koduyla anahtarlarını değiştirmişlerdir. Aralarındaki her şey şifrelidir.
- **Zoba PC yalnızca yerel ağı dinler**, 47820 numaralı bağlantı noktasında.
- **Ne Zoba Host ne de bir aktarıcı kilit açabilir.** Okuyamadıkları şeyi iletirler. Tasarımı [host.md](host.md) dosyasında.
- **Telefonunuzu mu kaybettiniz?** Onu Zoba PC’den kaldırın. Hemen etkili olur.
- **Hiçbir şey gizlice olmaz.** Zoba PC son istekleri gösterir, Olay Görüntüleyicisi de onları `ZobaPc` adıyla saklar.
- **Güncelleme denetimi**, GitHub’daki en son sürümün sayfasını bir tarayıcı gibi açar. Sizinle ya da bilgisayarlarınızla ilgili hiçbir şey gönderilmez.

Evde kilitlemek, uykuya almak ve kapatmak için parmak izi gerekmez, tek dokunuş yeter. Kilit açmak için de parmak izini orada kapatabilirsiniz. O zaman kilidi açık telefonunuzu elinde tutan herkes bilgisayarın kilidini açabilir.

## Bir sorun çıkarsa

- **Telefon bilgisayarın kapalı olduğunu söylüyor ama bilgisayar açık:** ikisi de aynı ağda olmalı, misafir ağında olmamalı.
- **Windows parolanızı değiştirdiniz:** yenisini Zoba PC’ye kaydedin. Zoba yanlış bir parolayı yalnızca bir kez dener.
- **Kaldırmak istiyorsunuz:** Zoba PC’yi **Ayarlar > Uygulamalar** bölümünden kaldırın. Parola ve eşlenen telefonlar da onunla birlikte silinir.
- **Oturum açma ekranının kendisi sorun çıkarıyor:** Windows’u Güvenli Mod’da başlatın, parolanızla oturum açın ve bu kayıt defteri anahtarını silin. Zoba ile oturum açma ekranı arasındaki tek bağ budur. Güvenli Mod’a girmek için oturum açma ekranında Shift tuşunu basılı tutarak Yeniden başlat’a tıklayın, sonra **Sorun gider > Gelişmiş seçenekler > Başlangıç Ayarları** yolunu izleyin.

  ```text
  HKEY_LOCAL_MACHINE\SOFTWARE\Microsoft\Windows\CurrentVersion\Authentication\Credential Providers\{FDBBD106-9417-481A-BB45-92E84580FD81}
  ```

- **Başka bir şey varsa:** iki uygulamadan birinde ya da Zoba PC’de **Hata bildir** düğmesine dokunun. Burada, sürümünüzün yazılı olduğu bir form açılır.

## Ne durumda

Zoba henüz genç. Parmak iziyle kilit açma, gerçek bir telefonda ve yerel hesaplı Windows 11’de çalışıyor. Gerçek cihazlarda henüz doğrulanmayanlar: bilgisayarı başlatma, uykuya alma, evin dışından Zoba Host, Windows 10 ve Microsoft hesapları. Bunlardan birini denerseniz nasıl gittiğini anlatan bir issue açmanız bizi sevindirir.

Zoba İngilizce ve Arapça yazıldı. Diğer on dili henüz ana dili o olan kimse gözden geçirmedi, ne uygulamalarda ne de burada. Düzeltmelere de açığız.

## Derleme

**Bilgisayar tarafı** için .NET 10 SDK ve C++ bileşeniyle Visual Studio Build Tools 2022 veya üstü gerekir. Bu komut tüm testleri çalıştırır ve kurulum dosyalarını `pc\out` klasörüne koyar. Hiçbir şey kurmaz.

```powershell
powershell -ExecutionPolicy Bypass -File pc\scripts\build.ps1
```

**Telefon tarafı** için JDK 17 ve Android SDK 37 gerekir:

```powershell
cd android
.\gradlew :core:test :remote:assembleRelease :host:assembleRelease
```

APK’lar kendi hata ayıklama anahtarınızla imzalanır, bu yüzden Android onları Releases sayfasındakilerin üzerine kurmaz.

GitHub her push’tan sonra bunların hepsini yapar, ardından Zoba PC’yi kurar, dener ve kaldırır; iki uygulamayı da bir Android emülatöründe başlatır. Nasıl yaptığı [build-test.yml](../.github/workflows/build-test.yml) dosyasında.

| Klasör | İçinde ne var |
|---|---|
| `pc` | Windows hizmeti, pencere, oturum açma ekranındaki parça ve kurulum programları. Ayrıntılar: [pc/README.md](../pc/README.md) |
| `android/core` | Protokol ve Wake-on-LAN, Android koduna hiç bağlı olmadan |
| `android/home` | İki uygulamanın ev ağında yaptıkları |
| `android/remote` | Zoba Remote |
| `android/host` | Zoba Host |
| `relay` | Cloudflare aktarıcısı |
| `shared/wake-on-lan.txt` | Her anakart üreticisinin BIOS ayarları. Bu dosyayı iki taraf da okur. Düzeltmelere açığız |

### Dil ekleme

- **İki uygulama:** `android/home`, `android/remote` ve `android/host` içindeki `src/main/res/values/strings.xml` dosyasını `values-xx/strings.xml` olarak çevirin; `xx` dilin kodudur. Dil daha sonra telefonun ayarlarında kendiliğinden görünür.
- **Zoba PC:** `pc/src/Zoba.Settings/Languages/en.xaml` dosyasını yanına `xx.xaml` olarak çevirin ve `Texts.cs` dosyasının başına onun için bir satır ekleyin.
- **Bu sayfa:** `README.md` dosyasını `docs/README.xx.md` olarak çevirin ve her sürümün başındaki dil listesine ekleyin.

Bir cümle eksikse `.\gradlew lint` ve Zoba PC’nin testleri bunu söyler.

## Neyle yapıldı

[.NET](https://github.com/dotnet/runtime) ve [QRCoder](https://github.com/Shane32/QRCoder) (MIT), [Kotlin](https://kotlinlang.org), [Jetpack Compose](https://developer.android.com/compose) ve [ZXing](https://github.com/zxing/zxing) (Apache 2.0), Google’ın kod tarayıcısı ve [WiX Toolset](https://wixtoolset.org) (MS-RL).

Tasarlayan: [Azab](https://github.com/Azab28).

## Lisans

[MIT](../LICENSE). Lisansı yanında kaldığı sürece Zoba’yı kullanabilir, değiştirebilir ve paylaşabilirsiniz.
