# Zoba relay

Joins your phone with the [Zoba Host](../docs/host.md) at home when neither can reach the other by itself. It needs no
VPN and no change in the router. It runs on your own free Cloudflare account, and it cannot read what it passes on.

## Make your own

[![Deploy to Cloudflare](https://deploy.workers.cloudflare.com/button)](https://deploy.workers.cloudflare.com/?url=https://github.com/Azab28/Zoba/tree/main/relay)

1. Press the button. Cloudflare asks you to sign in there and with GitHub, and copies this folder to your account.
2. Copy the address it shows at the end, such as `https://zoba-relay.yourname.workers.dev`.
3. In Zoba Host, open "Cloudflare relay", type that address and save it. It has to say "Connected".
4. At home, open Zoba Remote, then Settings and "Host phone". That is how your phone learns the new way.

Or from a computer with Node.js, in this folder:

```
npm install
npx wrangler login
npm run deploy
```

## Try a change

`npm start` runs it at `http://localhost:8787`. With that running, this sends all tests of the host through it:

```
cd ../android
ZOBA_RELAY=http://localhost:8787 ./gradlew :core:test --rerun
```

How it works is in [docs/host.md](../docs/host.md#the-relay).
