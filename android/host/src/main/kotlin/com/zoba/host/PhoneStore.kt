package com.zoba.host

import android.content.Context
import android.util.Base64
import androidx.core.content.edit
import java.security.KeyFactory
import java.security.PublicKey
import java.security.spec.X509EncodedKeySpec
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * A phone that may use this host.
 *
 * @property id what the phone calls itself when it comes back.
 * @property used when it last did, in milliseconds since 1970.
 */
data class PairedPhone(val id: String, val name: String, val key: PublicKey, val used: Long)

/** The paired phones. Nothing here is secret: these are public keys. */
class PhoneStore(context: Context) {
    private val file = context.applicationContext.getSharedPreferences("phones", Context.MODE_PRIVATE)
    private val state = MutableStateFlow(load())

    val phones: StateFlow<List<PairedPhone>> get() = state

    fun find(id: String): PairedPhone? = state.value.find { it.id == id }

    /** @param old the id of the one it replaces. */
    fun add(phone: PairedPhone, old: String) = change { phones -> phones.filter { it.id != old } + phone }

    fun remove(id: String) = change { phones -> phones.filter { it.id != id } }

    fun used(id: String, now: Long) = change { phones -> phones.map { if (it.id == id) it.copy(used = now) else it } }

    /** On the disk before it returns, so nobody is forgotten, or remembered, by accident. */
    @Synchronized
    private fun change(how: (List<PairedPhone>) -> List<PairedPhone>) {
        val phones = how(state.value)
        val all = JSONArray(phones.map {
            JSONObject().put(ID, it.id).put(NAME, it.name).put(USED, it.used)
                .put(KEY, Base64.encodeToString(it.key.encoded, Base64.NO_WRAP))
        })
        file.edit(commit = true) { putString(PHONES, all.toString()) }
        state.value = phones
    }

    private fun load(): List<PairedPhone> {
        val all = JSONArray(file.getString(PHONES, "[]"))
        val keys = KeyFactory.getInstance("EC")
        return List(all.length()) {
            val phone = all.getJSONObject(it)
            val key = keys.generatePublic(X509EncodedKeySpec(Base64.decode(phone.getString(KEY), Base64.NO_WRAP)))
            PairedPhone(phone.getString(ID), phone.getString(NAME), key, phone.getLong(USED))
        }
    }

    private companion object {
        const val PHONES = "phones"
        const val ID = "id"
        const val NAME = "name"
        const val KEY = "key"
        const val USED = "used"
    }
}
