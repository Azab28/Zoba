package com.zoba.host

import android.content.Context
import android.os.SystemClock
import android.util.Log
import androidx.core.content.edit
import com.zoba.core.HostAddress
import com.zoba.core.HostCode
import com.zoba.core.HostHome
import com.zoba.core.HostWay
import com.zoba.core.MacAddress
import com.zoba.core.PairingDesk
import com.zoba.core.Relay
import com.zoba.home.HomeNetwork
import com.zoba.home.PcFinder
import com.zoba.home.WakeSender
import com.zoba.home.deviceName
import java.io.IOException
import java.net.InetAddress
import java.net.Socket
import java.security.PublicKey
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking

enum class HostState { OFF, ON, PORT_TAKEN }

/** @property end when it stops working, on the clock of [SystemClock.elapsedRealtime]. */
class OpenCode(val secret: String, val end: Long)

/** What this phone does as the host. HostSession has the conversation, and this has the home. */
class Host(context: Context) : HostHome {
    private val context = context.applicationContext
    private val settings = this.context.getSharedPreferences("host", Context.MODE_PRIVATE)
    private val desk = PairingDesk(SystemClock::elapsedRealtimeNanos)
    private val openCode = MutableStateFlow<OpenCode?>(null)

    val key by lazy { HostKey() }
    val phones = PhoneStore(context)

    /** Both are kept up to date by the service. */
    val state = MutableStateFlow(HostState.OFF)
    val ways = MutableStateFlow<List<HostWay>>(emptyList())

    /** Whether the line to the relay is up. The service knows. */
    val isRelayUp = MutableStateFlow(false)

    /** How DuckDNS took it the last time, or null when it has not been asked. The service knows this too. */
    val nameState = MutableStateFlow<NameState?>(null)

    val outside = MutableStateFlow(
        Outside(settings.getString(NAME, "")!!, settings.getString(TOKEN, "")!!, settings.getString(RELAY, "")!!),
    )

    /** What makes this phone the host on its relay. It stays the same, so that phones find it there. */
    val relaySecret: String by lazy {
        settings.getString(SECRET, null) ?: Relay.newSecret().also { settings.edit { putString(SECRET, it) } }
    }

    /** The code for a new phone, while there is one on the screen. */
    val code: StateFlow<OpenCode?> get() = openCode

    /** What the owner chose. It outlives a restart of the phone. */
    var isWanted: Boolean
        get() = settings.getBoolean(WANTED, false)
        set(value) = settings.edit { putBoolean(WANTED, value) }

    override val pin: String get() = key.pin
    override val name: String get() = deviceName(context)
    override val everyWay: List<HostWay>
        get() = ways.value + listOfNotNull(
            HostAddress.parse(outside.value.name, HostCode.PORT)?.let { HostWay.direct(it) },
            Relay.parse(outside.value.relay)?.let { HostWay.relay(it, Relay.roomOf(relaySecret)) },
        )

    fun save(now: Outside) {
        settings.edit { putString(NAME, now.name).putString(TOKEN, now.token).putString(RELAY, now.relay) }
        outside.value = now
    }

    fun openCode() {
        openCode.value = OpenCode(desk.open(), SystemClock.elapsedRealtime() + PairingDesk.LIFETIME_MS)
    }

    fun closeCode() {
        desk.close()
        openCode.value = null
    }

    /** @param ways what the screen knows, so that the code changes with it. */
    fun text(code: OpenCode, ways: List<HostWay>): String =
        HostCode(name, ways.map { it.shown }, HostCode.PORT, pin, code.secret).toString()

    override fun redeem(secret: String): Boolean = desk.redeem(secret).also { if (it) openCode.value = null }

    override fun addPhone(name: String, key: PublicKey, old: String): String {
        val id = UUID.randomUUID().toString()
        phones.add(PairedPhone(id, name, key, System.currentTimeMillis()), old)
        return id
    }

    override fun phoneKey(id: String): PublicKey? = phones.find(id)?.key

    override fun wake(phone: String, mac: MacAddress): Boolean = atHome(phone) {
        WakeSender(context).send(mac)
        true
    } ?: false

    override fun connect(phone: String, pc: String, port: Int, last: String): Socket? = atHome(phone) {
        val home = HomeNetwork.find(context)
        // This phone goes nowhere but the home network, whatever it is told.
        val seen = InetAddress.getByName(last).takeIf { it.isSiteLocalAddress } ?: home.broadcast
        PcFinder.find(home, seen, port, pc)?.let { PcFinder.connect(home, it, port) }
    }

    /** Null when the home network, or the computer on it, is not there. */
    private fun <T> atHome(phone: String, what: suspend () -> T): T? {
        phones.used(phone, System.currentTimeMillis())
        return try {
            runBlocking { what() }
        } catch (e: IOException) {
            Log.w("ZobaHost", "Not done: $e")
            null
        }
    }

    private companion object {
        const val WANTED = "wanted"
        const val NAME = "name"
        const val TOKEN = "token"
        const val RELAY = "relay"
        const val SECRET = "relay_secret"
    }
}
