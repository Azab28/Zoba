package com.zoba.core

/** Which of its network cards a computer says the wake signal is for. */
enum class WokenCard(val word: String) {
    CABLE("cable"),
    /** Few computers can be turned on that way. */
    WIFI("wifi"),
    /** None that it is on the network with. */
    OTHER("other"),
}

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

    fun isAnswer(data: ByteArray, pin: String): Boolean = answer(data, "here")?.get("pc") == pin

    /** Every computer answers this one, with its name and its network card. */
    val anyone: ByteArray = PhoneMessage("find").encode()

    fun found(data: ByteArray): Pair<String, MacAddress>? = answer(data, "here")?.let { answer ->
        MacAddress.parse(answer["mac"])?.let { answer["name"] to it }
    }

    /** What the computer [pin] says when the wake signal reaches it while it is on. */
    fun heard(data: ByteArray, pin: String): WokenCard? = answer(data, "heard")?.takeIf { it["pc"] == pin }?.let { answer ->
        WokenCard.entries.find { it.word == answer["card"] }
    }

    private fun answer(data: ByteArray, type: String): PhoneMessage? = try {
        PhoneMessage.decode(data).takeIf { it.type == type }
    } catch (_: ProtocolException) {
        null
    }
}
