# Zoba

[![Build test](https://github.com/Azab28/Zoba/actions/workflows/build-test.yml/badge.svg)](https://github.com/Azab28/Zoba/actions/workflows/build-test.yml)

[English](../README.md) · [العربية](README.ar.md) · [Deutsch](README.de.md) · [Español](README.es.md) · [Français](README.fr.md) · [हिन्दी](README.hi.md) · [Italiano](README.it.md) · [日本語](README.ja.md) · **Português (BR)** · [Русский](README.ru.md) · [Türkçe](README.tr.md) · [简体中文](README.zh-CN.md)

Ligue e desbloqueie seu PC com Windows pelo celular Android, com sua impressão digital.

<p>
  <img src="images/pt-BR/home.webp" width="200" alt="Zoba Remote: um botão grande que liga o computador e o desbloqueia">
  <img src="images/pt-BR/widgets.webp" width="200" alt="Widgets do Zoba em tamanhos, formas e cores diferentes na tela inicial">
  <img src="images/pt-BR/widget-page.webp" width="200" alt="Escolha do tamanho, da forma, da cor e do estilo de um widget">
  <img src="images/pt-BR/looks.webp" width="200" alt="A mesma página em azul, violeta, laranja e rosa, clara, escura e preta">
</p>

- **Um toque.** O celular liga o computador, espera a tela de bloqueio, pede sua impressão digital, e o Windows entra na sua conta.
- **Bloquear, suspender e desligar.** O mesmo celular também faz isso, em casa ou de qualquer lugar.
- **Widgets.** Cada computador tem os seus: ligar e desbloquear, só ligar ou só desbloquear. Pequenos como o ícone de um app ou maiores, na forma, na cor e no estilo que você quiser.
- **Ao lado do botão de Wi-Fi.** Um botão nas configurações rápidas do celular liga um computador e o desbloqueia, até pela tela de bloqueio.
- **Vários computadores.** Pareie um escaneando um código, ou procure na rede para adicionar outro que o celular só precise ligar.
- **De qualquer lugar.** Um celular antigo que fica em casa repassa seus pedidos: direto pelo roteador, ou pela sua própria ponte gratuita da Cloudflare, pelo Tailscale ou por outra VPN. Depois, o app que você usa para controlar o computador pode abrir sozinho.
- **Ajuda com Wake-on-LAN.** O Zoba testa se o sinal chega ao computador, reconhece sua placa-mãe, mostra as configurações de BIOS dela e avisa quando a Inicialização rápida atrapalha.
- **Do seu jeito.** Claro, escuro ou preto, na cor que você escolher ou nas cores do seu papel de parede.
- **12 idiomas.** Alemão, árabe, chinês, espanhol, francês, hindi, inglês, italiano, japonês, português, russo e turco.
- **Sem conta e sem nuvem.** Em casa, seu celular fala só com os seus próprios aparelhos. A única coisa que consulta a internet é a busca por atualizações, e você pode desativá-la. De fora, seus pedidos seguem pela forma que você escolher, e ninguém no caminho consegue lê-los.

<img src="images/pt-BR/pc.webp" width="830" alt="Zoba PC no computador, claro e escuro: senha, celulares, Wake-on-LAN, últimos pedidos, cores e atualizações">

## Do que você precisa

| | |
|---|---|
| **O computador** | Windows 10 ou 11 com processador Intel ou AMD, e uma conta do Windows com senha. Só o PIN não basta. Para ligá-lo pelo celular, também um cabo de rede e uma placa-mãe com Wake-on-LAN |
| **Seu celular** | Android 11 ou mais recente, com impressão digital se você quiser que ela seja pedida |
| **Um segundo celular** | Só para usar fora de casa. Android 11 ou mais recente |

## Instalação

Baixe os arquivos em [Releases](https://github.com/Azab28/Zoba/releases):

| Arquivo | Onde instalar |
|---|---|
| `ZobaPC-Setup-….exe` | No computador |
| `ZobaPC-….msi` | O mesmo programa como pacote do Windows Installer, por exemplo para `msiexec /qn` |
| `ZobaRemote-….apk` | No seu celular |
| `ZobaHost-….apk` | No segundo celular |

Os arquivos não são assinados com um certificado pago. O Windows diz “O Windows protegeu o computador”: clique em **Mais informações** e depois em **Executar assim mesmo**. Um computador com o Smart App Control ativado não executa esse tipo de programa. O Android pede que você permita apps vindos do navegador ou do gerenciador de arquivos com que abrir o APK.

### Parear e desbloquear

<img src="images/pt-BR/pc-pairing.webp" width="260" align="right" alt="Zoba PC mostrando um código de pareamento">

1. No computador, abra o **Zoba PC** pelo menu Iniciar e salve sua senha do Windows.
2. Clique em **Parear um celular**. No celular, abra o Zoba Remote, toque em **Parear com o computador** e escaneie o código.
3. Bloqueie o computador e toque em **Desbloquear**.

A entrada no Windows com senha e PIN continua onde está. O Zoba é mais um jeito de entrar e não substitui os outros.

<br clear="right">

### Ligar pelo celular

Para o Wake-on-LAN, o Windows e a BIOS precisam estar de acordo. O Zoba Remote explica isso em **Configurações > Ajuda para ligar**, e o Zoba PC mostra as configurações da sua própria placa-mãe, com um botão que desativa a Inicialização rápida.

Para saber se o computador está à escuta, desligue-o e espere meio minuto. Uma luz na porta de rede é um bom sinal.

Ele não liga? Ligue o computador com a mão e toque em **Testar o sinal** na mesma página do Zoba Remote. Ele diz se o sinal chega. **Suspenso** e **Desligado** testam depois o caminho inteiro sozinhos.

### Usar fora de casa

<img src="images/pt-BR/host.webp" width="200" align="right" alt="Zoba Host em um segundo celular, com um código de pareamento">

1. No segundo celular, abra o **Zoba Host** e ative-o. Deixe-o em casa, no carregador e no Wi-Fi de casa.
2. Nele, toque em **Parear um celular**. No seu próprio celular, vá em **Configurações > Celular host** e escaneie o código.
3. No Zoba Host, configure como o seu celular o encontra de fora. Uma destas quatro formas já basta:
   - **Direto, pelo roteador:** ninguém no meio. O roteador precisa de um endereço público só dele e encaminha a porta TCP 47830 para o segundo celular. O [DuckDNS](https://www.duckdns.org) dá à sua casa um nome grátis, e o Zoba Host o mantém atualizado.
   - **Ponte da Cloudflare:** um pequeno programa na sua própria conta gratuita da Cloudflare. O roteador fica como está. O botão que a cria está em [relay/README.md](../relay/README.md).
   - **Tailscale:** instale o [Tailscale](https://tailscale.com/download) nos dois celulares e entre na mesma conta.
   - **Outra VPN:** qualquer uma que leve à rede da sua casa.
4. Em casa, abra mais uma vez **Configurações > Celular host** no Zoba Remote. É assim que o seu celular conhece a nova forma.

Em casa nada muda. Fora dela, o Zoba Remote passa pelo host sozinho. Para desbloquear, suspender e desligar, ele sempre pede sua impressão digital.

Para também usar o computador de fora, escolha um app como o AnyDesk em **Configurações > Celular host**. Ele abre sozinho depois do desbloqueio.

Duas dicas para o segundo celular: sem bloqueio de tela, ele volta a funcionar sozinho depois de reiniciar, e alguns fabricantes encerram apps em segundo plano, algo em que o [dontkillmyapp.com](https://dontkillmyapp.com) ajuda.

<br clear="right">

### Atualizações

O Zoba procura uma versão nova uma vez por dia e mostra uma notificação com o download. Ele não instala nada sozinho. Instale os arquivos novos por cima dos antigos: sua senha, os celulares pareados e os widgets continuam lá.

Para desativar isso, abra **Configurações > Sobre e atualizações** no Zoba Remote, **Sobre e atualizações** no Zoba Host, ou o **Zoba PC**.

## É seguro?

- **Sua senha** nunca sai do computador. Ela é criptografada com uma chave do serviço do Windows, em um lugar que só a conta SYSTEM abre. Quem é administrador do computador consegue chegar até ela.
- **Cada pedido é assinado** por uma chave que não pode sair do celular. A chave da impressão digital só assina depois que você usa o dedo, e um pedido gravado não vale nada depois.
- **O celular e o computador se reconhecem** pelas chaves que trocaram com o código de pareamento. Tudo entre eles é criptografado.
- **O Zoba PC só escuta na rede local**, na porta 47820.
- **Nem o Zoba Host nem uma ponte conseguem desbloquear algo.** Eles repassam o que não conseguem ler. O projeto está em [host.md](host.md).
- **Perdeu o celular?** Remova-o no Zoba PC. O efeito é imediato.
- **Nada acontece às escondidas.** O Zoba PC mostra os últimos pedidos, e o Visualizador de Eventos os guarda como `ZobaPc`.
- **A busca por atualizações** abre a página da última versão no GitHub, como um navegador faria. Nada sobre você ou seus computadores é enviado.

Em casa, bloquear, suspender e desligar pedem só um toque, sem impressão digital. Ali você também pode desativar a impressão digital para desbloquear. Nesse caso, qualquer pessoa com seu celular desbloqueado na mão pode desbloquear o computador.

## Se algo der errado

- **O celular diz que o computador está desligado, mas ele está ligado:** os dois precisam estar na mesma rede, e não em uma rede de convidados.
- **Você mudou sua senha do Windows:** salve a nova no Zoba PC. O Zoba tenta uma senha errada só uma vez.
- **Você quer removê-lo:** desinstale o Zoba PC em **Configurações > Aplicativos**. A senha e os celulares pareados vão junto.
- **A própria tela de entrada está com problemas:** inicie o Windows no Modo de Segurança, entre com sua senha e exclua esta chave do Registro. Ela é a única ligação entre o Zoba e a tela de entrada. Para chegar ao Modo de Segurança, segure Shift enquanto clica em Reiniciar na tela de entrada e escolha **Solução de Problemas > Opções avançadas > Configurações de Inicialização**.

  ```text
  HKEY_LOCAL_MACHINE\SOFTWARE\Microsoft\Windows\CurrentVersion\Authentication\Credential Providers\{FDBBD106-9417-481A-BB45-92E84580FD81}
  ```

- **Qualquer outra coisa:** toque em **Relatar um problema** em um dos dois apps ou no Zoba PC. Um formulário abre aqui, já com a sua versão preenchida.

## Em que pé está

O Zoba é novo. O desbloqueio com impressão digital funciona em um celular de verdade e no Windows 11 com uma conta local. Ainda não confirmado em aparelhos reais: ligar o computador, suspendê-lo, o Zoba Host de fora de casa, o Windows 10 e as contas da Microsoft. Se você testar algum deles, uma issue contando como foi é bem-vinda.

O Zoba foi escrito em inglês e árabe. Nenhum falante nativo revisou ainda os outros dez idiomas, nem nos apps nem aqui, então correções também são bem-vindas.

## Compilar

**A parte do computador** precisa do SDK do .NET 10 e do Visual Studio Build Tools 2022 ou mais recente com C++. Isto roda todos os testes e deixa os instaladores em `pc\out`. Não instala nada.

```powershell
powershell -ExecutionPolicy Bypass -File pc\scripts\build.ps1
```

**A parte do celular** precisa do JDK 17 e do SDK do Android 37:

```powershell
cd android
.\gradlew :core:test :remote:assembleRelease :host:assembleRelease
```

Os APKs são assinados com a sua própria chave de depuração, então o Android não os instala por cima dos de Releases.

O GitHub faz tudo isso depois de cada push; em seguida instala o Zoba PC, testa e remove, e abre os dois apps em um emulador do Android. [build-test.yml](../.github/workflows/build-test.yml) diz como.

| Pasta | O que tem nela |
|---|---|
| `pc` | O serviço do Windows, a janela, a parte da tela de entrada e os instaladores. Mais em [pc/README.md](../pc/README.md) |
| `android/core` | O protocolo e o Wake-on-LAN, sem nenhum código do Android |
| `android/home` | O que os dois apps fazem na rede de casa |
| `android/remote` | Zoba Remote |
| `android/host` | Zoba Host |
| `relay` | Ponte da Cloudflare |
| `shared/wake-on-lan.txt` | As configurações de BIOS de cada fabricante de placas-mãe. Os dois lados leem este arquivo. Correções são bem-vindas |

### Adicionar um idioma

- **Os dois apps:** traduza `src/main/res/values/strings.xml` de `android/home`, `android/remote` e `android/host` em `values-xx/strings.xml`, em que `xx` é o código do idioma. Depois ele aparece sozinho nas configurações do celular.
- **Zoba PC:** traduza `pc/src/Zoba.Settings/Languages/en.xaml` em um `xx.xaml` ao lado dele, e adicione uma linha para ele no começo de `Texts.cs`.
- **Esta página:** traduza `README.md` em `docs/README.xx.md`, e adicione-o à lista de idiomas no começo de cada versão.

`.\gradlew lint` e os testes do Zoba PC avisam quando falta uma frase.

## Feito com

[.NET](https://github.com/dotnet/runtime) e [QRCoder](https://github.com/Shane32/QRCoder) (MIT), [Kotlin](https://kotlinlang.org), [Jetpack Compose](https://developer.android.com/compose) e [ZXing](https://github.com/zxing/zxing) (Apache 2.0), o leitor de códigos do Google e o [WiX Toolset](https://wixtoolset.org) (MS-RL).

Projetado por [Azab](https://github.com/Azab28).

## Licença

[MIT](../LICENSE). Você pode usar, modificar e compartilhar o Zoba, desde que a licença o acompanhe.
