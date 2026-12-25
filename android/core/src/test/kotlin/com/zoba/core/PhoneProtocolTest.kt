package com.zoba.core

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneProtocolTest {
    private val pin = "VoI8udnvx-49yQXlJpafLAVWYcWuKj4NMIW3RDzkLEQ"

    // The same texts are checked in pc/tests/Zoba.Core.Tests/PhoneTests.cs. Change both or neither.
    @Test
    fun `messages match the computer's half`() {
        assertEquals(
            "zoba1 hello\nphone=a=b\nname=تلفون\n",
            PhoneMessage("hello", "phone" to "a=b", "name" to "تلفون").encode().decodeToString(),
        )
        assertEquals(
            "zoba1 unlock\npc=P\nphone=I\nkey=tap\npath=home\nnonce=N\n",
            PcConversation.signedText(PcRequest.UNLOCK, "P", "I", UnlockKey.TAP, "home", "N").decodeToString(),
        )
        assertEquals(
            "zoba1 off\npc=P\nphone=I\nkey=finger\npath=away\nnonce=N\n",
            PcConversation.signedText(PcRequest.SHUT_DOWN, "P", "I", UnlockKey.FINGER, "away", "N").decodeToString(),
        )
        assertEquals("unlock lock sleep off", PcRequest.entries.joinToString(" ") { it.word })
    }

    @Test
    fun `a message survives the trip`() {
        val sent = ByteArrayOutputStream().also { PhoneMessage("state", "lock" to "locked", "nonce" to "").write(it) }
        assertArrayEquals(byteArrayOf(31, 0, 0, 0), sent.toByteArray().copyOf(4))
        val read = PhoneMessage.read(ByteArrayInputStream(sent.toByteArray()))
        assertEquals("state", read.type)
        assertEquals("locked", read["lock"])
        assertEquals("", read["nonce"])
        assertEquals("", read["missing"])
    }

    @Test
    fun `malformed messages are turned down`() {
        val bad = listOf(
            "zoba1 hello\nphone=1\nphone=2\n", "zoba1 hello\nphone=1", "zoba1 hello\nphone\n",
            "zoba1 hello\nphone=1\r\n", "zoba2 hello\nphone=1\n", "",
        )
        for (text in bad) assertThrows(text, ProtocolException::class.java) { PhoneMessage.decode(text.toByteArray()) }
        assertThrows(ProtocolException::class.java) { PhoneMessage.decode(byteArrayOf(-1, -2)) }
        assertThrows(ProtocolException::class.java) {
            PhoneMessage.read(ByteArrayInputStream(byteArrayOf(0, 0, 0, 127)))
        }
        assertThrows(IllegalArgumentException::class.java) { PhoneMessage("pair", "name" to "a\nb").encode() }
    }

    @Test
    fun `reads the code from the computer's screen`() {
        val code = PairingCode.parse("ZOBA1?n=Demo%20%26%20PC&a=192.168.1.9&p=47820&m=001A2B3C4D5E&k=$pin&s=SECRET")
        val mac = MacAddress.parse("00:1A:2B:3C:4D:5E")!!
        assertEquals(PairingCode("Demo & PC", "192.168.1.9", 47820, mac, pin, "SECRET"), code)
    }

    @Test
    fun `ignores other codes`() {
        assertNull(PairingCode.parse("https://example.com"))
        assertNull(PairingCode.parse("ZOBA1?n=PC&a=192.168.1.9&p=47820&m=001A2B3C4D5E&k=short&s=SECRET"))
        assertNull(PairingCode.parse("ZOBA1?n=PC&a=example.com&p=47820&m=001A2B3C4D5E&k=$pin&s=SECRET"))
        assertNull(PairingCode.parse("ZOBA1?n=PC&a=192.168.1.9&p=99999&m=001A2B3C4D5E&k=$pin&s=SECRET"))
        assertNull(PairingCode.parse("ZOBA1?n=PC&a=192.168.1.9&p=47820&m=001A2B3C4D5E&k=$pin"))
    }

    @Test
    fun `only the right computer answers a search`() {
        assertTrue(PcSearch.isAnswer("zoba1 here\npc=$pin\n".toByteArray(), pin))
        assertFalse(PcSearch.isAnswer("zoba1 here\npc=other\n".toByteArray(), pin))
        assertFalse(PcSearch.isAnswer("rubbish".toByteArray(), pin))
    }
}
