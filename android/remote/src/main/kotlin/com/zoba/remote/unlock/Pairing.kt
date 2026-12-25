package com.zoba.remote.unlock

import android.content.Context
import com.zoba.core.HostCode
import com.zoba.core.PairingCode
import com.zoba.core.UnlockKey
import com.zoba.home.deviceName
import com.zoba.remote.Outcome
import com.zoba.remote.data.Pc
import com.zoba.remote.data.PcLink
import com.zoba.remote.data.PcStore
import com.zoba.remote.host.HostRemote
import com.zoba.remote.net.PcConnector
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Pairs this phone with a computer or a host, whether it is a new one or one it already knows. */
class Pairing(context: Context) {
    private val context = context.applicationContext
    private val store = PcStore(context)
    private val connector = PcConnector(context)
    private val fingerprint = Fingerprint(context)
    private val hosts = HostRemote(context)

    /**
     * The app shows the computer afterwards.
     *
     * @param text the QR code on the screen of the computer or the host. It says which one it is, no
     * matter what the app was showing.
     */
    suspend fun pair(text: String): Outcome = Outcome.of {
        HostCode.parse(text)?.let { return@of hosts.pair(it) }
        val code = PairingCode.parse(text) ?: return@of Outcome.NOT_A_CODE
        val pcs = store.loadAll()
        // A computer with a new Windows has a new key, but still the same network card.
        val known = pcs.find { it.link?.pin == code.pin } ?: pcs.find { it.mac == code.mac }
        val old = known?.link
        val withFinger = fingerprint.isReady()
        val tag = UUID.randomUUID().toString()
        val keys = PhoneKeys(tag)
        val link = try {
            val tapKey = keys.create(UnlockKey.TAP)
            val fingerKey = if (withFinger) keys.create(UnlockKey.FINGER) else null
            // Never through the host: whoever pairs is standing in front of the computer.
            val pc = connector.open(code.host, code.port, code.pin)
            withContext(Dispatchers.IO) {
                pc.use {
                    val id = it.pair(code.secret, deviceName(context), tapKey, fingerKey, old?.phoneId?.takeIf { old.pin == code.pin })
                    PcLink(it.address, code.port, code.pin, id, tag, withFinger)
                }
            }
        } catch (e: Exception) {
            keys.delete()
            throw e
        }
        // The person may have given it a better name than Windows did.
        val name = known?.name?.ifBlank { null } ?: code.pcName
        val pc = Pc(known?.id ?: PcStore.newId(), name, code.mac, link, useFinger = withFinger)
        store.save(pc)
        store.shown = pc.id
        old?.let { PhoneKeys(it.keyTag).delete() }
        if (withFinger) Outcome.PAIRED else Outcome.PAIRED_WITHOUT_FINGER
    }
}
