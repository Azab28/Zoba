package com.zoba.core

import java.io.Closeable
import java.net.Socket
import javax.net.ssl.SSLSocket

/** Which of the phone's two keys signed a request. */
enum class UnlockKey(val word: String) {
    /** Works only right after a fingerprint. */
    FINGER("finger"),
    TAP("tap"),
}

enum class UnlockOutcome(val word: String) {
    UNLOCKED("unlocked"),
    NOT_LOCKED("not-locked"),
    NO_PASSWORD("no-password"),
    PASSWORD_REFUSED("password-refused"),
    WINDOWS_REFUSED("windows-refused"),
    TIMED_OUT("timed-out"),
}

/**
 * @property problem why an unlock would fail right now, or null when it would work.
 * @property nonce has to be part of the signature, and is good for one unlock in this conversation.
 */
class PcState(val locked: Boolean, val problem: UnlockOutcome?, val nonce: String)

/**
 * One encrypted connection to the computer whose key matches the pairing code. All calls block.
 *
 * @property isAway whether it goes through the host. Then only the finger key unlocks.
 */
class PcConversation private constructor(private val socket: SSLSocket, private val pin: String, val isAway: Boolean) : Closeable {
    private var path = HOME_PATH

    /** Where the computer answered, to try first the next time. */
    val address: String get() = socket.inetAddress.hostAddress

    /**
     * Hands over the public keys and returns the id this phone gets.
     *
     * @param oldPhoneId the id from an earlier pairing with the same computer, which this one replaces.
     */
    fun pair(secret: String, phoneName: String, tapKey: ByteArray, fingerKey: ByteArray?, oldPhoneId: String?): String =
        ask(
            PhoneMessage(
                "pair",
                "secret" to secret,
                "name" to phoneName.filterNot(Char::isISOControl),
                "tap" to base64(tapKey),
                "finger" to (fingerKey?.let(::base64) ?: ""),
                "old" to oldPhoneId.orEmpty(),
            ),
            "paired",
        )["phone"].ifEmpty { throw ProtocolException("No phone id.") }

    fun hello(phoneId: String): PcState {
        val state = ask(PhoneMessage("hello", "phone" to phoneId), "state")
        // A computer with a version before 0.4.0 does not know the way in from outside, so it hears the only one it knows.
        path = if (isAway && state["away"].isNotEmpty()) AWAY_PATH else HOME_PATH
        return PcState(
            locked = state["lock"] == "locked",
            problem = UnlockOutcome.entries.firstOrNull { it.word == state["ready"] },
            nonce = state["nonce"],
        )
    }

    /** What has to be signed to unlock after [hello] gave [nonce]. */
    fun textToSign(phoneId: String, key: UnlockKey, nonce: String): ByteArray = signedText(pin, phoneId, key, path, nonce)

    fun unlock(key: UnlockKey, signature: ByteArray): UnlockOutcome {
        socket.soTimeout = UNLOCK_TIMEOUT_MS
        val request = PhoneMessage("unlock", "key" to key.word, "path" to path, "sig" to base64(signature))
        val word = ask(request, "result")["outcome"]
        return UnlockOutcome.entries.firstOrNull { it.word == word } ?: throw ProtocolException("Unknown outcome $word.")
    }

    override fun close() = socket.close()

    private fun ask(question: PhoneMessage, expected: String): PhoneMessage = socket.ask(question).also {
        if (it.type != expected) throw ProtocolException("Expected $expected and got ${it.type}.")
    }

    companion object {
        private const val HOME_PATH = "home"
        private const val AWAY_PATH = "away"
        private const val ANSWER_TIMEOUT_MS = 10_000
        /** The computer itself gives up after 40 seconds. */
        private const val UNLOCK_TIMEOUT_MS = 45_000

        /** Starts talking over [connected], which is closed if this is not the right computer. */
        fun start(connected: Socket, pin: String, isAway: Boolean = false): PcConversation =
            PcConversation(pinnedTls(connected, pin, ANSWER_TIMEOUT_MS), pin, isAway)

        /** Must stay the same as PhoneSession.SignedText in pc/src/Zoba.Core. */
        fun signedText(pin: String, phoneId: String, key: UnlockKey, path: String, nonce: String): ByteArray =
            "zoba1 unlock\npc=$pin\nphone=$phoneId\nkey=${key.word}\npath=$path\nnonce=$nonce\n".toByteArray()
    }
}
