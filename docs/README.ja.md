# Zoba

[![Build test](https://github.com/Azab28/Zoba/actions/workflows/build-test.yml/badge.svg)](https://github.com/Azab28/Zoba/actions/workflows/build-test.yml)

[English](../README.md) · [العربية](README.ar.md) · [Deutsch](README.de.md) · [Español](README.es.md) · [Français](README.fr.md) · [हिन्दी](README.hi.md) · [Italiano](README.it.md) · **日本語** · [Português (Brasil)](README.pt-BR.md) · [Русский](README.ru.md) · [Türkçe](README.tr.md) · [简体中文](README.zh-CN.md)

Android スマホから、Windows パソコンの電源を入れ、指紋でロックを解除できます。

<p>
  <img src="images/ja/home.webp" width="200" alt="Zoba Remote：パソコンの電源を入れてロックを解除する大きなボタン">
  <img src="images/ja/widgets.webp" width="200" alt="ホーム画面に並んだ、大きさも形も色も違う Zoba のウィジェット">
  <img src="images/ja/widget-page.webp" width="200" alt="ウィジェットのサイズ、形、色、スタイルを選ぶ画面">
  <img src="images/ja/looks.webp" width="200" alt="同じ画面を青、紫、オレンジ、ローズで、ライト、ダーク、ブラックで表示したもの">
</p>

- **タップは 1 回。** スマホがパソコンの電源を入れ、ロック画面を待ち、指紋を確認すると、Windows にサインインします。
- **ウィジェット。** パソコンごとに、電源を入れてロックを解除、電源を入れるだけ、ロックを解除するだけの 3 種類があります。アプリのアイコンと同じ大きさから置けて、形も色もスタイルも選べます。
- **複数のパソコン。** コードをスキャンしてペア設定するか、ネットワークを検索して、電源を入れるだけのパソコンを追加できます。
- **どこからでも。** 家に置いた古いスマホが、Tailscale、ほかの VPN、またはルーターのポートを通じて、要求を中継します。
- **Wake-on-LAN の設定を手助け。** Zoba がマザーボードを調べて必要な BIOS の設定を示し、高速スタートアップが妨げになっているときは知らせます。
- **好みの見た目。** ライト、ダーク、ブラックから選べて、色は好きな色にも、壁紙に合わせた色にもできます。
- **12 言語。** アラビア語、イタリア語、英語、スペイン語、中国語、ドイツ語、トルコ語、日本語、ヒンディー語、フランス語、ポルトガル語、ロシア語。
- **アカウントもクラウドも不要。** スマホが通信する相手は、自分の端末だけです。インターネットに問い合わせるのは更新の確認だけで、オフにもできます。

<img src="images/ja/pc.webp" width="830" alt="パソコンの Zoba PC（ライトとダーク）：パスワード、スマホ、Wake-on-LAN、最近の要求、色、更新">

## 必要なもの

| | |
|---|---|
| **パソコン** | Intel または AMD のプロセッサで動く Windows 10 か 11 と、パスワードを設定した Windows アカウント。PIN だけでは使えません。スマホから電源を入れるには、有線 LAN と Wake-on-LAN 対応のマザーボードも必要です |
| **自分のスマホ** | Android 11 以降。指紋の確認を使う場合は、指紋の登録も必要です |
| **2 台目のスマホ** | 外出先から使う場合だけ必要です。Android 11 以降 |

## インストール

[Releases](https://github.com/Azab28/Zoba/releases) からファイルをダウンロードします。

| ファイル | インストール先 |
|---|---|
| `ZobaPC-Setup-….exe` | パソコン |
| `ZobaPC-….msi` | 同じ内容の Windows インストーラー パッケージ（`msiexec /qn` で使う場合など） |
| `ZobaRemote-….apk` | 自分のスマホ |
| `ZobaHost-….apk` | 2 台目のスマホ |

ファイルには有料の証明書による署名がありません。「Windows によって PC が保護されました」と表示されたら、**詳細情報**、**実行** の順にクリックしてください。Smart App Control が有効なパソコンでは、このようなプログラムはまったく起動しません。Android では、APK を開いたブラウザーまたはファイル管理アプリからのインストールを許可するよう求められます。

### ペア設定とロック解除

<img src="images/ja/pc-pairing.webp" width="260" align="right" alt="ペア設定コードを表示している Zoba PC">

1. パソコンのスタート メニューから **Zoba PC** を開き、Windows のパスワードを保存します。
2. **スマホをペア設定** をクリックします。スマホで Zoba Remote を開き、**パソコンとペア設定** をタップして、コードをスキャンします。
3. パソコンをロックして、**ロックを解除** をタップします。

Windows のパスワードや PIN でのサインインは、そのまま使えます。Zoba はサインイン方法を 1 つ増やすだけで、置き換えることはありません。

<br clear="right">

### スマホから電源を入れる

Wake-on-LAN には、Windows と BIOS の両方の設定が必要です。Zoba Remote では **設定 > 電源を入れるためのヘルプ** で説明しています。Zoba PC では、お使いのマザーボードに合わせた設定と、高速スタートアップを無効にするボタンが表示されます。

パソコンが信号を待っているかどうかは、シャットダウンして 30 秒ほど待つとわかります。LAN 端子のランプが点灯していれば、よい兆候です。

### 外出先から使う

<img src="images/ja/host.webp" width="200" align="right" alt="2 台目のスマホの Zoba Host とペア設定コード">

1. 2 台目のスマホで **Zoba Host** を開いて、オンにします。充電器につなぎ、家の Wi-Fi に接続したまま、家に置いておきます。
2. そのスマホで **スマホをペア設定** をタップします。自分のスマホで **設定 > ホスト端末** を開き、コードをスキャンします。
3. 両方のスマホに [Tailscale](https://tailscale.com/download) をインストールし、同じアカウントでログインします。ほかの VPN でも、ルーターからホストのポート 47830 に転送するポートでもかまいません。

家では何も変わりません。外出先では Zoba Remote が自動的にホストを経由し、ロック解除のときは必ず指紋を確認します。

2 台目のスマホについてのヒントが 2 つあります。画面ロックを設定しなければ、再起動しても自動的に動作を再開します。また、バックグラウンドのアプリを停止するメーカーもあり、その対処には [dontkillmyapp.com](https://dontkillmyapp.com) が役立ちます。

<br clear="right">

### 更新

Zoba は 1 日に 1 回新しいバージョンを確認し、ダウンロード先を通知します。自動でインストールすることはありません。新しいファイルは古いものに上書きでインストールしてください。パスワード、ペア設定したスマホ、ウィジェットはそのまま残ります。

オフにするには、Zoba Remote では **設定 > アプリ情報と更新**、Zoba Host では **アプリ情報と更新** を開きます。パソコンでは **Zoba PC** を開きます。

## 安全ですか？

- **パスワード**がパソコンの外に出ることはありません。Windows サービスの鍵で暗号化し、SYSTEM アカウントだけが開ける場所に保存します。ただし、そのパソコンの管理者は取り出すことができます。
- **ロック解除には毎回署名が付きます。** 署名に使う鍵は、スマホの外に出せません。指紋用の鍵は、指紋を確認した後にだけ署名します。要求を記録しても、後から使うことはできません。
- **スマホとパソコンは互いを確認します。** ペア設定コードを使って交換した鍵で確認し、通信はすべて暗号化します。
- **Zoba PC が待ち受けるのはローカル ネットワークだけです。** ポートは 47820 です。
- **Zoba Host では何もロック解除できません。** 自分では読めない内容を中継するだけです。設計は [host.md](host.md) にあります。
- **スマホをなくしたら、** Zoba PC で削除してください。すぐに使えなくなります。
- **こっそり動くことはありません。** 最近の要求は Zoba PC に表示され、イベント ビューアーにも `ZobaPc` として残ります。
- **更新の確認**では、ブラウザーと同じように GitHub の最新リリースのページを開きます。利用者やパソコンに関する情報は送信しません。

家で使うときの指紋の確認は、オフにできます。その場合、ロックを解除したスマホを持っている人なら誰でも、パソコンのロックを解除できます。

## うまくいかないとき

- **パソコンの電源が入っているのに、切れていると表示される：** 両方を同じネットワークに接続してください。ゲスト ネットワークでは使えません。
- **Windows のパスワードを変更した：** 新しいパスワードを Zoba PC に保存してください。間違ったパスワードは 1 回しか試しません。
- **削除したい：** **設定 > アプリ** で Zoba PC をアンインストールしてください。パスワードとペア設定したスマホも一緒に消えます。
- **サインイン画面そのものがおかしい：** Windows をセーフ モードで起動し、パスワードでサインインして、次のレジストリ キーを削除してください。Zoba とサインイン画面をつなぐのは、このキーだけです。セーフ モードにするには、サインイン画面で Shift キーを押しながら「再起動」をクリックし、**トラブルシューティング > 詳細オプション > スタートアップ設定** を選びます。

  ```text
  HKEY_LOCAL_MACHINE\SOFTWARE\Microsoft\Windows\CurrentVersion\Authentication\Credential Providers\{FDBBD106-9417-481A-BB45-92E84580FD81}
  ```

- **そのほかの問題：** どちらかのアプリか Zoba PC で **不具合を報告** を押してください。バージョンが入力済みのフォームが、ここで開きます。

## 現在の状況

Zoba はまだ新しいプログラムです。指紋でのロック解除は、実際のスマホと、ローカル アカウントの Windows 11 で動作しています。パソコンの電源を入れること、VPN 経由の Zoba Host、Windows 10、Microsoft アカウントは、実機ではまだ確認できていません。試した方は、結果を Issue で知らせていただけると助かります。

Zoba は英語とアラビア語で作られました。ほかの 10 言語は、アプリもこのページも、まだ母語話者の確認を受けていません。間違いの指摘も歓迎します。

## ビルドする

**パソコン側**には、.NET 10 SDK と、C++ を含む Visual Studio Build Tools 2022 以降が必要です。次のコマンドはすべてのテストを実行し、インストーラーを `pc\out` に作成します。何もインストールしません。

```powershell
powershell -ExecutionPolicy Bypass -File pc\scripts\build.ps1
```

**スマホ側**には、JDK 17 と Android SDK 37 が必要です。

```powershell
cd android
.\gradlew :core:test :remote:assembleRelease :host:assembleRelease
```

APK は自分のデバッグ用の鍵で署名されるため、Releases の APK に上書きでインストールすることはできません。

GitHub はプッシュのたびにこのすべてを行い、続いて Zoba PC をインストールして動作を確認してから削除し、両方のアプリを Android エミュレーターで起動します。手順は [build-test.yml](../.github/workflows/build-test.yml) にあります。

| フォルダー | 内容 |
|---|---|
| `pc` | Windows サービス、ウィンドウ、サインイン画面に表示される部分、インストーラー。詳しくは [pc/README.md](../pc/README.md) |
| `android/core` | プロトコルと Wake-on-LAN。Android のコードは含みません |
| `android/home` | 両方のアプリに共通する、家のネットワークでの処理 |
| `android/remote` | Zoba Remote |
| `android/host` | Zoba Host |
| `shared/wake-on-lan.txt` | マザーボードのメーカーごとの BIOS の設定。パソコン側もスマホ側もこのファイルを読みます。修正を歓迎します |

### 言語を追加する

- **両方のアプリ：** `android/home`、`android/remote`、`android/host` の `src/main/res/values/strings.xml` を翻訳して、`values-xx/strings.xml` に保存します。`xx` は言語コードです。追加した言語は、スマホの設定に自動的に表示されます。
- **Zoba PC：** `pc/src/Zoba.Settings/Languages/en.xaml` を翻訳して、同じフォルダーに `xx.xaml` として保存し、`Texts.cs` の先頭に 1 行追加します。
- **このページ：** `README.md` を翻訳して `docs/README.xx.md` に保存し、各言語版の先頭にある言語の一覧に追加します。

訳し忘れた文があれば、`.\gradlew lint` と Zoba PC のテストが知らせます。

## 使用しているもの

[.NET](https://github.com/dotnet/runtime) と [QRCoder](https://github.com/Shane32/QRCoder)（MIT）、[Kotlin](https://kotlinlang.org)、[Jetpack Compose](https://developer.android.com/compose)、[ZXing](https://github.com/zxing/zxing)（Apache 2.0）、Google のコード スキャナー、[WiX Toolset](https://wixtoolset.org)（MS-RL）。

デザイン: [Azab](https://github.com/Azab28)。
