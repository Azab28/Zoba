package com.zoba.remote

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.zoba.core.MacAddress
import com.zoba.core.MagicPacket
import com.zoba.home.WakeSender
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetSocketAddress
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Needs a device or emulator with Wi-Fi on. */
@RunWith(AndroidJUnit4::class)
class WakeSenderTest {
    @Test
    fun putsTheMagicPacketOnTheNetwork() {
        val context = contextWithNetwork()
        val mac = MacAddress.parse("00:1A:2B:3C:4D:5E")!!

        // A phone hears its own broadcasts, so a listener here sees exactly what the PC would.
        DatagramSocket(null).use { listener ->
            listener.reuseAddress = true
            listener.soTimeout = 5_000
            listener.bind(InetSocketAddress(TEST_PORT))

            runBlocking { WakeSender(context).send(mac, ports = listOf(TEST_PORT)) }

            val received = DatagramPacket(ByteArray(512), 512)
            listener.receive(received)
            assertArrayEquals(MagicPacket.build(mac), received.data.copyOf(received.length))
        }
    }

    private companion object {
        const val TEST_PORT = 40_009
    }
}
