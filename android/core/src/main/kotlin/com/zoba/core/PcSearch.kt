package com.zoba.core

/**
 * Finds computers with Zoba on the home network. PhoneServer.cs answers.
 *
 * Anyone could answer. The key is checked when the phone connects, so this only says whom to try.
 */
object PcSearch {
    /** Where Zoba PC listens. */
    const val PORT = 47820

    /** Finds one computer again after the router gave it a new address. */
    fun question(pin: String): ByteArray = PhoneMessage("find", "pc" to pin).encode()

    fun isAnswer(data: ByteArray, pin: String): Boolean = answer(data)?.get("pc") == pin

    /** Every computer answers this one, with its name and its network card. */
    val anyone: ByteArray = PhoneMessage("find").encode()

    fun found(data: ByteArray): Pair<String, MacAddress>? = answer(data)?.let { answer ->
        MacAddress.parse(answer["mac"])?.let { answer["name"] to it }
    }

    private fun answer(data: ByteArray): PhoneMessage? = try {
        PhoneMessage.decode(data).takeIf { it.type == "here" }
    } catch (_: ProtocolException) {
        null
    }
}
