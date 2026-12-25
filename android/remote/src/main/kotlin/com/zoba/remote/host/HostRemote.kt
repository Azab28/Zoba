package com.zoba.remote.host

import android.content.Context
import android.util.Log
import com.zoba.core.HostAddress
import com.zoba.core.HostCode
import com.zoba.core.HostConversation
import com.zoba.core.HostFailedException
import com.zoba.core.HostInfo
import com.zoba.core.MacAddress
import com.zoba.core.PcConversation
import com.zoba.core.PcRefusedException
import com.zoba.core.UnlockKey
import com.zoba.home.deviceName
import com.zoba.remote.Outcome
import com.zoba.remote.OutcomeException
import com.zoba.remote.data.HostLink
import com.zoba.remote.data.HostStore
import com.zoba.remote.data.PcLink
import com.zoba.remote.unlock.PhoneKeys
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Everything this phone does through the host at home while it is somewhere else. docs/host.md has the whole picture. */
class HostRemote(context: Context) {
    private val context = context.applicationContext
    private val store = HostStore(context)

    val isPaired: Boolean get() = store.load() != null

    /** Pairs with the host that shows [code]. There is one host, so another one is replaced. */
    suspend fun pair(code: HostCode): Outcome {
        val old = store.load()
        val before = old?.takeIf { it.pin == code.pin }
        val tag = UUID.randomUUID().toString()
        val keys = PhoneKeys(tag)
        val link = try {
            // The tap key: the host cannot unlock anything, so it asks for no finger.
            val key = keys.create(UnlockKey.TAP)
            val paired = withContext(Dispatchers.IO) {
                refusals { reach(code.pin, code.addresses.map { HostAddress(it, code.port) }).use {
                    it.pair(code.secret, deviceName(context), key, before?.phoneId)
                } }
            }
            HostLink(
                paired.host.name.ifBlank { code.name }, code.pin, code.port, paired.phoneId, tag,
                paired.host.addresses.ifEmpty { code.addresses }, before?.typed.orEmpty(), old?.opens.orEmpty(),
            )
        } catch (e: Exception) {
            keys.delete()
            throw e
        }
        store.save(link)
        old?.let { PhoneKeys(it.keyTag).delete() }
        return Outcome.HOST_PAIRED
    }

    /** Forgets the host on this side. It keeps listing the phone until it is removed there. */
    fun remove() {
        store.load()?.let { PhoneKeys(it.keyTag).delete() }
        store.remove()
    }

    suspend fun check(): Outcome = Outcome.of {
        ask({ host, link, sign -> host.ping(link.phoneId, sign) }, HostConversation::close)
        Outcome.HOST_ANSWERS
    }

    /** @throws OutcomeException when the host cannot be reached or could not send the packet. */
    suspend fun wake(mac: MacAddress) = try {
        ask({ host, link, sign -> host.wake(link.phoneId, mac, sign) }, HostConversation::close)
    } catch (_: HostFailedException) {
        throw OutcomeException(Outcome.WAKE_FAILED)
    }

    /** @throws OutcomeException when the host cannot be reached, or cannot reach the computer. */
    suspend fun open(pc: PcLink): PcConversation = try {
        ask({ host, link, sign -> host.open(link.phoneId, pc.pin, pc.port, pc.host, sign) }) {
            // From here on, the other end of the line is the computer.
            PcConversation.start(it.socket, pc.pin, isAway = true)
        }
    } catch (_: HostFailedException) {
        throw OutcomeException(Outcome.UNREACHABLE)
    }

    /** Asks for one thing. When the host has done it, the connection belongs to [next]. */
    private suspend fun <T> ask(
        what: (HostConversation, HostLink, (ByteArray) -> ByteArray) -> HostInfo, next: (HostConversation) -> T,
    ): T =
        withContext(Dispatchers.IO) {
            val link = store.load() ?: throw OutcomeException(Outcome.HOST_PAIR_AGAIN)
            val host = reach(link.pin, link.everywhere)
            try {
                val info = refusals { what(host, link) { text -> sign(link, text) } }
                val now = link.copy(name = info.name.ifBlank { link.name }, addresses = info.addresses.ifEmpty { link.addresses })
                if (now != link) store.save(now)
                next(host)
            } catch (e: Exception) {
                host.close()
                throw e
            }
        }

    private fun sign(link: HostLink, text: ByteArray): ByteArray = try {
        PhoneKeys(link.keyTag).signature(UnlockKey.TAP).run { update(text); sign() }
    } catch (_: OutcomeException) {
        // The key is gone, for example after the phone was reset.
        throw OutcomeException(Outcome.HOST_PAIR_AGAIN)
    }

    /** Without this, a refusal by the host would read like one by the computer. */
    private inline fun <T> refusals(block: () -> T): T = try {
        block()
    } catch (e: PcRefusedException) {
        throw OutcomeException(if (e.why == "code") Outcome.CODE_EXPIRED else Outcome.HOST_PAIR_AGAIN)
    }

    /**
     * Tries every address at once and keeps the first one that proves to be the host. An address from
     * home means nothing on another network, and a VPN may be off, so most of them are expected to fail.
     */
    private suspend fun reach(pin: String, addresses: List<HostAddress>): HostConversation {
        val first = CompletableDeferred<HostConversation?>()
        val left = AtomicInteger(addresses.size)
        if (addresses.isEmpty()) first.complete(null)
        for (address in addresses) scope.launch {
            val host = try {
                HostConversation.start(Socket().apply { connect(InetSocketAddress(address.host, address.port), CONNECT_MS) }, pin)
            } catch (e: IOException) {
                Log.i(TAG, "No host at $address: $e")
                null
            }
            // Too late, or nobody waits any more.
            if (host != null && !first.complete(host)) host.close()
            if (left.decrementAndGet() == 0) first.complete(null)
        }
        return try {
            first.await() ?: throw OutcomeException(Outcome.HOST_UNREACHABLE)
        } finally {
            first.cancel()
        }
    }

    private companion object {
        const val TAG = "HostRemote"
        const val CONNECT_MS = 4_000

        /** Slow addresses go on failing here after a fast one has won. */
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
