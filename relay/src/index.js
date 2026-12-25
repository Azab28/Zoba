// Zoba relay: joins a phone that is somewhere else with the phone that stays at home, when neither can reach the other
// by itself. docs/host.md has the whole picture.
//
//   GET /host          Authorization: Bearer <secret>    the host. Stays open, and hears the id of every phone that comes
//   GET /host/<id>     Authorization: Bearer <secret>    the host again, with a line for that one phone
//   GET /phone/<room>                                    a phone. Hears "ready", and from then on the host
//
// All three are WebSockets. A room is the SHA-256 of a secret that only the host knows: a phone finds the host with it,
// and nobody can take the host's place. What passes here is TLS from one phone to the other, so the relay cannot read it.
import { DurableObject } from "cloudflare:workers";

const MAX_PHONES = 16;

export default {
  async fetch(request, env) {
    const [, end, name] = new URL(request.url).pathname.split("/");
    if (!end) return say(200, "This is a Zoba relay, and it works. Type its address into Zoba Host.");
    const room = end === "host" ? await roomOf(request) : end === "phone" ? name : undefined;
    if (!/^[\w-]{43}$/.test(room)) return say(404, "There is nothing here.");
    if (request.headers.get("Upgrade")?.toLowerCase() !== "websocket") return say(426, "This is only for the Zoba apps.");
    return env.ROOMS.getByName(room).fetch(request);
  },
};

/** Where one host and its phones meet. It sleeps while they are silent, and that costs nothing. */
export class Room extends DurableObject {
  fetch(request) {
    const [, end, id] = new URL(request.url).pathname.split("/");
    const { 0: theirs, 1: ours } = new WebSocketPair();
    if (end === "phone") {
      const host = this.#find("host");
      if (!host) return say(503, "The host is not connected.");
      if (this.ctx.getWebSockets("phone").length >= MAX_PHONES) return say(429, "Too many phones at once.");
      const phone = crypto.randomUUID();
      this.#accept(ours, ["phone", phone], `for ${phone}`);
      host.send(phone);
    } else if (id) {
      const phone = this.#find(id);
      if (!phone) return say(404, "That phone is gone.");
      this.#accept(ours, [`for ${id}`], id);
      phone.send("ready");
    } else {
      // The host is back on another network, and its old line may not know yet that it is dead.
      for (const old of this.ctx.getWebSockets("host")) old.close(1000, "Replaced.");
      this.#accept(ours, ["host"], null);
    }
    return new Response(null, { status: 101, webSocket: theirs });
  }

  webSocketMessage(from, message) {
    this.#other(from)?.send(message);
  }

  webSocketClose(from) {
    this.#other(from)?.close(1000, "The other end hung up.");
  }

  webSocketError(from) {
    this.webSocketClose(from);
  }

  /** @param other the tag of the line at the other end. It is kept with this one while the room sleeps. */
  #accept(socket, tags, other) {
    this.ctx.acceptWebSocket(socket, tags);
    socket.serializeAttachment(other);
  }

  #other(socket) {
    const tag = socket.deserializeAttachment();
    return tag ? this.#find(tag) : undefined;
  }

  #find(tag) {
    return this.ctx.getWebSockets(tag).find((socket) => socket.readyState === WebSocket.OPEN);
  }
}

async function roomOf(request) {
  const secret = /^Bearer ([\w-]{43})$/.exec(request.headers.get("Authorization") ?? "")?.[1];
  if (!secret) return undefined;
  const hash = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(secret));
  return new Uint8Array(hash).toBase64({ alphabet: "base64url", omitPadding: true });
}

function say(status, text) {
  return new Response(`${text}\n`, { status });
}
