package com.zoba.host

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import com.zoba.core.HostWay
import java.net.Inet4Address
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/**
 * Every address of this phone that others can use, as they come and go, those of the home network first.
 * Mobile data has none, because nobody can connect to a phone over it.
 */
fun ways(context: Context): Flow<List<HostWay>> = callbackFlow {
    val manager = context.getSystemService(ConnectivityManager::class.java)
    val request = NetworkRequest.Builder()
        .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
        .addTransportType(NetworkCapabilities.TRANSPORT_ETHERNET)
        .addTransportType(NetworkCapabilities.TRANSPORT_VPN)
        // Neither the internet nor being a normal network is asked for: the first may be gone, and a VPN is not the second.
        .removeCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        .removeCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
        .build()
    val vpns = mutableSetOf<Network>()
    val found = linkedMapOf<Network, List<HostWay>>()
    fun tell() = trySend(found.values.flatten().distinct().sortedBy { it.kind })

    val callback = object : ConnectivityManager.NetworkCallback() {
        // Comes before the addresses of a new network.
        override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
            if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) vpns += network
        }

        override fun onLinkPropertiesChanged(network: Network, link: LinkProperties) {
            found[network] = link.linkAddresses.map { it.address }.filterIsInstance<Inet4Address>()
                .map { HostWay.own(it.hostAddress.orEmpty(), network in vpns) }
            tell()
        }

        override fun onLost(network: Network) {
            vpns -= network
            found -= network
            tell()
        }
    }
    manager.registerNetworkCallback(request, callback)
    awaitClose { manager.unregisterNetworkCallback(callback) }
}
