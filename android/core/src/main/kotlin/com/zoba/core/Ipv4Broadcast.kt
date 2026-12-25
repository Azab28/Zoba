package com.zoba.core

import java.net.Inet4Address
import java.net.InetAddress

object Ipv4Broadcast {
    /** Large networks have more addresses than anyone can ask, so only the 254 around [address] count there. */
    private const val SWEEP_PREFIX = 24

    /** The directed broadcast of the subnet, for example 192.168.1.255 for 192.168.1.7/24. */
    fun of(address: Inet4Address, prefixLength: Int): InetAddress {
        require(prefixLength in 0..32) { "prefixLength: $prefixLength" }
        return address(value(address) or hostMask(prefixLength))
    }

    /** The other addresses of the subnet. */
    fun neighbours(address: Inet4Address, prefixLength: Int): List<InetAddress> {
        val own = value(address)
        val mask = hostMask(maxOf(prefixLength, SWEEP_PREFIX))
        val subnet = own and mask.inv()
        return (1 until mask).map { subnet + it }.filter { it != own }.map(::address)
    }

    private fun hostMask(prefixLength: Int) = (1L shl (32 - prefixLength)) - 1

    private fun value(address: Inet4Address) = address.address.fold(0L) { acc, b -> (acc shl 8) or (b.toLong() and 0xFF) }

    private fun address(value: Long): InetAddress = InetAddress.getByAddress(ByteArray(4) { (value shr (24 - 8 * it)).toByte() })
}
