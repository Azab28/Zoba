package com.zoba.core

import java.io.Closeable
import java.io.IOException
import java.net.Socket
import java.util.Timer
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Semaphore
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import kotlin.concurrent.schedule
import kotlin.concurrent.thread

/**
 * Listens for phones. They may come from anywhere, so nobody gets more than one of a few places, or
 * more than a moment, before proving to be a paired phone.
 *
 * @param tls holds the host's key.
 * @param port 0 takes any free one.
 * @param strangerMs how long a connection may last before that proof.
 * @throws IOException when another program has the port.
 */
class HostServer(private val tls: SSLContext, private val session: HostSession, port: Int, private val strangerMs: Long = 20_000) : Closeable {
    private val listener = tls.serverSocketFactory.createServerSocket(port)
    private val phones: MutableSet<Socket> = ConcurrentHashMap.newKeySet()
    private val places = Semaphore(MAX_CLIENTS)
    private val timer = Timer("zoba-host-timer", true)

    val port: Int get() = listener.localPort

    /** Returns after [close]. */
    fun run() {
        while (!listener.isClosed) {
            places.acquire()
            val phone = try {
                listener.accept()
            } catch (_: IOException) {
                places.release()
                // Either it is closed, or something is wrong that a moment may heal.
                Thread.sleep(RETRY_MS)
                continue
            }
            thread(isDaemon = true, name = "zoba-host-phone") {
                try {
                    serve(phone)
                } finally {
                    places.release()
                }
            }
        }
    }

    /** Serves someone who came over a relay instead of the port, by the same rules. Returns when that is over. */
    fun welcome(line: Socket) {
        if (!places.tryAcquire()) return line.close()
        try {
            serve((tls.socketFactory.createSocket(line, null, line.port, true) as SSLSocket).apply { useClientMode = false })
        } finally {
            places.release()
        }
    }

    private fun serve(phone: Socket) {
        phones += phone
        try {
            // Fails when the host was just closed, and that is right.
            val showOut = timer.schedule(strangerMs) { hangUp(phone) }
            phone.soTimeout = ANSWER_TIMEOUT_MS
            phone.tcpNoDelay = true
            session.serve(phone) { showOut.cancel() }
            showOut.cancel()
        } catch (_: Exception) {
            // Phones walk out of range, and anyone can send rubbish. Neither may stop the host.
        } finally {
            hangUp(phone)
            phones -= phone
        }
    }

    private fun hangUp(phone: Socket) = try {
        phone.close()
    } catch (_: IOException) {
        // It is gone already.
    }

    /** Ends every conversation too. */
    override fun close() {
        listener.close()
        timer.cancel()
        phones.forEach(::hangUp)
    }

    private companion object {
        const val MAX_CLIENTS = 16
        const val ANSWER_TIMEOUT_MS = 10_000
        const val RETRY_MS = 100L
    }
}
