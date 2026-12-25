package com.zoba.remote.unlock

import android.app.KeyguardManager
import android.content.Context
import android.os.SystemClock
import androidx.annotation.StringRes
import com.zoba.core.PcConversation
import com.zoba.core.PcState
import com.zoba.core.UnlockKey
import com.zoba.home.HomeNetwork
import com.zoba.home.NoHomeNetworkException
import com.zoba.home.WakeSender
import com.zoba.remote.Outcome
import com.zoba.remote.OutcomeException
import com.zoba.remote.R
import com.zoba.remote.data.Pc
import com.zoba.remote.data.PcLink
import com.zoba.remote.data.PcStore
import com.zoba.remote.host.HostRemote
import com.zoba.remote.net.PcConnector
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** What the app is busy with, in the person's words. */
enum class Step(@param:StringRes val text: Int) {
    SEARCHING(R.string.step_searching),
    WAKING(R.string.step_waking),
    CONNECTING(R.string.step_connecting),
    WAITING_FOR_PC(R.string.step_waiting_for_pc),
    WAITING_FOR_FINGER(R.string.step_waiting_for_finger),
    UNLOCKING(R.string.step_unlocking),
    DOWNLOADING_SCANNER(R.string.step_downloading_scanner),
    SCANNING(R.string.step_scanning),
    PAIRING(R.string.step_pairing),
    REACHING_HOST(R.string.step_reaching_host),
}

enum class PcStatus(@param:StringRes val text: Int) {
    LOCKED(R.string.pc_locked),
    OPEN(R.string.pc_open),
    OFFLINE(R.string.pc_offline),
}

/**
 * @property problem what stands in the way of the next unlock, when it is something the person can fix.
 * @property isAway whether the answer came through the host.
 */
class PcCheck(val status: PcStatus, val problem: Outcome? = null, val isAway: Boolean = false)

/** Everything this phone can do to one computer. The app and the widgets all go through here. */
class PcRemote(context: Context, private val id: String) {
    private val context = context.applicationContext
    private val store = PcStore(context)
    private val connector = PcConnector(context)
    private val wakeSender = WakeSender(context)
    private val fingerprint = Fingerprint(context)
    private val hosts = HostRemote(context)

    suspend fun wake(): Outcome = Outcome.of { sendWake() }

    suspend fun check(): PcCheck {
        var status = PcStatus.OFFLINE
        var isAway = false
        val problem = Outcome.failure {
            val link = link()
            // The app asks every few seconds while it is open, and that must not wake the computer.
            val state = talk(link, quietly = true) {
                isAway = it.isAway
                it.hello(link.phoneId)
            }
            status = if (state.locked) PcStatus.LOCKED else PcStatus.OPEN
            state.problem?.let { throw OutcomeException(Outcome.of(it)) }
        }
        // Being off is not a problem, that is what the wake button is for.
        return PcCheck(status, problem.takeIf { it != Outcome.UNREACHABLE && it != Outcome.CONNECTION_LOST }, isAway)
    }

    /** @param wakeFirst turns the computer on when it does not answer, and waits for its lock screen. */
    suspend fun unlock(wakeFirst: Boolean, onStep: (Step) -> Unit): Outcome =
        Outcome.of { unlockOnceLocked(link(), wakeFirst, onStep) }

    /** Forgets the pairing on this side. The computer keeps listing the phone until it is removed there. */
    fun unpair() {
        val pc = store.load(id) ?: return
        pc.link?.let { PhoneKeys(it.keyTag).delete() }
        store.save(pc.copy(link = null))
    }

    /** Forgets the computer altogether. */
    fun remove() {
        unpair()
        store.remove(id)
    }

    /** Asks for a finger first, so nobody else holding the phone can turn that off. Returns why it failed, or null. */
    suspend fun stopAskingForFinger(): Outcome? = Outcome.failure {
        fingerprint.ask(context.getString(R.string.finger_title_turn_off))
        store.save(pc().copy(useFinger = false))
    }

    private suspend fun unlockOnceLocked(link: PcLink, wakeFirst: Boolean, onStep: (Step) -> Unit): Outcome {
        val giveUpAt = SystemClock.elapsedRealtime() + WAKE_LIMIT_MS
        var woken = false
        var openSince: Long? = null
        onStep(Step.CONNECTING)
        while (true) {
            val outcome = try {
                talk(link) { conversation ->
                    val state = conversation.hello(link.phoneId)
                    if (state.locked) unlock(conversation, state, link, onStep) else Outcome.NOT_LOCKED
                }
            } catch (e: OutcomeException) {
                e.outcome
            }
            val now = SystemClock.elapsedRealtime()
            if (outcome == Outcome.UNREACHABLE && wakeFirst) {
                if (now > giveUpAt) return Outcome.DID_NOT_WAKE
                if (!woken) onStep(Step.WAKING)
                // Again on every round: a computer that is still on its way to sleep misses the first one.
                sendWake()
                woken = true
            } else if (outcome == Outcome.NOT_LOCKED && woken) {
                // Right after waking, the service answers a little before the lock screen is up.
                val since = openSince ?: now.also { openSince = it }
                if (now - since > LOCK_SCREEN_LIMIT_MS) return outcome
            } else {
                return outcome
            }
            delay(RETRY_MS)
            onStep(Step.WAITING_FOR_PC)
        }
    }

    private suspend fun unlock(conversation: PcConversation, state: PcState, link: PcLink, onStep: (Step) -> Unit): Outcome {
        state.problem?.let { return Outcome.of(it) }
        val pc = pc()
        val key = when {
            // From outside it always takes a finger, whatever was chosen for home. The computer insists on it too.
            link.hasFinger && (pc.useFinger || conversation.isAway) -> UnlockKey.FINGER
            conversation.isAway -> return Outcome.FINGER_NEEDED
            else -> UnlockKey.TAP
        }
        val signature = PhoneKeys(link.keyTag).signature(key)
        if (key == UnlockKey.FINGER) {
            onStep(Step.WAITING_FOR_FINGER)
            fingerprint.ask(context.getString(R.string.finger_title_unlock, pc.name), signature)
        } else if (context.getSystemService(KeyguardManager::class.java).isDeviceLocked) {
            return Outcome.PHONE_LOCKED
        }
        onStep(Step.UNLOCKING)
        signature.update(conversation.textToSign(link.phoneId, key, state.nonce))
        return Outcome.of(conversation.unlock(key, signature.sign()))
    }

    /** Nothing here can tell which Wi-Fi is the one at home. So with a host, both of them send it, and one is enough. */
    private suspend fun sendWake(): Outcome {
        val mac = pc().mac
        if (!hosts.isPaired) {
            wakeSender.send(mac)
            return Outcome.WAKE_SENT
        }
        val (here, there) = coroutineScope {
            val there = async { Outcome.failure { hosts.wake(mac) } }
            Outcome.failure { wakeSender.send(mac, waitMs = WAIT_WITH_HOST_MS) } to there.await()
        }
        return if (there == null) Outcome.WAKE_SENT
        else if (here == null) Outcome.WAKE_SENT_HERE
        else throw OutcomeException(if (here == Outcome.NO_HOME_NETWORK) there else here)
    }

    /** At home when the computer answers there, and otherwise through the host, if there is one. */
    private suspend fun <T> talk(link: PcLink, quietly: Boolean = false, block: suspend (PcConversation) -> T): T {
        val conversation = if (!hosts.isPaired) connector.open(link.host, link.port, link.pin, quietly) else try {
            // The search is enough here. Trying the old address as well would only hold up the way through the host.
            connector.open(link.host, link.port, link.pin, quietly = true, waitMs = WAIT_WITH_HOST_MS)
        } catch (_: NoHomeNetworkException) {
            hosts.open(link)
        } catch (atHome: OutcomeException) {
            try {
                hosts.open(link)
            } catch (e: OutcomeException) {
                // On a Wi-Fi with neither of them, the computer being off is the better guess.
                throw if (e.outcome == Outcome.HOST_UNREACHABLE) atHome else e
            }
        }
        return withContext(Dispatchers.IO) {
            conversation.use {
                if (!it.isAway && it.address != link.host) store.moved(id, it.address)
                block(it)
            }
        }
    }

    private fun pc(): Pc = store.load(id) ?: throw OutcomeException(Outcome.PAIR_AGAIN)

    private fun link(): PcLink = pc().link ?: throw OutcomeException(Outcome.PAIR_AGAIN)

    private companion object {
        /** Long enough for a computer that starts from off. */
        const val WAKE_LIMIT_MS = 120_000L
        const val LOCK_SCREEN_LIMIT_MS = 20_000L
        const val RETRY_MS = 1_000L

        /** With a host there is another way, so a missing Wi-Fi should not take the full wait. */
        const val WAIT_WITH_HOST_MS = HomeNetwork.FIND_MS / 4
    }
}
