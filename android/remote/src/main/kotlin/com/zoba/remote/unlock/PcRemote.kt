package com.zoba.remote.unlock

import android.app.KeyguardManager
import android.content.Context
import android.os.SystemClock
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.zoba.core.PcConversation
import com.zoba.core.PcRequest
import com.zoba.core.PcState
import com.zoba.core.UnlockKey
import com.zoba.core.WokenCard
import com.zoba.home.HomeNetwork
import com.zoba.home.NoHomeNetworkException
import com.zoba.home.PcFinder
import com.zoba.home.WakeSender
import com.zoba.remote.Outcome
import com.zoba.remote.OutcomeException
import com.zoba.remote.R
import com.zoba.remote.data.Pc
import com.zoba.remote.data.PcLink
import com.zoba.remote.data.PcStore
import com.zoba.remote.host.HostRemote
import com.zoba.remote.net.PcConnector
import java.net.InetAddress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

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
    LOCKING(R.string.step_locking),
    SLEEPING(R.string.step_sleeping),
    SHUTTING_DOWN(R.string.step_shutting_down),
    TESTING_SIGNAL(R.string.step_testing_signal),
    WAITING_FOR_SILENCE(R.string.step_waiting_for_silence),
}

/**
 * What a computer that is on can be told, besides unlocking.
 *
 * @property question on the fingerprint sheet, when it takes one.
 */
enum class PowerAction(
    val request: PcRequest, @param:StringRes val title: Int, @param:DrawableRes val symbol: Int, @param:StringRes val question: Int,
    val step: Step, val done: Outcome,
) {
    LOCK(PcRequest.LOCK, R.string.lock, R.drawable.ic_lock, R.string.lock, Step.LOCKING, Outcome.LOCKED),
    SLEEP(PcRequest.SLEEP, R.string.sleep, R.drawable.ic_sleep, R.string.sleep_question, Step.SLEEPING, Outcome.ASLEEP),
    SHUT_DOWN(
        PcRequest.SHUT_DOWN, R.string.shut_down, R.drawable.ic_power, R.string.shut_down_question, Step.SHUTTING_DOWN, Outcome.SHUT_DOWN,
    ),
}

enum class PcStatus(@param:StringRes val text: Int) {
    LOCKED(R.string.pc_locked),
    OPEN(R.string.pc_open),
    OFFLINE(R.string.pc_offline),
}

/**
 * @property problem what stands in the way of the next unlock, when it is something the person can fix.
 * @property isAway whether the answer came through the host.
 * @property can what else the computer does. Nothing when its Zoba is from before 0.6.0.
 */
data class PcCheck(
    val status: PcStatus, val problem: Outcome? = null, val isAway: Boolean = false, val can: Set<PcRequest> = emptySet(),
)

/** Everything this phone can do to one computer. The app and the widgets all go through here. */
class PcRemote(context: Context, private val id: String) {
    private val context = context.applicationContext
    private val store = PcStore(context)
    private val connector = PcConnector(context)
    private val wakeSender = WakeSender(context)
    private val fingerprint = Fingerprint(context)
    private val hosts = HostRemote(context)

    /** Whether the last conversation went through the host. */
    var isAway = false
        private set

    suspend fun wake(): Outcome = Outcome.of { sendWake() }

    suspend fun check(): PcCheck {
        var status = PcStatus.OFFLINE
        var can = emptySet<PcRequest>()
        val problem = Outcome.failure {
            val link = link()
            // The app asks every few seconds while it is open, and that must not wake the computer.
            val state = talk(link, quietly = true) { it.hello(link.phoneId) }
            status = if (state.locked) PcStatus.LOCKED else PcStatus.OPEN
            can = state.can
            state.problem?.let { throw OutcomeException(Outcome.of(it)) }
        }
        // Being off is not a problem, that is what the wake button is for.
        return PcCheck(status, problem.takeIf { it != Outcome.UNREACHABLE && it != Outcome.CONNECTION_LOST }, isAway, can)
    }

    /** @param wakeFirst turns the computer on when it does not answer, and waits for its lock screen. */
    suspend fun unlock(wakeFirst: Boolean, onStep: (Step) -> Unit): Outcome =
        Outcome.of { unlockOnceLocked(link(), wakeFirst, onStep) }

    /** Locks the computer, puts it to sleep or shuts it down. */
    suspend fun tell(action: PowerAction, onStep: (Step) -> Unit): Outcome = Outcome.of {
        val link = link()
        onStep(Step.CONNECTING)
        talk(link) { conversation ->
            val state = conversation.hello(link.phoneId)
            if (state.can.isEmpty()) return@talk Outcome.UPDATE_PC
            val (key, signature) = sign(action.request, context.getString(action.question, pc().name), conversation, state, link, onStep)
            onStep(action.step)
            if (conversation.tell(action.request, key, signature)) action.done else Outcome.WINDOWS_DID_NOT
        }
    }

    /** Sends the wake signal while the computer is on, because then it can say whether it gets there. Works at home only. */
    suspend fun testSignal(): Outcome = Outcome.of { signal(HomeNetwork.find(context), link()) }

    /**
     * Puts the computer to sleep or shuts it down, and sees whether the signal brings it back. When it does not,
     * the network is not the reason, because the signal has been tested before.
     */
    suspend fun testWaking(off: PowerAction, onStep: (Step) -> Unit): Outcome = Outcome.of {
        val link = link()
        val home = HomeNetwork.find(context)
        signal(home, link).let { if (it != Outcome.SIGNAL_HEARD && it != Outcome.SIGNAL_OVER_WIFI) return@of it }
        tell(off, onStep).let { if (it != off.done) return@of it }

        onStep(Step.WAITING_FOR_SILENCE)
        var giveUpAt = SystemClock.elapsedRealtime() + SILENCE_LIMIT_MS
        var silent = 0
        while (silent < SILENT_CHECKS) {
            if (SystemClock.elapsedRealtime() > giveUpAt) return@of Outcome.STAYS_ON
            silent = if (answers(home, link)) 0 else silent + 1
            delay(RETRY_MS)
        }
        // Its services stop a while before the computer does.
        delay(if (off == PowerAction.SLEEP) UNTIL_ASLEEP_MS else UNTIL_OFF_MS)

        onStep(Step.WAITING_FOR_PC)
        giveUpAt = SystemClock.elapsedRealtime() + WAKE_LIMIT_MS
        while (SystemClock.elapsedRealtime() < giveUpAt) {
            sendWake()
            if (answers(home, link)) return@of Outcome.CAME_BACK
            delay(RETRY_MS)
        }
        Outcome.DID_NOT_COME_BACK
    }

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
        val title = context.getString(R.string.finger_title_unlock, pc().name)
        val (key, signature) = sign(PcRequest.UNLOCK, title, conversation, state, link, onStep)
        onStep(Step.UNLOCKING)
        return Outcome.of(conversation.unlock(key, signature))
    }

    /** Signs a request, after a fingerprint where it takes one. [title] says on the sheet what the finger is for. */
    private suspend fun sign(
        request: PcRequest, title: String, conversation: PcConversation, state: PcState, link: PcLink, onStep: (Step) -> Unit,
    ): Pair<UnlockKey, ByteArray> {
        // From outside it always takes a finger, whatever was chosen for home. Only locking does not, because that
        // makes the computer safer. The computer insists on all of this too.
        val isFromOutside = conversation.isAway && request != PcRequest.LOCK
        val key = when {
            link.hasFinger && (isFromOutside || request == PcRequest.UNLOCK && pc().useFinger) -> UnlockKey.FINGER
            isFromOutside -> throw OutcomeException(Outcome.FINGER_NEEDED)
            else -> UnlockKey.TAP
        }
        if (!isPhoneUnlocked()) throw OutcomeException(Outcome.PHONE_LOCKED)
        val signature = PhoneKeys(link.keyTag).signature(key)
        if (key == UnlockKey.FINGER) {
            onStep(Step.WAITING_FOR_FINGER)
            fingerprint.ask(title, signature)
        }
        signature.update(conversation.textToSign(request, link.phoneId, key, state.nonce))
        return key to signature.sign()
    }

    /** The button in the quick settings also works on the lock screen, and right after the PIN the phone still says that it is locked. */
    private suspend fun isPhoneUnlocked(): Boolean {
        val keyguard = context.getSystemService(KeyguardManager::class.java)
        return withTimeoutOrNull(PHONE_UNLOCK_LIMIT_MS) { while (keyguard.isDeviceLocked) delay(100) } != null
    }

    private suspend fun signal(home: HomeNetwork, link: PcLink): Outcome {
        val conversation = connector.open(link.host, link.port, link.pin)
        val mac = pc().mac
        return withContext(Dispatchers.IO) {
            if (!conversation.use { it.hello(link.phoneId).hears }) return@withContext Outcome.UPDATE_PC
            when (PcFinder.signal(home, mac, link.port, link.pin)) {
                WokenCard.CABLE -> Outcome.SIGNAL_HEARD
                WokenCard.WIFI -> Outcome.SIGNAL_OVER_WIFI
                WokenCard.OTHER -> Outcome.SIGNAL_FOR_OTHER_CARD
                null -> Outcome.SIGNAL_LOST
            }
        }
    }

    /** Only asks, and never connects: Windows may wake up for that by itself, and it would look like the signal did it. */
    private suspend fun answers(home: HomeNetwork, link: PcLink): Boolean = withContext(Dispatchers.IO) {
        PcFinder.find(home, InetAddress.getByName(link.host), link.port, link.pin) != null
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
        isAway = conversation.isAway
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
        const val PHONE_UNLOCK_LIMIT_MS = 3_000L

        /** Programs may take a while to close, and a check that nobody answers takes a second and a half. */
        const val SILENCE_LIMIT_MS = 90_000L
        const val SILENT_CHECKS = 3
        const val UNTIL_ASLEEP_MS = 10_000L
        const val UNTIL_OFF_MS = 20_000L

        /** With a host there is another way, so a missing Wi-Fi should not take the full wait. */
        const val WAIT_WITH_HOST_MS = HomeNetwork.FIND_MS / 4
    }
}
