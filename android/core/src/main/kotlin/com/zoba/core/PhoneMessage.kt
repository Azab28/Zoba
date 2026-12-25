package com.zoba.core

import java.io.DataInputStream
import java.io.EOFException
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.CharacterCodingException

/** The computer sent something this app does not understand. */
class ProtocolException(message: String) : IOException(message)

/**
 * What the phone and the computer say to each other: a first line "zoba1 type", then one
 * "name=value" line per field, in UTF-8. The computer's half is PhoneMessage.cs in pc/src/Zoba.Core.
 */
class PhoneMessage(val type: String, private vararg val fields: Pair<String, String>) {

    /** The value of a field, or empty when the message does not have it. */
    operator fun get(name: String): String = fields.firstOrNull { it.first == name }?.second.orEmpty()

    fun encode(): ByteArray = buildString {
        append(VERSION).append(type).append('\n')
        for ((name, value) in fields) {
            require(value.none(Char::isISOControl)) { "The field $name holds a control character." }
            append(name).append('=').append(value).append('\n')
        }
    }.toByteArray()

    /** Writes a little-endian length and then the message. */
    fun write(output: OutputStream) {
        val body = encode()
        val frame = ByteBuffer.allocate(Int.SIZE_BYTES + body.size).order(ByteOrder.LITTLE_ENDIAN)
        output.write(frame.putInt(body.size).put(body).array())
        output.flush()
    }

    companion object {
        private const val VERSION = "zoba1 "
        private const val MAX_LENGTH = 4096

        fun decode(data: ByteArray): PhoneMessage {
            val text = try {
                Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(data)).toString()
            } catch (_: CharacterCodingException) {
                throw ProtocolException("The message is not UTF-8.")
            }
            val lines = text.split('\n')
            if (!lines.first().startsWith(VERSION) || lines.last().isNotEmpty()) throw ProtocolException("Not a Zoba message.")
            val fields = lines.subList(1, lines.size - 1).map { line ->
                val split = line.indexOf('=')
                if (split <= 0 || line.any(Char::isISOControl)) throw ProtocolException("Bad field.")
                line.substring(0, split) to line.substring(split + 1)
            }
            if (fields.distinctBy { it.first }.size != fields.size) throw ProtocolException("Repeated field.")
            return PhoneMessage(lines.first().removePrefix(VERSION), *fields.toTypedArray())
        }

        /** @throws EOFException when the computer hung up. */
        fun read(input: InputStream): PhoneMessage {
            val data = DataInputStream(input)
            val header = ByteArray(Int.SIZE_BYTES).also(data::readFully)
            val length = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN).int
            if (length !in 0..MAX_LENGTH) throw ProtocolException("Bad frame length $length.")
            return decode(ByteArray(length).also(data::readFully))
        }
    }
}
