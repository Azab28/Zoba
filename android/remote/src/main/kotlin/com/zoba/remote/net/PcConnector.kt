package com.zoba.remote.net

import android.content.Context
import android.util.Log
import com.zoba.core.PcConversation
import com.zoba.home.HomeNetwork
import com.zoba.home.NoHomeNetworkException
import com.zoba.home.PcFinder
import com.zoba.remote.Outcome
import com.zoba.remote.OutcomeException
import java.io.IOException
import java.net.InetAddress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Finds a computer on the home network by its key and opens a conversation with it. */
class PcConnector(context: Context) {
    private val context = context.applicationContext

    /**
     * Asks for the computer at [host] and on the whole network, because the router may have moved it.
     *
     * @param pin which computer it has to be.
     * @param quietly leaves a sleeping computer asleep. Windows may wake up when someone connects to
     * it, but not for the search, so this gives up when the search has no answer.
     * @param waitMs how long to wait for a home network.
     * @throws NoHomeNetworkException when there is no home network.
     * @throws OutcomeException when nobody answers on it.
     */
    suspend fun open(
        host: String, port: Int, pin: String, quietly: Boolean = false, waitMs: Long = HomeNetwork.FIND_MS,
    ): PcConversation {
        val home = HomeNetwork.find(context, waitMs)
        return withContext(Dispatchers.IO) {
            val last = InetAddress.getByName(host)
            val found = PcFinder.find(home, last, port, pin)
            for (address in listOfNotNull(found, last.takeUnless { quietly }).distinct()) {
                try {
                    return@withContext PcConversation.start(PcFinder.connect(home, address, port), pin)
                } catch (e: IOException) {
                    Log.i(TAG, "No conversation with $address: $e")
                }
            }
            throw OutcomeException(Outcome.UNREACHABLE)
        }
    }

    private companion object {
        const val TAG = "PcConnector"
    }
}
