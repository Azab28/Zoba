package com.zoba.core

import java.net.URLDecoder

/** The "name=value" pairs of a Zoba QR code, checked before anything uses them. */
internal class CodeFields private constructor(private val fields: Map<String, String>) {
    operator fun get(name: String): String = fields[name].orEmpty()

    /** Codes write a space as %20, so a plus sign is really a plus sign. */
    val name: String? = try {
        URLDecoder.decode(this["n"].replace("+", "%2B"), "UTF-8")
    } catch (_: IllegalArgumentException) {
        null
    }
    val port: Int? = this["p"].toIntOrNull()?.takeIf { it in 1..65535 }
    val pin: String? = this["k"].takeIf(PIN::matches)

    companion object {
        private val PIN = Regex("[A-Za-z0-9_-]{43}")
        private val IPV4 = Regex("[0-9]{1,3}(\\.[0-9]{1,3}){3}")

        fun isIpv4(text: String): Boolean = IPV4.matches(text)

        /** Null for a code that does not start with [prefix]. */
        fun of(text: String, prefix: String): CodeFields? {
            if (!text.startsWith(prefix)) return null
            return CodeFields(text.removePrefix(prefix).split('&').associate { it.substringBefore('=') to it.substringAfter('=', "") })
        }
    }
}
