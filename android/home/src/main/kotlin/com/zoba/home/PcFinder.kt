package com.zoba.home

import android.util.Log
import com.zoba.core.Ipv4Broadcast
import com.zoba.core.MacAddress
import com.zoba.core.NameQuery
import com.zoba.core.PcSearch
import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay

/** @property hasZoba whether this phone could be paired with it. */
data class FoundPc(val name: String, val mac: MacAddress, val address: String, val hasZoba: Boolean)

/** Looks for computers on the home network. All calls block, except [findAll]. */
object PcFinder {
    private const val TAG = "PcFinder"
    private const val CONNECT_MS = 2_000
    private const val ANSWER_MS = 700
    private const val TRIES = 2
    private const val MAX_ANSWERS = 5
    private const val SWEEP_ANSWER_MS = 1_200L
    private const val NEIGHBOURS_AT_ONCE = 32

    /** Where the computer with the key [pin] is now, or null when it does not answer. [last] is where it was. */
    fun find(home: HomeNetwork, last: InetAddress, port: Int, pin: String): InetAddress? = try {
        home.socket().use { socket ->
            socket.soTimeout = ANSWER_MS
            val question = PcSearch.question(pin)
            repeat(TRIES) {
                for (target in setOf(last, home.broadcast)) socket.send(DatagramPacket(question, question.size, target, port))
                firstAnswer(socket, pin)?.let { return it }
            }
            null
        }
    } catch (e: IOException) {
        Log.i(TAG, "Could not search: $e")
        null
    }

    fun connect(home: HomeNetwork, address: InetAddress, port: Int): Socket {
        val socket = home.network.socketFactory.createSocket()
        try {
            socket.connect(InetSocketAddress(address, port), CONNECT_MS)
        } catch (e: IOException) {
            socket.close()
            throw e
        }
        return socket
    }

    /**
     * Every computer that answers, those with Zoba first. Windows itself answers too when its network
     * discovery is on. Each neighbour is asked by itself, because some routers keep broadcasts from the
     * wireless side away from the wired one.
     */
    suspend fun findAll(home: HomeNetwork, port: Int = PcSearch.PORT): List<FoundPc> = coroutineScope {
        // A question to an address that nobody has waits in the socket for seconds, and a full socket
        // keeps the others waiting. So a few neighbours share one socket.
        (listOf(listOf(home.broadcast)) + home.neighbours.chunked(NEIGHBOURS_AT_ONCE))
            .mapIndexed { index, some ->
                async(Dispatchers.IO) {
                    // All in the same moment, and the Wi-Fi drops some.
                    delay(index * 20L)
                    ask(home, some, port)
                }
            }
            .awaitAll().flatten()
            // A computer with Zoba gives both answers. Its own is the better one.
            .sortedWith(compareBy({ !it.hasZoba }, { it.name.lowercase() })).distinctBy { it.mac }
    }

    private fun ask(home: HomeNetwork, some: List<InetAddress>, port: Int): List<FoundPc> = home.socket().use { socket ->
        val found = mutableListOf<FoundPc>()
        repeat(TRIES) {
            for (neighbour in some) {
                socket.trySend(PcSearch.anyone, neighbour, port)
                socket.trySend(NameQuery.question, neighbour, NameQuery.PORT)
            }
            val end = System.nanoTime() + SWEEP_ANSWER_MS * 1_000_000
            while (true) {
                val left = (end - System.nanoTime()) / 1_000_000
                if (left <= 0) break
                val answer = receive(socket, left.toInt()) ?: break
                read(answer, port)?.let(found::add)
            }
        }
        found
    }

    private fun read(answer: DatagramPacket, port: Int): FoundPc? {
        val data = answer.data.copyOf(answer.length)
        val hasZoba = answer.port == port
        val (name, mac) = (if (hasZoba) PcSearch.found(data) else NameQuery.read(data)) ?: return null
        return FoundPc(name, mac, answer.address.hostAddress.orEmpty(), hasZoba)
    }

    /** One neighbour that cannot be reached says nothing about the others. */
    private fun DatagramSocket.trySend(data: ByteArray, target: InetAddress, port: Int) = try {
        send(DatagramPacket(data, data.size, target, port))
    } catch (e: IOException) {
        Log.d(TAG, "Not sent to $target: $e")
    }

    private fun firstAnswer(socket: DatagramSocket, pin: String): InetAddress? {
        // Only the one computer should answer. More than a few answers is someone making noise.
        repeat(MAX_ANSWERS) {
            val answer = receive(socket, ANSWER_MS) ?: return null
            if (PcSearch.isAnswer(answer.data.copyOf(answer.length), pin)) return answer.address
        }
        return null
    }

    private fun receive(socket: DatagramSocket, waitMs: Int): DatagramPacket? {
        val answer = DatagramPacket(ByteArray(1024), 1024)
        socket.soTimeout = waitMs
        return try {
            socket.receive(answer)
            answer
        } catch (_: SocketTimeoutException) {
            null
        }
    }

    private fun HomeNetwork.socket() = DatagramSocket().also {
        try {
            it.broadcast = true
            network.bindSocket(it)
        } catch (e: IOException) {
            it.close()
            throw e
        }
    }
}
