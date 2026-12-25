package com.zoba.core

import java.net.InetSocketAddress
import java.net.Socket

/** What can lead from a phone to the host. The words are part of the protocol, and are kept in the phones. */
enum class WayKind(val word: String) {
    HOME("home"),

    /** The router at home has an address of its own on the internet, and passes a port on to the host. */
    DIRECT("direct"),
    RELAY("relay"),
    TAILSCALE("tailscale"),
    VPN("vpn"),
}

/**
 * One way to the host.
 *
 * @property place an address with a port. For a relay, its address and the host's room there.
 */
class HostWay private constructor(val kind: WayKind, val place: String, private val open: (connectMs: Int) -> Socket) {

    /** What a person knows it by. */
    val shown: String
        get() = if (kind == WayKind.RELAY) place.substringAfter("://").substringBeforeLast('/') else place.removeSuffix(":${HostCode.PORT}")

    /** Something that leads to the host, if this way does at the moment. Who is there shows only when TLS begins. */
    fun connect(connectMs: Int): Socket = open(connectMs)

    override fun toString() = "${kind.word} $place"
    override fun equals(other: Any?) = other is HostWay && other.toString() == toString()
    override fun hashCode() = toString().hashCode()

    companion object {
        /** Tailscale gives every device an address out of this range. Some smaller VPNs do too, and are shown as Tailscale. */
        private val TAILSCALE = Regex("100\\.(6[4-9]|[7-9][0-9]|1[01][0-9]|12[0-7])\\..*")

        /** Null for something this version does not know, or that leads nowhere. */
        fun parse(text: String): HostWay? {
            val kind = WayKind.entries.firstOrNull { it.word == text.substringBefore(' ') } ?: return null
            val place = text.substringAfter(' ')
            if (kind == WayKind.RELAY) return relay(Relay.parse(place.substringBeforeLast('/')) ?: return null, place.substringAfterLast('/'))
            return address(kind, HostAddress.parse(place, HostCode.PORT) ?: return null)
        }

        fun direct(address: HostAddress) = address(WayKind.DIRECT, address)

        fun relay(relay: Relay, room: String) = HostWay(WayKind.RELAY, "$relay/$room") { relay.call(room, it) }

        /** An address that the host's phone has itself. When nobody says whether it is one of a VPN, its number has to tell. */
        fun own(ipv4: String, isVpn: Boolean = TAILSCALE.matches(ipv4), port: Int = HostCode.PORT): HostWay {
            val kind = if (!isVpn) WayKind.HOME else if (TAILSCALE.matches(ipv4)) WayKind.TAILSCALE else WayKind.VPN
            return address(kind, HostAddress(ipv4, port))
        }

        private fun address(kind: WayKind, address: HostAddress) =
            HostWay(kind, "$address") { Socket().apply { connect(InetSocketAddress(address.host, address.port), it) } }
    }
}
