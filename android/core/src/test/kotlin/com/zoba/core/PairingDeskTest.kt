package com.zoba.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PairingDeskTest {
    private var now = 0L
    private val desk = PairingDesk { now }

    @Test
    fun `a code works once`() {
        assertFalse(desk.redeem(""))
        val secret = desk.open()
        assertFalse(desk.redeem(secret + "A"))
        assertTrue(desk.redeem(secret))
        assertFalse(desk.redeem(secret))
    }

    @Test
    fun `a code works for a few minutes`() {
        val secret = desk.open()
        now = PairingDesk.LIFETIME_MS * 1_000_000 - 1
        val another = desk.open()
        assertNotEquals(secret, another)
        assertFalse(desk.redeem(secret))
        now += PairingDesk.LIFETIME_MS * 1_000_000
        assertFalse(desk.redeem(another))
    }

    @Test
    fun `a code that was closed does not work`() {
        val secret = desk.open()
        desk.close()
        assertFalse(desk.redeem(secret))
    }
}
