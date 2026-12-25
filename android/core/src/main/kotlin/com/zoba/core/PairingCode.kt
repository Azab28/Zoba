package com.zoba.core

/**
 * What the QR code on the computer says: how to reach it, how to recognise it, and a secret that
 * works once. PairingCode in pc/src/Zoba.Core/Pairing.cs writes it.
 *
 * @property pin SHA-256 of the computer's public key. Nothing else is trusted to be that computer.
 */
data class PairingCode(
    val pcName: String, val host: String, val port: Int, val mac: MacAddress, val pin: String, val secret: String,
) {
    companion object {
        private const val PREFIX = "ZOBA1?"

        /** Null for any other QR code. */
        fun parse(text: String): PairingCode? {
            val fields = CodeFields.of(text, PREFIX) ?: return null
            return PairingCode(
                pcName = fields.name ?: return null,
                host = fields["a"].takeIf(CodeFields::isIpv4) ?: return null,
                port = fields.port ?: return null,
                mac = MacAddress.parse(fields["m"]) ?: return null,
                pin = fields.pin ?: return null,
                secret = fields["s"].ifEmpty { null } ?: return null,
            )
        }
    }
}
