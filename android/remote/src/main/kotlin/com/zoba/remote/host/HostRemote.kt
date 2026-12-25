package com.zoba.remote.host

import android.content.Context
import android.util.Log
import com.zoba.core.HostCode
import com.zoba.core.HostConversation
import com.zoba.core.HostFailedException
import com.zoba.core.HostInfo
import com.zoba.core.HostWay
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
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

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
        val ways = code.addresses.map { HostWay.own(it, port = code.port) }
        val keys = PhoneKeys(tag)
        val link = try {
            // The tap key: the host cannot unlock anything, so it asks for no finger.
            val key = keys.create(UnlockKey.TAP)
            val paired = withContext(Dispatchers.IO) {
                refusals { reach(code.pin, ways).use {
                    it.pair(code.secret, deviceName(context), key, before?.phoneId)
                } }
            }
            HostLink(
                paired.host.name.ifBlank { code.name }, code.pin, code.port, paired.phoneId, tag,
                paired.host.ways.ifEmpty { ways }, before?.typed.orEmpty(), old?.opens.orEmpty(),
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

    /** Which ways lead to the host from where this phone is now. */
    suspend fun answering(): Set<HostWay> {
        val link = store.load() ?: return emptySet()
        val good = ConcurrentHashMap.newKeySet<HostWay>()
        val tries = link.everyWay.map { way ->
            scope.launch {
                connect(way, link.pin)?.let {
                    good += way
                    it.close()
                }
            }
        }
        withTimeoutOrNull(TRY_MS) { tries.joinAll() }
        return good.toSet()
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
            val host = reach(link.pin, link.everyWay)
            try {
                val info = refusals { what(host, link) { text -> sign(link, text) } }
                val now = link.copy(name = info.name.ifBlank { link.name }, ways = info.ways.ifEmpty { link.ways })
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
     * Goes every way at once and keeps the first one that proves to lead to the host. An address from
     * home means nothing on another network, and a VPN may be off, so most of them are expected to fail.
     */
    private suspend fun reach(pin: String, ways: List<HostWay>): HostConversation {
        val first = CompletableDeferred<HostConversation?>()
        val left = AtomicInteger(ways.size)
        if (ways.isEmpty()) first.complete(null)
        for (way in ways) scope.launch {
            val host = connect(way, pin)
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

    private fun connect(way: HostWay, pin: String): HostConversation? = try {
        HostConversation.start(way.connect(CONNECT_MS), pin)
    } catch (e: IOException) {
        Log.i(TAG, "No host by way of ${way.shown}: $e")
        null
    }

    private companion object {
        const val TAG = "HostRemote"
        const val CONNECT_MS = 4_000
        const val TRY_MS = 8_000L

        /** Slow addresses go on failing here after a fast one has won. */
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
