package com.zoba.remote.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.zoba.core.MacAddress
import java.util.UUID

/**
 * A computer this phone controls.
 *
 * @property id what this phone calls it. Widgets remember it, so another computer never gets the same one.
 * @property link null until this phone is paired with it. Waking works without it.
 * @property useFinger whether to ask for a fingerprint before unlocking, in the app and in the widgets.
 */
data class Pc(
    val id: String, val name: String, val mac: MacAddress, val link: PcLink? = null, val useFinger: Boolean = true,
)

/**
 * What pairing gave this phone. Nothing here is secret: the keys themselves are in the Android Keystore.
 *
 * @property host where the computer was last seen.
 * @property pin SHA-256 of the computer's public key.
 * @property phoneId how the computer knows this phone.
 * @property keyTag which of the keys in the Keystore belong to this pairing.
 * @property hasFinger whether the phone had a fingerprint enrolled when it was paired.
 */
data class PcLink(
    val host: String, val port: Int, val pin: String, val phoneId: String, val keyTag: String, val hasFinger: Boolean,
)

/**
 * The computers this phone controls, each in a file of its own. Everything is on the disk before a
 * call returns, so nothing is lost with the process.
 */
class PcStore(context: Context) {
    private val context = context.applicationContext
    private val list = this.context.getSharedPreferences("pcs", Context.MODE_PRIVATE)

    /** The computer the app starts with. */
    var shown: String?
        get() = list.getString(SHOWN, null)
        set(value) = list.edit(commit = true) { putString(SHOWN, value) }

    /** In the order they were added. */
    fun loadAll(): List<Pc> = list.getString(IDS, BEFORE_THERE_WAS_A_LIST)!!.split(',').mapNotNull(::load)

    fun load(id: String): Pc? {
        if (id.isEmpty()) return null
        val file = file(id)
        val mac = MacAddress.parse(file.getString(MAC, null).orEmpty()) ?: return null
        return Pc(id, file.getString(NAME, null).orEmpty(), mac, loadLink(file), file.getBoolean(USE_FINGER, true))
    }

    /** Adds the computer when it is new. */
    fun save(pc: Pc) {
        val others = loadAll().map { it.id }
        file(pc.id).edit(commit = true) {
            clear()
            putString(NAME, pc.name)
            putString(MAC, pc.mac.toString())
            putBoolean(USE_FINGER, pc.useFinger)
            pc.link?.let {
                putString(HOST, it.host)
                putInt(PORT, it.port)
                putString(PIN, it.pin)
                putString(PHONE_ID, it.phoneId)
                putString(KEY_TAG, it.keyTag)
                putBoolean(HAS_FINGER, it.hasFinger)
            }
        }
        if (pc.id !in others) saveIds(others + pc.id)
    }

    fun remove(id: String) {
        saveIds(loadAll().map { it.id } - id)
        context.deleteSharedPreferences(id)
    }

    /** The router gave the computer a new address. */
    fun moved(id: String, host: String) = file(id).edit(commit = true) { putString(HOST, host) }

    private fun saveIds(ids: List<String>) = list.edit(commit = true) { putString(IDS, ids.joinToString(",")) }

    private fun file(id: String): SharedPreferences = context.getSharedPreferences(id, Context.MODE_PRIVATE)

    private fun loadLink(file: SharedPreferences): PcLink? = PcLink(
        host = file.getString(HOST, null) ?: return null,
        port = file.getInt(PORT, 0),
        pin = file.getString(PIN, null) ?: return null,
        phoneId = file.getString(PHONE_ID, null) ?: return null,
        keyTag = file.getString(KEY_TAG, null) ?: return null,
        hasFinger = file.getBoolean(HAS_FINGER, false),
    )

    companion object {
        /** Up to 0.2.0 there was one computer, in the file "pc". It is still there. */
        private const val BEFORE_THERE_WAS_A_LIST = "pc"

        private const val IDS = "ids"
        private const val SHOWN = "shown"

        private const val NAME = "name"
        private const val MAC = "mac"
        private const val HOST = "host"
        private const val PORT = "port"
        private const val PIN = "pin"
        private const val PHONE_ID = "phone_id"
        private const val KEY_TAG = "key_tag"
        private const val HAS_FINGER = "has_finger"
        private const val USE_FINGER = "use_finger"

        fun newId(): String = "pc-${UUID.randomUUID()}"
    }
}
