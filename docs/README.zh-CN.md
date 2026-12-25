# Zoba

[![Build test](https://github.com/Azab28/Zoba/actions/workflows/build-test.yml/badge.svg)](https://github.com/Azab28/Zoba/actions/workflows/build-test.yml)

[English](../README.md) · [العربية](README.ar.md) · [Deutsch](README.de.md) · [Español](README.es.md) · [Français](README.fr.md) · [हिन्दी](README.hi.md) · [Italiano](README.it.md) · [日本語](README.ja.md) · [Português (BR)](README.pt-BR.md) · [Русский](README.ru.md) · [Türkçe](README.tr.md) · **简体中文**

用 Android 手机给 Windows 电脑开机，并用指纹解锁。

<p>
  <img src="images/zh-CN/home.webp" width="200" alt="Zoba Remote：一个大按钮，给电脑开机并解锁">
  <img src="images/zh-CN/widgets.webp" width="200" alt="主屏幕上不同大小、形状和颜色的 Zoba 小组件">
  <img src="images/zh-CN/widget-page.webp" width="200" alt="选择小组件的大小、形状、颜色和样式">
  <img src="images/zh-CN/looks.webp" width="200" alt="同一个页面的蓝色、紫色、橙色和玫瑰色，浅色、深色和纯黑">
</p>

- **点一下就行。** 手机给电脑开机，等待锁屏界面出现，验证您的指纹，然后 Windows 自动登录。
- **锁定、睡眠和关机。** 同一部手机都能做到，在家或在外面都可以。
- **小组件。** 每台电脑都有自己的小组件：开机并解锁、仅开机，或仅解锁。可以小到一个应用图标，也可以更大，形状、颜色和样式随您选择。
- **就在 Wi-Fi 按钮旁边。** 手机快捷设置里的按钮可以让电脑开机并解锁，在锁屏界面也能用。
- **支持多台电脑。** 扫描二维码来配对，或者搜索网络，添加一台只需要用手机开机的电脑。
- **在哪里都能用。** 留在家里的旧手机会转发您的请求：经路由器直连，或通过您自己的免费 Cloudflare 中转、Tailscale 或其他 VPN。之后还可以自动打开您用来控制电脑的应用。
- **帮您设置 Wake-on-LAN。** Zoba 会测试信号能否到达电脑，认出您的主板，显示需要的 BIOS 设置，并在快速启动造成妨碍时提醒您。
- **外观随您喜欢。** 浅色、深色或纯黑，可以用您选的颜色，也可以跟随壁纸的颜色。
- **12 种语言。** 阿拉伯语、德语、俄语、法语、葡萄牙语、日语、土耳其语、西班牙语、意大利语、印地语、英语和中文。
- **不用账号，也不用云。** 在家里，您的手机只与您自己的设备通信。只有检查更新时才会访问互联网，而且可以关闭。在外面时，您的请求只走您选择的方式，途中没有人能读取。

<img src="images/zh-CN/pc.webp" width="830" alt="电脑上的 Zoba PC，浅色和深色：密码、手机、Wake-on-LAN、最近的请求、颜色和更新">

## 需要什么

| | |
|---|---|
| **电脑** | 使用 Intel 或 AMD 处理器的 Windows 10 或 11，以及设有密码的 Windows 账户。只有 PIN 是不够的。要用手机开机，还需要网线和支持 Wake-on-LAN 的主板 |
| **您的手机** | Android 11 或更高版本。如果希望验证指纹，请先录入指纹 |
| **另一部手机** | 只有在外面使用时才需要。Android 11 或更高版本 |

## 安装

从 [Releases](https://github.com/Azab28/Zoba/releases) 下载文件：

| 文件 | 装在哪里 |
|---|---|
| `ZobaPC-Setup-….exe` | 电脑 |
| `ZobaPC-….msi` | 同一个程序的 Windows Installer 安装包，例如用于 `msiexec /qn` |
| `ZobaRemote-….apk` | 您的手机 |
| `ZobaHost-….apk` | 另一部手机 |

这些文件没有付费证书的签名。Windows 会提示“Windows 已保护你的电脑”：请点击**更多信息**，再点击**仍要运行**。开启了智能应用控制（Smart App Control）的电脑完全不会运行这类程序。Android 会请您允许从打开 APK 的浏览器或文件管理器安装应用。

### 配对和解锁

<img src="images/zh-CN/pc-pairing.webp" width="260" align="right" alt="显示配对二维码的 Zoba PC">

1. 在电脑上，从“开始”菜单打开 **Zoba PC**，保存您的 Windows 密码。
2. 点击**配对手机**。在手机上打开 Zoba Remote，点按**与电脑配对**，然后扫描二维码。
3. 锁定电脑，然后点按**解锁**。

Windows 原有的密码和 PIN 登录方式保持不变。Zoba 只是多了一种登录方式，不会取代它们。

<br clear="right">

### 用手机开机

Wake-on-LAN 需要在 Windows 和 BIOS 中都设置好。Zoba Remote 在**设置 > 开机帮助**中有说明，Zoba PC 则会显示您这块主板的设置，还有一个关闭快速启动的按钮。

想知道电脑是否在等待信号，可以把它关机，等半分钟。如果网线接口旁的灯亮着，就是好兆头。

电脑没有启动？请手动开机，然后在 Zoba Remote 的同一页面点按 **测试信号**，它会告诉您信号能否到达。接着可以用 **从睡眠唤醒** 和 **从关机启动** 自动测试整个过程。

### 在外面使用

<img src="images/zh-CN/host.webp" width="200" align="right" alt="另一部手机上的 Zoba Host，显示配对二维码">

1. 在另一部手机上打开 **Zoba Host** 并将其开启。把这部手机留在家里，接上充电器并连接家里的 Wi-Fi。
2. 在那部手机上点按**配对手机**。在您自己的手机上，进入**设置 > 中转手机**并扫描二维码。
3. 在 Zoba Host 中设置您的手机从外面找到它的方式。以下四种任选一种即可：
   - **经路由器直连：** 中间没有第三方。路由器需要有独立的公网地址，并把 TCP 端口 47830 转发到第二部手机。[DuckDNS](https://www.duckdns.org) 可以给您家一个免费名称，Zoba Host 会自动更新它。
   - **Cloudflare 中转：** 一个运行在您自己的免费 Cloudflare 账号上的小程序。路由器无需改动。创建它的按钮在 [relay/README.md](../relay/README.md) 中。
   - **Tailscale：** 在两部手机上都安装 [Tailscale](https://tailscale.com/download)，并登录同一个账号。
   - **其他 VPN：** 任何能连到家庭网络的都可以。
4. 在家里再次打开 Zoba Remote 的 **设置 > 中转手机**。这样您的手机就会知道新的方式。

在家时一切照旧。在外面时，Zoba Remote 会自动通过中转手机连接。这时解锁、睡眠和关机始终要求验证指纹。

如果还想在外面使用电脑，请在 **设置 > 中转手机** 中选择 AnyDesk 之类的应用。解锁后它会自动打开。

关于另一部手机的两点建议：如果不设屏幕锁，它重启后会自动恢复工作；有些厂商会停止后台应用，[dontkillmyapp.com](https://dontkillmyapp.com) 可以帮您解决。

<br clear="right">

### 更新

Zoba 每天检查一次新版本，并通过通知提供下载链接。它不会自行安装任何东西。请直接覆盖安装新文件：您的密码、已配对的手机和小组件都会保留。

要关闭检查，请在 Zoba Remote 中打开**设置 > 关于与更新**，在 Zoba Host 中打开**关于与更新**，或者打开 **Zoba PC**。

## 安全吗？

- **您的密码**绝不会离开电脑。它用 Windows 服务的密钥加密，保存在只有 SYSTEM 账户才能打开的位置。不过，这台电脑的管理员有办法取得它。
- **每个请求都有签名**，签名所用的密钥无法离开手机。指纹密钥只有在验证您的指纹后才会签名，录下来的请求以后也毫无用处。
- **手机和电脑能认出对方**，靠的是配对时通过二维码交换的密钥。它们之间的所有通信都是加密的。
- **Zoba PC 只监听本地网络**，端口是 47820。
- **Zoba Host 和中转都什么也解锁不了。** 它们只转发自己读不懂的内容。设计说明见 [host.md](host.md)。
- **手机丢了？** 在 Zoba PC 中移除它，立即生效。
- **没有任何暗中的操作。** Zoba PC 会显示最近的请求，事件查看器也会以 `ZobaPc` 的名称保存记录。
- **检查更新**时，会像浏览器一样打开 GitHub 上最新版本的页面，不会发送任何关于您或您电脑的信息。

在家时，锁定、睡眠和关机只需轻点一下，无需指纹。解锁时的指纹验证在家也可以关闭。这样一来，任何拿着您已解锁手机的人都能解锁电脑。

## 遇到问题时

- **手机提示电脑已关机，但电脑是开着的：** 两者必须在同一个网络中，而且不能是访客网络。
- **您更改了 Windows 密码：** 请在 Zoba PC 中保存新密码。错误的密码 Zoba 只会尝试一次。
- **您想删除它：** 在**设置 > 应用**中卸载 Zoba PC。密码和已配对的手机会一并删除。
- **登录界面本身出了问题：** 以安全模式启动 Windows，用密码登录，然后删除下面的注册表项。它是 Zoba 与登录界面之间唯一的联系。要进入安全模式，请在登录界面按住 Shift 键并点击“重启”，然后选择**疑难解答 > 高级选项 > 启动设置**。

  ```text
  HKEY_LOCAL_MACHINE\SOFTWARE\Microsoft\Windows\CurrentVersion\Authentication\Credential Providers\{FDBBD106-9417-481A-BB45-92E84580FD81}
  ```

- **其他问题：** 在任一应用或 Zoba PC 中点按**报告问题**，就会在这里打开一个已填好版本号的表单。

## 目前的进展

Zoba 还很年轻。指纹解锁已在真实手机和使用本地账户的 Windows 11 上正常工作。以下几项尚未在真实设备上确认：给电脑开机、让电脑睡眠、从外面使用 Zoba Host、Windows 10，以及 Microsoft 账户。如果您试过其中任何一项，欢迎提交 issue 告诉我们结果。

Zoba 用英语和阿拉伯语编写。其他十种语言，无论是在应用中还是在这里，都还没有经过母语人士检查，因此也欢迎指正。

## 自行构建

**电脑端**需要 .NET 10 SDK，以及带有 C++ 的 Visual Studio Build Tools 2022 或更高版本。以下命令会运行所有测试，并把安装程序放在 `pc\out` 中，不会安装任何东西。

```powershell
powershell -ExecutionPolicy Bypass -File pc\scripts\build.ps1
```

**手机端**需要 JDK 17 和 Android SDK 37：

```powershell
cd android
.\gradlew :core:test :remote:assembleRelease :host:assembleRelease
```

APK 用您自己的调试密钥签名，因此 Android 不会把它们覆盖安装到 Releases 中的版本上。

每次推送后，GitHub 都会完成以上所有步骤，然后安装 Zoba PC，试用后再卸载，并在 Android 模拟器中启动两个应用。具体做法见 [build-test.yml](../.github/workflows/build-test.yml)。

| 文件夹 | 内容 |
|---|---|
| `pc` | Windows 服务、窗口、登录界面上的组件，以及安装程序。详见 [pc/README.md](../pc/README.md) |
| `android/core` | 协议和 Wake-on-LAN，不含任何 Android 代码 |
| `android/home` | 两个应用在家庭网络中的共同功能 |
| `android/remote` | Zoba Remote |
| `android/host` | Zoba Host |
| `relay` | Cloudflare 中转 |
| `shared/wake-on-lan.txt` | 各主板厂商的 BIOS 设置。电脑端和手机端都读取这个文件。欢迎指正 |

### 添加语言

- **两个应用：** 把 `android/home`、`android/remote` 和 `android/host` 中的 `src/main/res/values/strings.xml` 翻译成 `values-xx/strings.xml`，其中 `xx` 是语言代码。之后它会自动出现在手机的设置中。
- **Zoba PC：** 把 `pc/src/Zoba.Settings/Languages/en.xaml` 翻译成同一文件夹中的 `xx.xaml`，并在 `Texts.cs` 的开头为它添加一行。
- **本页面：** 把 `README.md` 翻译成 `docs/README.xx.md`，并把它加到每个版本开头的语言列表中。

如果漏译了句子，`.\gradlew lint` 和 Zoba PC 的测试会提示您。

## 使用的项目

[.NET](https://github.com/dotnet/runtime) 和 [QRCoder](https://github.com/Shane32/QRCoder)（MIT），[Kotlin](https://kotlinlang.org)、[Jetpack Compose](https://developer.android.com/compose) 和 [ZXing](https://github.com/zxing/zxing)（Apache 2.0），Google 的扫码器，以及 [WiX Toolset](https://wixtoolset.org)（MS-RL）。

设计：[Azab](https://github.com/Azab28)。

## 许可证

[MIT](../LICENSE)。您可以使用、修改和分享 Zoba，只要保留其许可证。
