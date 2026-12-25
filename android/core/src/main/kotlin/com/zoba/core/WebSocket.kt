package com.zoba.core

import java.io.BufferedInputStream
import java.io.Closeable
import java.io.DataInputStream
import java.io.EOFException
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.Socket
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

/**
 * The client's half of a WebSocket (RFC 6455) on top of [line]. Android brings none, and the relay needs no more than
 * this: words of the relay itself, and one stream of bytes in each direction.
 *
 * @param authority the host, with its port when that is not the usual one.
 * @throws IOException when the other end is no WebSocket, or does not want this one.
 */
internal class WebSocket(private val line: Socket, authority: String, path: String, vararg headers: Pair<String, String>) : Closeable {
    private val input = DataInputStream(BufferedInputStream(line.getInputStream()))
    private val output = line.getOutputStream()
    private val random = SecureRandom()

    /** When anything came in for the last time, on the clock of [System.nanoTime]. */
    @Volatile
    var heardAt = System.nanoTime()
        private set

    init {
        val key = Base64.getEncoder().encodeToString(ByteArray(16).also(random::nextBytes))
        val fields = listOf(
            "Host" to authority, "Upgrade" to "websocket", "Connection" to "Upgrade",
            "Sec-WebSocket-Version" to "13", "Sec-WebSocket-Key" to key,
        ) + headers
        output.write(fields.joinToString("", "GET $path HTTP/1.1\r\n", "\r\n") { (name, value) -> "$name: $value\r\n" }.toByteArray())
        output.flush()

        val answer = generateSequence(::readLine).takeWhile(String::isNotEmpty).take(MAX_HEADERS).toList()
        val status = answer.firstOrNull()?.split(' ')?.getOrNull(1)
        if (status != "101") throw IOException("No WebSocket here: $status.")
        val proof = answer.firstOrNull { it.startsWith("Sec-WebSocket-Accept:", ignoreCase = true) }?.substringAfter(':')?.trim()
        val expected = MessageDigest.getInstance("SHA-1").digest("$key$MAGIC".toByteArray())
        if (proof != Base64.getEncoder().encodeToString(expected)) throw ProtocolException("Not a WebSocket.")
    }

    /** The next message, which is a word of the relay itself. */
    fun hear(): String = readData().decodeToString()

    /** For a line on which nothing may come for hours. */
    fun waitForever() {
        line.soTimeout = 0
    }

    /** The other end answers this by itself, and [heardAt] tells whether it did. */
    fun ping() = send(PING, ByteArray(0))

    override fun close() {
        try {
            send(CLOSE, ByteArray(0))
        } catch (_: IOException) {
            // It is gone already.
        }
        line.close()
    }

    /** The stream of bytes as a socket, because TLS only goes on top of one. */
    fun asSocket(): Socket = object : Socket() {
        override fun getInputStream(): InputStream = Bytes()
        override fun getOutputStream(): OutputStream = object : OutputStream() {
            override fun write(one: Int) = write(byteArrayOf(one.toByte()))
            override fun write(data: ByteArray, offset: Int, count: Int) {
                for (at in offset until offset + count step MAX_SENT) {
                    send(BINARY, data.copyOfRange(at, minOf(at + MAX_SENT, offset + count)))
                }
            }
        }
        override fun isConnected() = true
        override fun isClosed() = line.isClosed
        override fun getInetAddress(): InetAddress = line.inetAddress
        override fun getPort() = line.port
        override fun getSoTimeout() = line.soTimeout
        override fun setSoTimeout(timeout: Int) { line.soTimeout = timeout }
        override fun getTcpNoDelay() = line.tcpNoDelay
        override fun setTcpNoDelay(on: Boolean) { line.tcpNoDelay = on }
        override fun close() = this@WebSocket.close()
    }

    /** Where one message ends and the next begins does not matter here. */
    private inner class Bytes : InputStream() {
        private var data = ByteBuffer.allocate(0)

        override fun read(): Int {
            val one = ByteArray(1)
            return if (read(one) < 0) -1 else one[0].toInt() and 0xFF
        }

        override fun read(target: ByteArray, offset: Int, count: Int): Int {
            if (count == 0) return 0
            while (!data.hasRemaining()) {
                data = ByteBuffer.wrap(try { readData() } catch (_: EOFException) { return -1 })
            }
            return minOf(count, data.remaining()).also { data.get(target, offset, it) }
        }
    }

    /** Answers pings on the way. Throws an [EOFException] at the end. */
    private fun readData(): ByteArray {
        while (true) {
            val kind = input.readUnsignedByte() and 0x0F
            val length = when (val short = input.readUnsignedByte()) {
                in 0..125 -> short.toLong()
                126 -> input.readUnsignedShort().toLong()
                127 -> input.readLong()
                else -> throw ProtocolException("A server does not mask.")
            }
            if (length !in 0..MAX_HEARD) throw ProtocolException("Bad length $length.")
            val body = ByteArray(length.toInt()).also(input::readFully)
            heardAt = System.nanoTime()
            when (kind) {
                CONTINUATION, TEXT, BINARY -> return body
                PING -> send(PONG, body)
                PONG -> {}
                CLOSE -> throw EOFException("Closed.")
                else -> throw ProtocolException("Unknown message $kind.")
            }
        }
    }

    /** What a client sends has to be masked. That hides nothing: it only keeps old proxies from misreading it. */
    private fun send(kind: Int, body: ByteArray) {
        val mask = ByteArray(4).also(random::nextBytes)
        val frame = ByteBuffer.allocate(8 + body.size).put((0x80 or kind).toByte())
        if (body.size < 126) frame.put((0x80 or body.size).toByte()) else frame.put(0xFE.toByte()).putShort(body.size.toShort())
        frame.put(mask)
        for (i in body.indices) frame.put((body[i].toInt() xor mask[i and 3].toInt()).toByte())
        synchronized(output) {
            output.write(frame.array(), 0, frame.position())
            output.flush()
        }
    }

    /** Byte by byte, because what comes after the headers is no text. */
    private fun readLine(): String = buildString {
        while (true) {
            val next = input.readUnsignedByte().toChar()
            if (next == '\n') break
            if (length == MAX_LINE) throw ProtocolException("Not a WebSocket.")
            append(next)
        }
    }.removeSuffix("\r")

    private companion object {
        const val MAGIC = "258EAFA5-E914-47DA-95CA-C5AB0DC85B11"
        const val CONTINUATION = 0
        const val TEXT = 1
        const val BINARY = 2
        const val CLOSE = 8
        const val PING = 9
        const val PONG = 10
        const val MAX_HEADERS = 100
        const val MAX_LINE = 8 * 1024

        /** Fits into the shorter form of the length, which goes up to 65,535. */
        const val MAX_SENT = 32 * 1024
        const val MAX_HEARD = 1024 * 1024L
    }
}
