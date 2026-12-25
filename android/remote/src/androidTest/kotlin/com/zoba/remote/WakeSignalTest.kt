package com.zoba.remote

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.zoba.core.MacAddress
import com.zoba.core.MagicPacket
import com.zoba.core.PhoneMessage
import com.zoba.core.WokenCard
import com.zoba.home.HomeNetwork
import com.zoba.home.PcFinder
import com.zoba.remote.data.PcStore
import com.zoba.remote.unlock.Pairing
import com.zoba.remote.unlock.PcRemote
import com.zoba.remote.unlock.PowerAction
import com.zoba.remote.unlock.Step
import java.io.Closeable
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.SocketException
import java.util.Base64
import kotlin.concurrent.thread
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Needs a device or emulator with Wi-Fi on. */
@RunWith(AndroidJUnit4::class)
class WakeSignalTest {
    private val context = contextWithNetwork()
    private val mac = MacAddress.parse("00:1A:2B:3C:4D:5E")!!

    @Test
    fun theComputerSaysThatItHeardTheSignal() = runBlocking(Dispatchers.IO) {
        val home = HomeNetwork.find(context)
        Ears(TEST_PORT, mac, "P", "cable").use {
            assertEquals(WokenCard.CABLE, PcFinder.signal(home, mac, TEST_PORT, "P"))
            assertNull("Somebody else heard it.", PcFinder.signal(home, mac, TEST_PORT, "Q"))
        }
        assertNull("Nobody is there.", PcFinder.signal(home, mac, TEST_PORT, "P"))
    }

    /**
     * Against pc/tests/Zoba.DevServer, with `code` as in PcRemoteTest. What an emulator shouts does not always leave it, so
     * the signal is heard here too, on behalf of the server. That comes back from its sleep by itself.
     */
    @Test
    fun putsTheComputerToSleepAndBringsItBack() {
        val code = InstrumentationRegistry.getArguments().getString("code")
        assumeTrue("No pairing code was given.", code != null)
        runBlocking(Dispatchers.Main) {
            Pairing(context).pair(Base64.getUrlDecoder().decode(code).decodeToString())
            val store = PcStore(context)
            val pc = store.load(store.shown!!)!!
            val link = pc.link!!
            val remote = PcRemote(context, pc.id)
            store.save(pc.copy(mac = mac))
            Ears(link.port, mac, link.pin, "other").use {
                assertEquals("There is no use in going on.", Outcome.SIGNAL_FOR_OTHER_CARD, remote.testWaking(PowerAction.SLEEP) {})
            }
            store.save(pc)
            Ears(link.port, pc.mac, link.pin, "cable").use {
                assertEquals(Outcome.SIGNAL_HEARD, remote.testSignal())
                val steps = mutableListOf<Step>()
                assertEquals(Outcome.CAME_BACK, remote.testWaking(PowerAction.SLEEP) { steps += it })
                assertEquals(listOf(Step.CONNECTING, Step.SLEEPING, Step.WAITING_FOR_SILENCE, Step.WAITING_FOR_PC), steps)
            }
        }
    }

    /** Answers the signal for [mac] as the computer [pin] does. */
    private class Ears(port: Int, mac: MacAddress, pin: String, card: String) : Closeable {
        private val socket = DatagramSocket(port)

        init {
            val answer = PhoneMessage("heard", "pc" to pin, "card" to card).encode()
            thread(isDaemon = true) {
                val packet = DatagramPacket(ByteArray(512), 512)
                try {
                    while (true) {
                        packet.length = 512
                        socket.receive(packet)
                        if (packet.data.copyOf(packet.length).contentEquals(MagicPacket.build(mac))) {
                            socket.send(DatagramPacket(answer, answer.size, packet.socketAddress))
                        }
                    }
                } catch (_: SocketException) {
                    // Closed.
                }
            }
        }

        override fun close() = socket.close()
    }

    private companion object {
        const val TEST_PORT = 40_010
    }
}
