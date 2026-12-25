package com.zoba.core

import java.io.IOException
import java.net.Socket
import java.security.GeneralSecurityException
import java.security.KeyFactory
import java.security.PublicKey
import java.security.SecureRandom
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import kotlin.concurrent.thread

/** What the phone that is the host does for [HostSession]. */
interface HostHome {
    val pin: String
    val name: String

    /** Every way to this phone at the moment. */
    val everyWay: List<HostWay>

    /** True once for the secret of the code on the screen. */
    fun redeem(secret: String): Boolean

    /**
     * Returns the id the phone gets.
     *
     * @param old the id of the phone it replaces, or empty.
     */
    fun addPhone(name: String, key: PublicKey, old: String): String

    /** Null when no such phone is paired. */
    fun phoneKey(id: String): PublicKey?

    /** Returns whether the packet left. [phone] is the id of who asked. */
    fun wake(phone: String, mac: MacAddress): Boolean

    /**
     * A connection to the computer with the key [pc], or null when it does not answer on the home network.
     *
     * @param last an IPv4 address where it was seen before, or empty.
     */
    fun connect(phone: String, pc: String, port: Int, last: String): Socket?
}

/** The host's half of a conversation. HostConversation is the phone's half, and docs/host.md describes both. */
class HostSession(private val home: HostHome) {

    /**
     * Serves one encrypted connection until it ends.
     *
     * @param onKnown runs when the other end has proved that it is a paired phone.
     */
    fun serve(phone: Socket, onKnown: () -> Unit) {
        val first = PhoneMessage.read(phone.getInputStream())
        when (first.type) {
            "pair" -> pair(first).write(phone.getOutputStream())
            "hello" -> greet(phone, first["phone"], onKnown)
            else -> throw ProtocolException("Unexpected message.")
        }
    }

    private fun pair(request: PhoneMessage): PhoneMessage {
        if (!home.redeem(request["secret"])) return refused("code")
        val key = try {
            KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(decode(request["key"])))
        } catch (e: GeneralSecurityException) {
            throw ProtocolException("Bad key: $e")
        }
        return about("paired", "phone" to home.addPhone(request["name"].take(MAX_NAME), key, request["old"]))
    }

    private fun greet(phone: Socket, id: String, onKnown: () -> Unit) {
        val output = phone.getOutputStream()
        val key = home.phoneKey(id) ?: return refused("unpaired").write(output)
        val nonce = base64(ByteArray(32).also(SecureRandom()::nextBytes))
        PhoneMessage("state", "nonce" to nonce).write(output)

        val request = PhoneMessage.read(phone.getInputStream())
        if (!isSigned(request, id, key, nonce)) return refused("signature").write(output)
        onKnown()
        when (request.type) {
            "ping" -> about("done").write(output)
            "wake" -> {
                val mac = MacAddress.parse(request["mac"]) ?: throw ProtocolException("Bad network address.")
                (if (home.wake(id, mac)) about("done") else PhoneMessage("failed")).write(output)
            }
            "open" -> {
                val port = request["port"].toIntOrNull()?.takeIf { it in 1..65535 } ?: throw ProtocolException("Bad port.")
                val last = request["last"].takeIf(CodeFields::isIpv4).orEmpty()
                val pc = home.connect(id, request["pc"], port, last) ?: return PhoneMessage("failed").write(output)
                pc.use {
                    about("opened").write(output)
                    passOn(phone, pc) { home.phoneKey(id) != null }
                }
            }
            else -> throw ProtocolException("Unexpected message.")
        }
    }

    private fun isSigned(request: PhoneMessage, id: String, key: PublicKey, nonce: String): Boolean = try {
        Signature.getInstance("SHA256withECDSA").run {
            initVerify(key)
            update(HostConversation.signedText(home.pin, id, nonce))
            verify(decode(request["sig"]))
        }
    } catch (_: GeneralSecurityException) {
        false
    }

    /**
     * What passes here is encrypted for the computer, or for the phone. The host cannot read it.
     *
     * @param isAllowed false as soon as the owner removes the phone. Then nothing more passes.
     */
    private fun passOn(phone: Socket, pc: Socket, isAllowed: () -> Boolean) {
        phone.soTimeout = QUIET_LIMIT_MS
        pc.soTimeout = QUIET_LIMIT_MS
        val back = thread(isDaemon = true, name = "zoba-host-back") { copy(pc, phone, isAllowed) }
        copy(phone, pc, isAllowed)
        back.join()
    }

    /** When one direction ends, so does the other: neither half makes sense alone. */
    private fun copy(from: Socket, to: Socket, isAllowed: () -> Boolean) {
        try {
            val input = from.getInputStream()
            val output = to.getOutputStream()
            val some = ByteArray(8 * 1024)
            while (true) {
                val count = input.read(some)
                if (count < 0 || !isAllowed()) break
                output.write(some, 0, count)
            }
        } catch (_: IOException) {
            // Someone hung up, or said nothing for too long.
        } finally {
            from.close()
            to.close()
        }
    }

    private fun about(type: String, vararg fields: Pair<String, String>): PhoneMessage {
        val ways = home.everyWay
        return PhoneMessage(
            type, *fields, "name" to home.name.filterNot(Char::isISOControl), "ways" to ways.joinToString(","),
            // All that a phone with a version before 0.7.0 understands.
            "at" to ways.map { it.place.substringBeforeLast(':') }.filter(CodeFields::isIpv4).joinToString(","),
        )
    }

    private fun refused(why: String) = PhoneMessage("refused", "why" to why)

    private fun decode(text: String): ByteArray = try {
        Base64.getUrlDecoder().decode(text)
    } catch (_: IllegalArgumentException) {
        throw ProtocolException("Bad base64.")
    }

    private companion object {
        const val MAX_NAME = 60

        /** The computer gives an unlock 40 seconds, and a finger 60. */
        const val QUIET_LIMIT_MS = 90_000
    }
}
