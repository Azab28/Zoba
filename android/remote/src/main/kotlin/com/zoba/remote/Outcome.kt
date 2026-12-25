package com.zoba.remote

import android.util.Log
import androidx.annotation.StringRes
import com.zoba.core.PcRefusedException
import com.zoba.core.UnlockOutcome
import com.zoba.home.NoHomeNetworkException
import com.zoba.home.WakeFailedException
import java.io.IOException
import java.security.GeneralSecurityException

/** How something the person asked for ended, and what to tell them. */
enum class Outcome(@param:StringRes val text: Int, val isGood: Boolean = false) {
    WAKE_SENT(R.string.outcome_wake_sent, isGood = true),
    /** Only on this Wi-Fi, because the host did not answer. */
    WAKE_SENT_HERE(R.string.outcome_wake_sent_here, isGood = true),
    WAKE_FAILED(R.string.outcome_wake_failed),
    DID_NOT_WAKE(R.string.outcome_did_not_wake),

    UNLOCKED(R.string.outcome_unlocked, isGood = true),
    NOT_LOCKED(R.string.outcome_not_locked, isGood = true),
    NO_PASSWORD(R.string.outcome_no_password),
    PASSWORD_REFUSED(R.string.outcome_password_refused),
    WINDOWS_REFUSED(R.string.outcome_windows_refused),
    TIMED_OUT(R.string.outcome_timed_out),

    LOCKED(R.string.outcome_locked, isGood = true),
    ASLEEP(R.string.outcome_asleep, isGood = true),
    SHUT_DOWN(R.string.outcome_shut_down, isGood = true),
    WINDOWS_DID_NOT(R.string.outcome_windows_did_not),
    /** The Zoba on the computer is from before 0.6.0. */
    UPDATE_PC(R.string.outcome_update_pc),

    SIGNAL_HEARD(R.string.outcome_signal_heard, isGood = true),
    SIGNAL_OVER_WIFI(R.string.outcome_signal_over_wifi),
    SIGNAL_FOR_OTHER_CARD(R.string.outcome_signal_other_card),
    SIGNAL_LOST(R.string.outcome_signal_lost),
    STAYS_ON(R.string.outcome_stays_on),
    CAME_BACK(R.string.outcome_came_back, isGood = true),
    DID_NOT_COME_BACK(R.string.outcome_did_not_come_back),

    PAIRED(R.string.outcome_paired, isGood = true),
    PAIRED_WITHOUT_FINGER(R.string.outcome_paired_without_finger, isGood = true),
    NOT_A_CODE(R.string.outcome_not_a_code),
    SCANNER_FAILED(R.string.outcome_scanner_failed),
    SCANNER_NOT_DOWNLOADED(R.string.outcome_scanner_not_downloaded),
    CODE_EXPIRED(R.string.outcome_code_expired),
    /** The computer does not know this phone, or the phone lost its keys. */
    PAIR_AGAIN(R.string.outcome_pair_again),
    FINGERS_CHANGED(R.string.outcome_fingers_changed),

    HOST_PAIRED(R.string.outcome_host_paired, isGood = true),
    HOST_ANSWERS(R.string.outcome_host_answers, isGood = true),
    HOST_UNREACHABLE(R.string.outcome_host_unreachable),
    /** The host does not know this phone any more, or the phone lost its key. */
    HOST_PAIR_AGAIN(R.string.outcome_host_pair_again),
    /** From outside, a tap is not enough. */
    FINGER_NEEDED(R.string.outcome_finger_needed),

    FOUND(R.string.outcome_found, isGood = true),
    NOTHING_FOUND(R.string.outcome_nothing_found),

    CANCELLED(R.string.outcome_cancelled),
    FINGER_LOCKED_OUT(R.string.outcome_finger_locked_out),
    FINGER_FAILED(R.string.outcome_finger_failed),
    PHONE_LOCKED(R.string.outcome_phone_locked),
    KEYS_FAILED(R.string.outcome_keys_failed),

    NO_PERMISSION(R.string.outcome_no_permission),
    NO_HOME_NETWORK(R.string.outcome_no_home_network),
    UNREACHABLE(R.string.outcome_unreachable),
    CONNECTION_LOST(R.string.outcome_connection_lost);

    val needsPairing: Boolean get() = this == PAIR_AGAIN || this == FINGERS_CHANGED || this == KEYS_FAILED

    companion object {
        private const val TAG = "Zoba"

        /** Runs [block] and returns why it failed, or null when it did not. */
        suspend fun failure(block: suspend () -> Unit): Outcome? = try {
            block()
            null
        } catch (e: OutcomeException) {
            e.outcome
        } catch (e: PcRefusedException) {
            if (e.why == "code") CODE_EXPIRED else PAIR_AGAIN
        } catch (e: NoHomeNetworkException) {
            if (e.needsPermission) NO_PERMISSION else NO_HOME_NETWORK
        } catch (_: WakeFailedException) {
            WAKE_FAILED
        } catch (e: IOException) {
            Log.w(TAG, "The conversation with the computer broke off", e)
            CONNECTION_LOST
        } catch (e: GeneralSecurityException) {
            Log.w(TAG, "The Keystore failed", e)
            KEYS_FAILED
        }

        suspend fun of(block: suspend () -> Outcome): Outcome {
            var outcome: Outcome? = null
            return failure { outcome = block() } ?: outcome!!
        }

        fun of(answer: UnlockOutcome): Outcome = when (answer) {
            UnlockOutcome.UNLOCKED -> UNLOCKED
            UnlockOutcome.NOT_LOCKED -> NOT_LOCKED
            UnlockOutcome.NO_PASSWORD -> NO_PASSWORD
            UnlockOutcome.PASSWORD_REFUSED -> PASSWORD_REFUSED
            UnlockOutcome.WINDOWS_REFUSED -> WINDOWS_REFUSED
            UnlockOutcome.TIMED_OUT -> TIMED_OUT
        }
    }
}

/** Ends whatever is running with [outcome]. */
class OutcomeException(val outcome: Outcome) : Exception(outcome.name)
