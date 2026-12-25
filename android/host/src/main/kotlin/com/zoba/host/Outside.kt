package com.zoba.host

import android.net.Network
import android.util.Log
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * What the owner set up so that phones find this one from outside. An empty text stands for nothing.
 *
 * @property name leads to the router: a name or an address, with a port when that is not the usual one.
 * @property token lets this phone tell DuckDNS where [name] leads.
 * @property relay the address of a relay.
 */
data class Outside(val name: String = "", val token: String = "", val relay: String = "") {
    val keepsName: Boolean get() = token.isNotEmpty() && DuckDns.has(name)
}

/** What became of telling DuckDNS where this home is. */
enum class NameState { KNOWN, REFUSED, UNREACHABLE }

/** Gives homes a name for free. The provider changes a home's address now and then, and DuckDNS has to hear of it. */
object DuckDns {
    const val PAGE = "https://www.duckdns.org"
    private const val ENDING = ".duckdns.org"
    private const val TIMEOUT_MS = 10_000

    fun has(name: String) = name.substringBefore(':').endsWith(ENDING, ignoreCase = true)

    /**
     * Tells it the address of this home, which DuckDNS sees by itself. Blocks.
     *
     * @param network the home network. Over a VPN or mobile data, it would see another address.
     */
    fun tell(network: Network, name: String, token: String): NameState = try {
        val own = name.substringBefore(':').dropLast(ENDING.length).substringAfterLast('.')
        val page = URL("$PAGE/update?domains=$own&token=${URLEncoder.encode(token, "UTF-8")}")
        val connection = network.openConnection(page) as HttpURLConnection
        connection.connectTimeout = TIMEOUT_MS
        connection.readTimeout = TIMEOUT_MS
        try {
            if (connection.inputStream.use { it.readBytes() }.decodeToString().startsWith("OK")) NameState.KNOWN else NameState.REFUSED
        } finally {
            connection.disconnect()
        }
    } catch (e: IOException) {
        Log.w("ZobaHost", "DuckDNS did not answer: $e")
        NameState.UNREACHABLE
    }
}
