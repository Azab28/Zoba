package com.zoba.remote

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.zoba.core.PcRequest
import com.zoba.remote.data.PcStore
import com.zoba.remote.unlock.Pairing
import com.zoba.remote.unlock.PcRemote
import com.zoba.remote.unlock.PcStatus
import com.zoba.remote.unlock.PowerAction
import java.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Pairs with pc/tests/Zoba.DevServer, and unlocks and locks its pretend screen. The phone stays paired, so
 * the app can be tried by hand against the same server afterwards.
 *
 * Skipped without a pairing code. The code is what DevServer prints after "CODE ", in base64url. The
 * code of a second one on another port is `code2`:
 * `adb shell am instrument -w -e class com.zoba.remote.PcRemoteTest -e code … com.zoba.remote.test/androidx.test.runner.AndroidJUnitRunner`
 */
@RunWith(AndroidJUnit4::class)
class PcRemoteTest {
    @Test
    fun pairsAndUnlocksAndLocksWithATap() {
        val codes = listOf("code", "code2").mapNotNull { InstrumentationRegistry.getArguments().getString(it) }
        assumeTrue("No pairing code was given.", codes.isNotEmpty())
        val context = contextWithNetwork()
        val store = PcStore(context)
        val pairing = Pairing(context)

        // On the thread of the screen, where Android forbids every kind of network traffic.
        runBlocking(Dispatchers.Main) {
            val pcs = codes.map { Base64.getUrlDecoder().decode(it).decodeToString() }.map { text ->
                val paired = pairing.pair(text)
                assertTrue("$paired", paired == Outcome.PAIRED || paired == Outcome.PAIRED_WITHOUT_FINGER)
                assertEquals("A code works once.", Outcome.CODE_EXPIRED, pairing.pair(text))
                store.load(store.shown!!)!!
            }
            assertEquals("Every computer has its own place.", codes.size, pcs.distinctBy { it.id }.size)

            for (pc in pcs) {
                val remote = PcRemote(context, pc.id)
                store.save(pc.copy(useFinger = false))
                // Still works after the refused second pairing above.
                waitFor(remote, PcStatus.LOCKED)
                assertEquals(Outcome.UNLOCKED, remote.unlock(wakeFirst = false) {})
                assertEquals(PcStatus.OPEN, remote.check().status)
                assertEquals(setOf(PcRequest.LOCK, PcRequest.SLEEP, PcRequest.SHUT_DOWN), remote.check().can)
                // Long before the server would do that by itself.
                assertEquals(Outcome.LOCKED, remote.tell(PowerAction.LOCK) {})
                assertEquals(PcStatus.LOCKED, remote.check().status)
                store.save(store.load(pc.id)!!.copy(useFinger = pc.useFinger))
            }
        }
    }

    private suspend fun waitFor(remote: PcRemote, status: PcStatus) {
        repeat(20) {
            if (remote.check().status == status) return
            delay(500)
        }
        assertEquals(status, remote.check().status)
    }
}
