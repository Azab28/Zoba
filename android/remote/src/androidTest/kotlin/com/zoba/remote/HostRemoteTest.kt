package com.zoba.remote

import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.zoba.core.PairingCode
import com.zoba.core.PcRefusedException
import com.zoba.core.PcRequest
import com.zoba.core.UnlockKey
import com.zoba.core.UnlockOutcome
import com.zoba.home.LocalNetworkPermission
import com.zoba.remote.data.HostStore
import com.zoba.remote.data.PcLink
import com.zoba.remote.data.PcStore
import com.zoba.remote.host.HostRemote
import com.zoba.remote.net.PcConnector
import com.zoba.remote.unlock.Pairing
import com.zoba.remote.unlock.PcRemote
import com.zoba.remote.unlock.PcStatus
import com.zoba.remote.unlock.PowerAction
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Goes through a real Zoba Host to two of pc/tests/Zoba.DevServer, as if this phone were somewhere else.
 *
 * Skipped without the codes: `host` is what the QR code on the host says, and `code` and `code2` are as in
 * PcRemoteTest. When the host is on another emulator, `at` is an address that leads to it. With `leave`, the phone
 * then turns its Wi-Fi off, so that only a relay or a port on the router leads back to the host.
 */
@RunWith(AndroidJUnit4::class)
class HostRemoteTest {
    private val arguments = InstrumentationRegistry.getArguments()

    @Test
    fun reachesTheComputerFromOutside() {
        val (hostCode, pcCode, otherCode) = listOf("host", "code", "code2").map { name ->
            arguments.getString(name)?.let { Base64.getUrlDecoder().decode(it).decodeToString() }
        }
        assumeTrue("The codes were not given.", hostCode != null && pcCode != null && otherCode != null)
        val home = contextWithNetwork()
        val outside = Outside(home)
        val pcs = PcStore(home)
        val hosts = HostStore(home)

        // On the thread of the screen, where Android forbids every kind of network traffic.
        runBlocking(Dispatchers.Main) {
            assertEquals(Outcome.HOST_PAIRED, Pairing(home).pair(hostCode!!))
            assertEquals("A code works once.", Outcome.CODE_EXPIRED, Pairing(home).pair(hostCode))
            arguments.getString("at")?.let { hosts.save(hosts.load()!!.copy(typed = it)) }
            assertEquals(Outcome.HOST_ANSWERS, HostRemote(outside).check())

            val paired = Pairing(home).pair(pcCode!!)
            assertTrue("$paired", paired == Outcome.PAIRED || paired == Outcome.PAIRED_WITHOUT_FINGER)
            val id = pcs.shown!!
            val atHome = pcs.load(id)!!.link!!.host

            val otherPc = withContext(Dispatchers.IO) { pairWithMadeUpFinger(home, PairingCode.parse(otherCode!!)!!) }

            if (arguments.getString("leave") != null) wifi("disabled")
            val remote = PcRemote(outside, id)
            waitUntilLocked(remote)
            assertTrue("The answer came from the wrong side.", remote.check().isAway)
            assertEquals("The host sends it.", Outcome.WAKE_SENT, remote.wake())
            if (paired == Outcome.PAIRED_WITHOUT_FINGER) {
                assertEquals("A tap is not enough from outside.", Outcome.FINGER_NEEDED, remote.unlock(wakeFirst = false) {})
                assertEquals("Nor for this.", Outcome.FINGER_NEEDED, remote.tell(PowerAction.SHUT_DOWN) {})
            }
            assertEquals("Locking needs no finger, and it is locked already.", Outcome.LOCKED, remote.tell(PowerAction.LOCK) {})
            assertTrue(remote.isAway)
            assertEquals("The host's address is not the computer's.", atHome, pcs.load(id)!!.link!!.host)

            withContext(Dispatchers.IO) { unlock(outside, otherPc) }
            assertTrue("No way leads to the host, and yet it answered.", HostRemote(outside).answering().isNotEmpty())
        }
    }

    @After
    fun comeHome() {
        if (arguments.getString("leave") != null) wifi("enabled")
    }

    private fun wifi(state: String) {
        val shell = InstrumentationRegistry.getInstrumentation().uiAutomation
        ParcelFileDescriptor.AutoCloseInputStream(shell.executeShellCommand("cmd wifi set-wifi-enabled $state")).use { it.readBytes() }
        Thread.sleep(5_000)
    }

    /** An emulator has no finger, so this one signs with a key that needs none. All the rest is real. */
    private class Pretend(val link: PcLink, val phoneId: String, val tap: KeyPair, val finger: KeyPair)

    private suspend fun pairWithMadeUpFinger(home: Context, code: PairingCode): Pretend {
        val (tap, finger) = List(2) {
            KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp256r1")) }.generateKeyPair()
        }
        val phoneId = PcConnector(home).open(code.host, code.port, code.pin)
            .use { it.pair(code.secret, "Pretend", tap.public.encoded, finger.public.encoded, null) }
        return Pretend(PcLink(code.host, code.port, code.pin, phoneId, "none", hasFinger = true), phoneId, tap, finger)
    }

    private suspend fun unlock(outside: Context, pc: Pretend) {
        suspend fun unlock(key: UnlockKey) = HostRemote(outside).open(pc.link).use {
            val nonce = it.hello(pc.phoneId).nonce
            val signature = Signature.getInstance("SHA256withECDSA").run {
                initSign((if (key == UnlockKey.FINGER) pc.finger else pc.tap).private)
                update(it.textToSign(PcRequest.UNLOCK, pc.phoneId, key, nonce))
                sign()
            }
            it.unlock(key, signature)
        }
        val refusal = try {
            unlock(UnlockKey.TAP).name
        } catch (e: PcRefusedException) {
            e.why
        }
        assertEquals("The computer insists on the finger too.", "signature", refusal)
        assertEquals(UnlockOutcome.UNLOCKED, unlock(UnlockKey.FINGER))
    }

    private suspend fun waitUntilLocked(remote: PcRemote) {
        repeat(20) {
            if (remote.check().status == PcStatus.LOCKED) return
            delay(500)
        }
        assertEquals(PcStatus.LOCKED, remote.check().status)
    }

    /** Somewhere else there is no home network, and this is how the app finds that out. */
    private class Outside(context: Context) : ContextWrapper(context) {
        override fun getApplicationContext(): Context = this
        override fun checkSelfPermission(permission: String): Int =
            if (permission == LocalNetworkPermission.NAME) PackageManager.PERMISSION_DENIED else super.checkSelfPermission(permission)
    }
}
