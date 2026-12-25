package com.zoba.core

import java.net.URLEncoder

/**
 * What the QR code on the host's screen says: every way to reach it, how to recognise it, and a secret
 * that works once.
 *
 * @property pin SHA-256 of the host's public key. Nothing else is trusted to be that host.
 */
data class HostCode(val name: String, val addresses: List<String>, val port: Int, val pin: String, val secret: String) {

    override fun toString(): String =
        "${PREFIX}n=${URLEncoder.encode(name, "UTF-8").replace("+", "%20")}&a=${addresses.joinToString(",")}&p=$port&k=$pin&s=$secret"

    companion object {
        /** Where Zoba Host listens. */
        const val PORT = 47830

        private const val PREFIX = "ZOBAHOST1?"

        /** Null for any other QR code. */
        fun parse(text: String): HostCode? {
            val fields = CodeFields.of(text, PREFIX) ?: return null
            return HostCode(
                name = fields.name ?: return null,
                addresses = fields["a"].split(',').takeIf { it.all(CodeFields::isIpv4) } ?: return null,
                port = fields.port ?: return null,
                pin = fields.pin ?: return null,
                secret = fields["s"].ifEmpty { null } ?: return null,
            )
        }
    }
}
