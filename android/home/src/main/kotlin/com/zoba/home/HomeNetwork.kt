package com.zoba.home

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import com.zoba.core.Ipv4Broadcast
import java.io.IOException
import java.net.Inet4Address
import java.net.InetAddress
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/** @property needsPermission true when the person has not allowed it, false when the phone is not on a home network. */
class NoHomeNetworkException(val needsPermission: Boolean) : IOException("No home network (needs permission: $needsPermission).")

/**
 * The Wi-Fi (or wired) network the phone is on.
 *
 * @property network sockets bound to it stay at home even while mobile data or a VPN is the default route.
 */
class HomeNetwork private constructor(val network: Network, val address: Inet4Address, private val prefixLength: Int) {

    /** Reaches everyone on this network. The subnet address is what routers handle best. */
    val broadcast: InetAddress get() = Ipv4Broadcast.of(address, prefixLength)

    /** Where the wake signal goes: a computer that is off has no address. The global one covers odd subnet masks. */
    val everyone: Set<InetAddress> get() = setOf(broadcast, InetAddress.getByName("255.255.255.255"))

    /** Everyone else who may be on it. */
    val neighbours: List<InetAddress> get() = Ipv4Broadcast.neighbours(address, prefixLength)

    companion object {
        const val FIND_MS = 3_000L

        /** @param waitMs how long a network that is just connecting may take. */
        suspend fun find(context: Context, waitMs: Long = FIND_MS): HomeNetwork {
            if (!LocalNetworkPermission.isGranted(context)) throw NoHomeNetworkException(needsPermission = true)
            return withTimeoutOrNull(waitMs) { first(context) } ?: throw NoHomeNetworkException(needsPermission = false)
        }

        private suspend fun first(context: Context): HomeNetwork = callbackFlow {
            val manager = context.getSystemService(ConnectivityManager::class.java)
            val request = NetworkRequest.Builder()
                .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                .addTransportType(NetworkCapabilities.TRANSPORT_ETHERNET)
                // The router may have no internet right now; the home network still works.
                .removeCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            val callback = object : ConnectivityManager.NetworkCallback() {
                override fun onLinkPropertiesChanged(network: Network, link: LinkProperties) {
                    val ipv4 = link.linkAddresses.firstOrNull { it.address is Inet4Address } ?: return
                    trySend(HomeNetwork(network, ipv4.address as Inet4Address, ipv4.prefixLength))
                }
            }
            manager.registerNetworkCallback(request, callback)
            awaitClose { manager.unregisterNetworkCallback(callback) }
        }.first()
    }
}
