package com.zoba.core

import java.io.Closeable
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Timer
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory
import kotlin.concurrent.schedule
import kotlin.concurrent.thread

/**
 * Where a relay is: a small program that joins two phones which cannot reach each other. It is in relay/, with what
 * the paths below mean.
 */
data class Relay(val host: String, val port: Int, val isSecure: Boolean) {
    private val authority = if (port == usualPort(isSecure)) host else "$host:$port"

    override fun toString() = (if (isSecure) "https://" else "http://") + authority

    /** A line to the host that has [room] there. */
    internal fun call(room: String, connectMs: Int): Socket {
        val web = open("/phone/$room", connectMs)
        try {
            if (web.hear() != "ready") throw ProtocolException("Expected the host.")
        } catch (e: IOException) {
            web.close()
            throw e
        }
        return web.asSocket()
    }

    internal fun open(path: String, connectMs: Int, vararg headers: Pair<String, String>): WebSocket {
        var line = Socket()
        try {
            line.connect(InetSocketAddress(host, port), connectMs)
            line.soTimeout = ANSWER_TIMEOUT_MS
            line.tcpNoDelay = true
            if (isSecure) {
                line = (SSLSocketFactory.getDefault() as SSLSocketFactory).createSocket(line, host, port, true).also {
                    // Without this, a certificate for any other name would do.
                    (it as SSLSocket).sslParameters = it.sslParameters.apply { endpointIdentificationAlgorithm = "HTTPS" }
                }
            }
            return WebSocket(line, authority, path, *headers)
        } catch (e: IOException) {
            line.close()
            throw e
        }
    }

    companion object {
        private const val ANSWER_TIMEOUT_MS = 10_000
        private val TYPED = Regex("(?:(https?)://)?([a-z0-9-]+(?:\\.[a-z0-9-]+)+)(?::([0-9]{1,5}))?/?", RegexOption.IGNORE_CASE)

        /** Null for something that cannot be the address of a relay. Without http or https in front, it is https. */
        fun parse(text: String): Relay? {
            val (scheme, host, port) = TYPED.matchEntire(text.trim())?.destructured ?: return null
            val isSecure = !scheme.equals("http", ignoreCase = true)
            val number = if (port.isEmpty()) usualPort(isSecure) else port.toInt()
            return Relay(host.lowercase(), number, isSecure).takeIf { number in 1..65535 }
        }

        /** For a [RelayLine]. */
        fun newSecret(): String = base64(ByteArray(32).also(SecureRandom()::nextBytes))

        /** What phones ask a relay for. Whoever knows it cannot find out the secret, and so cannot take the host's place. */
        fun roomOf(secret: String): String = base64(MessageDigest.getInstance("SHA-256").digest(secret.toByteArray()))

        private fun usualPort(isSecure: Boolean) = if (isSecure) 443 else 80
    }
}

/**
 * The host's line to a relay. It stays open, and begins anew whenever it breaks.
 *
 * @param secret from [Relay.newSecret]. Whoever has it is the host.
 * @param welcome serves one phone and returns when that is over. See [HostServer.welcome].
 * @param onChange hears whether the line is up.
 */
class RelayLine(
    private val relay: Relay, secret: String, private val welcome: (Socket) -> Unit, private val onChange: (Boolean) -> Unit,
) : Closeable {
    private val proof = "Authorization" to "Bearer $secret"
    private val closing = CountDownLatch(1)

    @Volatile
    private var line: WebSocket? = null

    /** Returns after [close]. */
    fun run() {
        val timer = Timer("zoba-relay-timer", true)
        timer.schedule(PING_MS, PING_MS) { keepAlive() }
        var waitMs = FIRST_WAIT_MS
        while (closing.count > 0) {
            try {
                relay.open("/host", CONNECT_MS, proof).use {
                    line = it
                    it.waitForever()
                    onChange(true)
                    waitMs = FIRST_WAIT_MS
                    while (closing.count > 0) answer(it.hear())
                }
            } catch (_: IOException) {
                // No internet, a wrong address, or Cloudflare put the relay on another machine.
            }
            onChange(false)
            closing.await(waitMs, TimeUnit.MILLISECONDS)
            waitMs = minOf(waitMs * 2, LAST_WAIT_MS)
        }
        timer.cancel()
    }

    override fun close() {
        closing.countDown()
        line?.close()
    }

    /** Each phone gets a line of its own. */
    private fun answer(phone: String) {
        if (!PHONE.matches(phone)) throw ProtocolException("Not a phone.")
        thread(isDaemon = true, name = "zoba-relay-phone") {
            try {
                welcome(relay.open("/host/$phone", CONNECT_MS, proof).asSocket())
            } catch (_: IOException) {
                // The phone did not wait.
            }
        }
    }

    /** Routers forget a line that nothing passes over, and a line that is dead says nothing about it. */
    private fun keepAlive() {
        val now = line ?: return
        try {
            if (System.nanoTime() - now.heardAt > SILENCE_LIMIT_NS) now.close() else now.ping()
        } catch (_: IOException) {
            now.close()
        }
    }

    private companion object {
        const val CONNECT_MS = 5_000
        const val FIRST_WAIT_MS = 1_000L
        const val LAST_WAIT_MS = 60_000L

        const val PING_MS = 40_000L

        /** Two pings without an answer. */
        const val SILENCE_LIMIT_NS = 100_000_000_000L
        val PHONE = Regex("[\\w-]{1,64}")
    }
}
