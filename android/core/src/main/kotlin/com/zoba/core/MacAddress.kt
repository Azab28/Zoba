package com.zoba.core

/** A 48-bit hardware address. Accepts `AA:BB:..`, `AA-BB-..`, `aabb.ccdd.eeff` and bare hex. */
class MacAddress private constructor(private val octets: ByteArray) {

    fun toByteArray(): ByteArray = octets.copyOf()

    override fun toString(): String = octets.joinToString(":") { "%02X".format(it) }

    override fun equals(other: Any?): Boolean = other is MacAddress && octets.contentEquals(other.octets)

    override fun hashCode(): Int = octets.contentHashCode()

    companion object {
        private val SEPARATED = Regex("[0-9A-F]{2}([:-][0-9A-F]{2}){5}")
        private val DOTTED = Regex("[0-9A-F]{4}(\\.[0-9A-F]{4}){2}")
        private val BARE = Regex("[0-9A-F]{12}")

        /** Returns null for anything that is not a usable address of one machine. */
        fun parse(text: String): MacAddress? {
            val value = text.trim().uppercase()
            if (!SEPARATED.matches(value) && !DOTTED.matches(value) && !BARE.matches(value)) return null
            val hex = value.filter { it.isDigit() || it in 'A'..'F' }
            val octets = ByteArray(6) { hex.substring(it * 2, it * 2 + 2).toInt(16).toByte() }
            val isGroupAddress = octets[0].toInt() and 1 == 1
            if (isGroupAddress || octets.all { it == 0.toByte() }) return null
            return MacAddress(octets)
        }
    }
}
