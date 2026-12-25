# Zoba Host: turning on and unlocking the computer from outside

A computer that is off can only be woken by something on its own network. Zoba Host is that something: an
app for a second phone that stays at home, on its charger and on the home Wi-Fi.

```
 your phone                     second phone at home               the computer
 Zoba Remote  ── any network ──>  Zoba Host  ── home network ──>   Zoba PC
              one of four ways,               magic packet, or the
              see below                       connection passed on
```

## What it does

Two things, and only for phones that were paired with it:

- **Wake:** it broadcasts the Wake-on-LAN packet at home.
- **Open:** it looks for one computer by its key, connects to it, and passes the bytes on in both directions.

What it passes on is the same encrypted conversation that Zoba Remote has with the computer at home. The
host cannot read it, change it or start one: the computer proves itself with the key from its own pairing
code, and every request needs a signature that only the owner's phone can make. **A stolen host cannot unlock
anything.**

## How the phones find each other

There are four ways in from outside. The owner sets up at least one of them in Zoba Host:

| Way | What stands in between | What it needs |
|---|---|---|
| **Direct** | Nobody | A router with a public address of its own, that forwards TCP port 47830 to the host. A name from DuckDNS, because that address changes: the host tells DuckDNS every 10 minutes, and whenever it gets on the Wi-Fi |
| **Cloudflare relay** | A small program on the owner's own free Cloudflare account | Only the account. It works behind every router and every provider |
| **Tailscale** | Tailscale | The app and the same account on both phones |
| **Another VPN** | That VPN | Any that leads to the home network, such as WireGuard on the router |

The host names all of its ways in every answer, so Zoba Remote learns about a new one the next time the two phones
talk, for example at home. It tries all of them at once and keeps the first one that proves to be the host. The owner
can type one more address into Zoba Remote.

Zoba Remote asks the home network first. It goes through the host when the computer does not answer there.

### The relay

A phone on mobile data and a phone behind a router can both call out, but neither can call the other. So both call the
relay, and it joins them. The program is `relay/src/index.js`, one Durable Object for each host.

```
 Zoba Host    ── /host, stays open ────────────>  relay
 Zoba Remote  ── /phone/<room> ────────────────>  relay  ── "<id>" ──>  Zoba Host
 Zoba Host    ── /host/<id> ───────────────────>  relay  ── "ready" ─>  Zoba Remote
 Zoba Remote  <══ TLS, made by the two phones ══════════════════════>   Zoba Host
```

- The host has a random secret and shows it to the relay. The **room** is the SHA-256 of that secret. Phones learn only
  the room, so they find the host, but none of them can take its place.
- The relay sees who calls, when and how much. It cannot read or change anything: inside its lines runs the same TLS as
  on every other way, and Zoba Remote accepts one public key only.
- While nobody calls, it sleeps, and that costs nothing. The host pings it every 40 seconds, which does not wake it.
  Cloudflare's free plan has 100,000 requests a day. A connection takes about three.
- The apps also accept an `http://` address, for a relay on a machine of one's own. What passes is encrypted all the
  same, but somebody who listens there could take the host's place, and then the phone finds nobody.

## Rules

| Rule | Where it is kept |
|---|---|
| From outside, unlocking, sleep and shutting down always need a fingerprint, even when the app does not ask for one at home. Locking does not, because it only makes the computer safer | Zoba Remote signs `path=away` with the finger key; Zoba PC refuses that path with the other key for everything but locking, and writes down that an unlock came from outside |
| Only paired phones can use the host | One code, valid once and for 3 minutes. Later, each connection signs a new random number with a key from the phone's Keystore |
| Nobody can pretend to be the host | TLS, and Zoba Remote accepts one public key only |
| The host is no way into the rest of the network | It connects only to a computer that answers to its key on the home network |
| A stranger gets no more than a moment | 16 connections at most, and 20 seconds to prove who you are |
| A phone that is removed is out at once | Its open connection passes nothing more |

## Messages

The same frames as between the phone and the computer (`PhoneMessage`), inside TLS. One request for each connection.

```
pair:  secret, name, key, old      -> paired: phone, name, ways, at | refused: why=code
hello: phone                       -> state: nonce               | refused: why=unpaired
then one of these, with sig over the host's key, the phone and the nonce:
ping:  sig                         -> done: name, ways, at       | refused: why=signature
wake:  mac, sig                    -> done: name, ways, at       | failed
open:  pc, port, last, sig         -> opened: name, ways, at     | failed
```

After `opened` the connection belongs to the computer: a second TLS session runs inside the first. `ways` is every way
to the host, each as `kind place`, for example `home 192.168.1.30:47830,direct myhome.duckdns.org:47830`. `at` has only
the addresses, for a Zoba Remote older than 0.7.0.

## Parts

| Part | What is in it |
|---|---|
| `android/core` | `HostCode`, `HostConversation` (the phone's half), `HostSession` (the host's half), `HostWay`, and `Relay` with a small `WebSocket`. No Android, so both halves are tested against each other, directly and through a relay |
| `android/home` | What both apps do on the home network: find it, wake a computer, look for computers. Also the colours |
| `android/host` | The app: service, key, paired phones, the ways in from outside |
| `android/remote` | `HostStore`, `HostRemote`, and the page in the settings |
| `relay` | The relay, for Cloudflare Workers |

## What the second phone needs

- Android 11 or newer, the charger, and the home Wi-Fi.
- To be left out of battery optimisation. The app asks for that.
- To be unlocked once after it restarts. Android starts no app before that, unless the phone has no screen lock.
