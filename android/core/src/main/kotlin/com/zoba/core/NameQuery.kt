package com.zoba.core

import java.nio.ByteBuffer

/**
 * The question to which Windows answers with its name and its network card, when its network discovery is
 * on: a NetBIOS node status request (RFC 1002, 4.2.17). It finds computers that do not have Zoba.
 */
object NameQuery {
    const val PORT = 137
    private const val STATUS = 0x21
    private const val INTERNET = 1

    /** Where the count of names is: after the header, the name that was asked for, and the record's own header. */
    private const val COUNT_AT = 56
    private const val NAME_SIZE = 18
    private const val NAME_LENGTH = 15
    private const val GROUP = 0x80

    val question: ByteArray = ByteBuffer.allocate(50)
        .putShort(0x5A42).putShort(0).putShort(1).putShort(0).putShort(0).putShort(0)
        // The name "*", which means "whoever you are", in the spelling of NetBIOS.
        .put(32).put("CK".toByteArray()).put("A".repeat(30).toByteArray()).put(0)
        .putShort(STATUS.toShort()).putShort(INTERNET.toShort())
        .array()

    /** Null for anything but a complete answer from a computer. */
    fun read(answer: ByteArray): Pair<String, MacAddress>? {
        if (answer.size <= COUNT_AT || answer[COUNT_AT - 9].toInt() != STATUS) return null
        val count = answer[COUNT_AT].toInt() and 0xFF
        val cardAt = COUNT_AT + 1 + count * NAME_SIZE
        if (answer.size < cardAt + 6) return null
        val name = (0 until count).map { COUNT_AT + 1 + it * NAME_SIZE }
            .firstOrNull { answer[it + NAME_LENGTH].toInt() == 0 && answer[it + NAME_LENGTH + 1].toInt() and GROUP == 0 }
            ?.let { String(answer, it, NAME_LENGTH, Charsets.ISO_8859_1).filterNot(Char::isISOControl).trim() }
            ?: return null
        val card = answer.copyOfRange(cardAt, cardAt + 6).joinToString("") { "%02X".format(it) }
        return MacAddress.parse(card)?.let { name to it }
    }
}
