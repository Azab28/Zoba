package com.zoba.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SearchTest {
    private val mac = MacAddress.parse("00:1A:2B:3C:4D:5E")!!

    @Test
    fun `a computer with Zoba says who it is`() {
        assertEquals("zoba1 find\n", PcSearch.anyone.decodeToString())
        assertEquals("OFFICE" to mac, PcSearch.found("zoba1 here\npc=P\nname=OFFICE\nmac=001A2B3C4D5E\n".toByteArray()))
        // What an older version, a stranger, or a computer without a network card would say.
        for (text in listOf("zoba1 here\npc=P\n", "zoba1 find\nname=OFFICE\nmac=001A2B3C4D5E\n", "rubbish", "zoba1 here\nname=X\nmac=0\n"))
            assertNull(text, PcSearch.found(text.toByteArray()))
    }

    @Test
    fun `a computer that is on says that it heard the wake signal`() {
        fun heard(text: String) = PcSearch.heard(text.toByteArray(), "P")
        assertEquals(WokenCard.CABLE, heard("zoba1 heard\npc=P\ncard=cable\n"))
        assertEquals(WokenCard.WIFI, heard("zoba1 heard\npc=P\ncard=wifi\n"))
        assertEquals(WokenCard.OTHER, heard("zoba1 heard\npc=P\ncard=other\n"))
        // Everyone on the network hears it, so another computer may answer too.
        for (text in listOf("zoba1 heard\npc=Q\ncard=cable\n", "zoba1 here\npc=P\ncard=cable\n", "zoba1 heard\npc=P\ncard=new\n", "rubbish"))
            assertNull(text, heard(text))
    }

    @Test
    fun `reads the name and the network card from a Windows answer`() {
        val question = NameQuery.question
        assertEquals(50, question.size)
        assertEquals("CKAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA", question.copyOfRange(13, 45).decodeToString())

        // Three names, as Windows sends them: its workgroup (a group name), itself, and itself as a file server.
        val names = name("WORKGROUP", 0x00, 0x84) + name("OFFICE", 0x00, 0x04) + name("OFFICE", 0x20, 0x04)
        val answer = question.copyOf(12) + question.copyOfRange(12, 46) +
            byteArrayOf(0, 0x21, 0, 1, 0, 0, 0, 0, 0, (1 + names.size + 46).toByte(), 3) + names + mac.toByteArray() + ByteArray(40)
        assertEquals("OFFICE" to mac, NameQuery.read(answer))
        for (length in listOf(0, 12, 56, 57, 60, 57 + names.size, 57 + names.size + 5))
            assertNull("$length bytes", NameQuery.read(answer.copyOf(length)))
        // Samba has no network card to tell about.
        assertNull(NameQuery.read(answer.copyOf(57 + names.size) + ByteArray(46)))
    }

    private fun name(text: String, kind: Int, flags: Int) = text.padEnd(15).toByteArray() + byteArrayOf(kind.toByte(), flags.toByte(), 0)
}
