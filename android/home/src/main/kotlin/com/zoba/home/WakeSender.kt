package com.zoba.home

import android.content.Context
import android.util.Log
import com.zoba.core.MacAddress
import com.zoba.core.MagicPacket
import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** No packet left the phone. */
class WakeFailedException : IOException("The magic packet was not sent.")

/** Broadcasts the magic packet on the home network. */
class WakeSender(context: Context) {
    private val context = context.applicationContext

    /**
     * Returning only means the packet left the phone. Wake-on-LAN has no reply, so nothing here can
     * tell whether the computer woke up.
     *
     * @throws NoHomeNetworkException when there is no network to send it on.
     * @throws WakeFailedException when no packet left.
     */
    suspend fun send(mac: MacAddress, ports: List<Int> = WAKE_PORTS, waitMs: Long = HomeNetwork.FIND_MS) {
        val home = HomeNetwork.find(context, waitMs)
        withContext(Dispatchers.IO) { broadcast(home, MagicPacket.build(mac), ports) }
    }

    private suspend fun broadcast(home: HomeNetwork, payload: ByteArray, ports: List<Int>) {
        // The global address covers odd subnet masks.
        val targets = setOf(home.broadcast, InetAddress.getByName("255.255.255.255"))
        var delivered = 0
        try {
            DatagramSocket().use { socket ->
                socket.broadcast = true
                home.network.bindSocket(socket)
                repeat(ROUNDS) { round ->
                    if (round > 0) delay(ROUND_GAP_MS)
                    for (target in targets) for (port in ports) {
                        try {
                            socket.send(DatagramPacket(payload, payload.size, target, port))
                            delivered++
                        } catch (e: IOException) {
                            Log.w(TAG, "Packet to $target:$port was not sent", e)
                        }
                    }
                }
            }
        } catch (e: IOException) {
            Log.w(TAG, "Could not open a socket on the home network", e)
        }
        if (delivered == 0) throw WakeFailedException()
    }

    private companion object {
        const val TAG = "WakeSender"
        val WAKE_PORTS = listOf(9, 7)
        const val ROUNDS = 3
        const val ROUND_GAP_MS = 150L
    }
}
