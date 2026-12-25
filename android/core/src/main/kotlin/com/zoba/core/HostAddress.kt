package com.zoba.core

/** Where a host may be: a name or an address that somebody typed, and a port. */
data class HostAddress(val host: String, val port: Int) {
    override fun toString() = if (':' in host) "[$host]:$port" else "$host:$port"

    companion object {
        private val WITH_PORT = Regex("(?:\\[([0-9A-Fa-f:.]+)]|([A-Za-z0-9.-]+))(?::([0-9]{1,5}))?")
        private val IPV6 = Regex("[0-9A-Fa-f:.]*:[0-9A-Fa-f:.]*:[0-9A-Fa-f:.]*")

        /** Null for something that cannot be an address. IPv6 needs brackets only together with a port. */
        fun parse(text: String, defaultPort: Int): HostAddress? {
            val typed = text.trim()
            if (IPV6.matches(typed)) return HostAddress(typed, defaultPort)
            val (ipv6, name, port) = WITH_PORT.matchEntire(typed)?.destructured ?: return null
            val number = if (port.isEmpty()) defaultPort else port.toInt()
            return HostAddress(ipv6.ifEmpty { name }, number).takeIf { number in 1..65535 }
        }
    }
}
