package com.zoba.core

import java.security.MessageDigest
import java.security.SecureRandom

/**
 * The secret in the code on the screen. It works once, and only for a few minutes.
 *
 * It is too long to guess, so wrong tries need no limit.
 *
 * @param now a clock in nanoseconds that never goes back.
 */
class PairingDesk(private val now: () -> Long) {
    private var secret: String? = null
    private var opened = 0L

    /** Starts over with a new secret. An older code stops working. */
    @Synchronized
    fun open(): String = base64(ByteArray(16).also(SecureRandom()::nextBytes)).also {
        secret = it
        opened = now()
    }

    @Synchronized
    fun close() {
        secret = null
    }

    /** True once for the right secret. */
    @Synchronized
    fun redeem(offered: String): Boolean {
        val right = secret ?: return false
        if (now() - opened >= LIFETIME_MS * 1_000_000) return false
        return MessageDigest.isEqual(right.toByteArray(), offered.toByteArray()).also { if (it) secret = null }
    }

    companion object {
        const val LIFETIME_MS = 3 * 60_000L
    }
}
