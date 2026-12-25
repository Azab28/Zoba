package com.zoba.remote.data

import android.content.Context
import androidx.core.content.edit
import com.zoba.core.HostAddress
import com.zoba.core.HostWay

/**
 * The phone that stays at home. Nothing here is secret: the key itself is in the Android Keystore.
 *
 * @property pin SHA-256 of the host's public key.
 * @property phoneId how the host knows this phone.
 * @property keyTag which key in the Keystore belongs to this pairing.
 * @property ways every way to it that the host named when it was last heard.
 * @property typed one more address, from the owner. Empty when there is none.
 * @property opens the package name of the app that comes up after an unlock from outside. Empty when none does.
 */
data class HostLink(
    val name: String, val pin: String, val port: Int, val phoneId: String, val keyTag: String, val ways: List<HostWay>,
    val typed: String = "", val opens: String = "",
) {
    val everyWay: List<HostWay>
        get() = (ways + listOfNotNull(HostAddress.parse(typed, port)?.let { HostWay.direct(it) })).distinct()
}

/** Everything is on the disk before a call returns, so nothing is lost with the process. */
class HostStore(context: Context) {
    private val file = context.applicationContext.getSharedPreferences("host", Context.MODE_PRIVATE)

    fun load(): HostLink? = HostLink(
        name = file.getString(NAME, null) ?: return null,
        pin = file.getString(PIN, null) ?: return null,
        port = file.getInt(PORT, 0),
        phoneId = file.getString(PHONE_ID, null) ?: return null,
        keyTag = file.getString(KEY_TAG, null) ?: return null,
        ways = file.getString(WAYS, null)?.split(',')?.mapNotNull { HostWay.parse(it) }
            // Kept by a version before 0.7.0.
            ?: file.getString(ADDRESSES, "")!!.split(',').filter(String::isNotEmpty).map { HostWay.own(it) },
        typed = file.getString(TYPED, "")!!,
        opens = file.getString(OPENS, "")!!,
    )

    fun save(host: HostLink) = file.edit(commit = true) {
        putString(NAME, host.name)
        putString(PIN, host.pin)
        putInt(PORT, host.port)
        putString(PHONE_ID, host.phoneId)
        putString(KEY_TAG, host.keyTag)
        putString(WAYS, host.ways.joinToString(","))
        remove(ADDRESSES)
        putString(TYPED, host.typed)
        putString(OPENS, host.opens)
    }

    fun remove() = file.edit(commit = true) { clear() }

    private companion object {
        const val NAME = "name"
        const val PIN = "pin"
        const val PORT = "port"
        const val PHONE_ID = "phone_id"
        const val KEY_TAG = "key_tag"
        const val WAYS = "ways"
        const val ADDRESSES = "addresses"
        const val TYPED = "typed"
        const val OPENS = "opens"
    }
}
