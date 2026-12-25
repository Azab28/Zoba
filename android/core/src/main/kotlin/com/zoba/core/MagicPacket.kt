package com.zoba.core

/** The Wake-on-LAN payload: six 0xFF bytes, then the target address sixteen times. */
object MagicPacket {
    const val SIZE = 6 + 16 * 6

    fun build(target: MacAddress): ByteArray {
        val mac = target.toByteArray()
        return ByteArray(SIZE) { i -> if (i < 6) 0xFF.toByte() else mac[(i - 6) % 6] }
    }
}
