package com.zoba.core

import java.io.Closeable
import java.io.IOException
import java.net.Socket
import javax.net.ssl.SSLSocket

/** The host did understand, but the computer is not there or the packet could not be sent. */
class HostFailedException : IOException("The host could not do it.")

/** What the host says about itself in every answer, because there may be a new way to it since the last time. */
class HostInfo(val name: String, val ways: List<HostWay>)

class HostPaired(val phoneId: String, val host: HostInfo)

/**
 * The phone's half of one encrypted connection to the host at home. HostSession is the other half, and
 * docs/host.md describes both. A connection is good for one request. All calls block.
 *
 * @property socket after [open] this is a line to the computer.
 */
class HostConversation private constructor(val socket: SSLSocket, private val pin: String) : Closeable {

    /**
     * Hands over this phone's public key and returns the id it gets.
     *
     * @param old the id from an earlier pairing with this host. The new one takes its place.
     */
    fun pair(secret: String, phoneName: String, key: ByteArray, old: String? = null): HostPaired {
        val answer = socket.ask(
            PhoneMessage(
                "pair", "secret" to secret, "name" to phoneName.filterNot(Char::isISOControl), "key" to base64(key), "old" to old.orEmpty(),
            ),
        )
        if (answer.type != "paired" || answer["phone"].isEmpty()) throw ProtocolException("Expected a phone id.")
        return HostPaired(answer["phone"], info(answer))
    }

    /** Only asks whether the host is there and still knows this phone. */
    fun ping(phoneId: String, sign: (ByteArray) -> ByteArray): HostInfo = request("ping", "done", phoneId, sign)

    fun wake(phoneId: String, mac: MacAddress, sign: (ByteArray) -> ByteArray): HostInfo =
        request("wake", "done", phoneId, sign, "mac" to mac.toString())

    /** Has the host connect to the computer with the key [pc]. [last] is where that was seen before. */
    fun open(phoneId: String, pc: String, port: Int, last: String, sign: (ByteArray) -> ByteArray): HostInfo =
        request("open", "opened", phoneId, sign, "pc" to pc, "port" to port.toString(), "last" to last)

    override fun close() = socket.close()

    private fun request(
        what: String, expected: String, phoneId: String, sign: (ByteArray) -> ByteArray, vararg fields: Pair<String, String>,
    ): HostInfo {
        val state = socket.ask(PhoneMessage("hello", "phone" to phoneId))
        if (state.type != "state") throw ProtocolException("Expected state and got ${state.type}.")
        val signature = base64(sign(signedText(pin, phoneId, state["nonce"])))
        val answer = socket.ask(PhoneMessage(what, *fields, "sig" to signature))
        if (answer.type == "failed") throw HostFailedException()
        if (answer.type != expected) throw ProtocolException("Expected $expected and got ${answer.type}.")
        return info(answer)
    }

    private fun info(answer: PhoneMessage) = HostInfo(
        answer["name"],
        // A host with a version before 0.7.0 only has addresses.
        answer["ways"].split(',').mapNotNull { HostWay.parse(it) }
            .ifEmpty { answer["at"].split(',').filter(CodeFields::isIpv4).map { HostWay.own(it) } },
    )

    companion object {
        /** The host looks for the computer before it answers. */
        private const val ANSWER_TIMEOUT_MS = 10_000

        /** Starts talking over [connected], which is closed if this is not the right host. */
        fun start(connected: Socket, pin: String): HostConversation =
            HostConversation(pinnedTls(connected, pin, ANSWER_TIMEOUT_MS), pin)

        /** The number in it is new each time, so a signature is worth nothing in another conversation. */
        fun signedText(pin: String, phoneId: String, nonce: String): ByteArray =
            "zoba1 host\nhost=$pin\nphone=$phoneId\nnonce=$nonce\n".toByteArray()
    }
}
