# Zoba Host: turning on and unlocking the computer from outside

A computer that is off can only be woken by something on its own network. Zoba Host is that something: an
app for a second phone that stays at home, on its charger and on the home Wi-Fi.

```
 your phone                     second phone at home               the computer
 Zoba Remote  ── any network ──>  Zoba Host  ── home network ──>   Zoba PC
              Tailscale, another VPN,         magic packet, or the
              or a port on the router         connection passed on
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

The host's pairing code carries every address the host has at that moment: the home address, and the
address of a VPN such as Tailscale when it is on. Zoba Remote tries all of them at once and keeps the first
one that proves to be the host. The owner can type one more, for example a DDNS name with a port that the
router forwards to port 47830 of the host. So a new way in needs no new code, only an address that leads to the host.

Zoba Remote asks the home network first. It goes through the host when the computer does not answer there.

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
pair:  secret, name, key, old      -> paired: phone, name, at    | refused: why=code
hello: phone                       -> state: nonce               | refused: why=unpaired
then one of these, with sig over the host's key, the phone and the nonce:
ping:  sig                         -> done: name, at             | refused: why=signature
wake:  mac, sig                    -> done: name, at             | failed
open:  pc, port, last, sig         -> opened: name, at           | failed
```

After `opened` the connection belongs to the computer: a second TLS session runs inside the first. `at` is
the list of the host's addresses, so Zoba Remote learns about a VPN that was added later.

## Parts

| Part | What is in it |
|---|---|
| `android/core` | `HostCode`, `HostConversation` (the phone's half), `HostSession` (the host's half). No Android, so both halves are tested against each other |
| `android/home` | What both apps do on the home network: find it, wake a computer, look for computers. Also the colours |
| `android/host` | The app: service, key, paired phones, one screen |
| `android/remote` | `HostStore`, `HostRemote`, and the page in the settings |

## What the second phone needs

- Android 11 or newer, the charger, and the home Wi-Fi.
- To be left out of battery optimisation. The app asks for that.
- To be unlocked once after it restarts. Android starts no app before that, unless the phone has no screen lock.
