package com.zoba.core

import java.net.Inet4Address
import java.net.InetAddress
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WakeOnLanTest {
    @Test
    fun parsesEveryCommonSpelling() {
        val expected = "00:1A:2B:3C:4D:5E"
        listOf("00:1A:2B:3C:4D:5E", "00-1a-2b-3c-4d-5e", "001a.2b3c.4d5e", " 001A2B3C4D5E ").forEach {
            assertEquals(it, expected, MacAddress.parse(it).toString())
        }
    }

    @Test
    fun rejectsWhatIsNotOneMachine() {
        listOf(
            "", "00:1A:2B:3C:4D", "00:1A:2B:3C:4D:5G", "00:1A:2B:3C:4D:5E:00", "001A2B3C4D5",
            "0:01A:2B:3C:4D:5E", "00:00:00:00:00:00", "FF:FF:FF:FF:FF:FF", "01:00:5E:00:00:01",
        ).forEach { assertNull(it, MacAddress.parse(it)) }
    }

    @Test
    fun buildsTheMagicPacket() {
        val mac = MacAddress.parse("00:1A:2B:3C:4D:5E")!!
        val packet = MagicPacket.build(mac)
        assertEquals(102, packet.size)
        assertArrayEquals(ByteArray(6) { -1 }, packet.copyOf(6))
        repeat(16) { n ->
            assertArrayEquals(mac.toByteArray(), packet.copyOfRange(6 + n * 6, 12 + n * 6))
        }
    }

    @Test
    fun findsTheSubnetBroadcast() {
        fun broadcast(ip: String, prefix: Int) =
            Ipv4Broadcast.of(InetAddress.getByName(ip) as Inet4Address, prefix).hostAddress
        assertEquals("192.168.1.255", broadcast("192.168.1.7", 24))
        assertEquals("192.168.3.255", broadcast("192.168.2.9", 23))
        assertEquals("10.0.2.31", broadcast("10.0.2.16", 28))
        assertEquals("255.255.255.255", broadcast("192.168.1.7", 0))
        assertEquals("192.168.1.7", broadcast("192.168.1.7", 32))
    }

    @Test
    fun knowsWhoElseMayBeOnTheNetwork() {
        fun neighbours(ip: String, prefix: Int) =
            Ipv4Broadcast.neighbours(InetAddress.getByName(ip) as Inet4Address, prefix).map { it.hostAddress }
        assertEquals((1..254).filter { it != 7 }.map { "192.168.1.$it" }, neighbours("192.168.1.7", 24))
        assertEquals(listOf("10.0.2.17", "10.0.2.19", "10.0.2.20", "10.0.2.21", "10.0.2.22"), neighbours("10.0.2.18", 29))
        // Nobody asks 65534 neighbours, only the nearest.
        assertEquals("172.16.9.1" to 253, neighbours("172.16.9.200", 16).let { it.first() to it.size })
        assertEquals(emptyList<String>(), neighbours("10.0.0.1", 32))
    }

    @Test
    fun readsTheAddressesPeopleType() {
        fun read(text: String) = HostAddress.parse(text, 47830)?.let { "${it.host} ${it.port}" }
        assertEquals("100.64.0.7 47830", read(" 100.64.0.7 "))
        assertEquals("home.example.com 5000", read("home.example.com:5000"))
        assertEquals("2001:db8::1 47830", read("2001:db8::1"))
        assertEquals("2001:db8::1 5000", read("[2001:db8::1]:5000"))
        for (bad in listOf("", "a b", "http://home.example.com", "home.example.com:", "home.example.com:99999", "[2001:db8::1", ":5000"))
            assertNull(bad, HostAddress.parse(bad, 47830))
    }
}
