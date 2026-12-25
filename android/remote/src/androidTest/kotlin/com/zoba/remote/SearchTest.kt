package com.zoba.remote

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.zoba.core.PairingCode
import com.zoba.home.HomeNetwork
import com.zoba.home.PcFinder
import java.util.Base64
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Finds pc/tests/Zoba.DevServer without being told where it is. Needs `code`, as PcRemoteTest does. */
@RunWith(AndroidJUnit4::class)
class SearchTest {
    @Test
    fun findsTheComputer() = runBlocking {
        val text = InstrumentationRegistry.getArguments().getString("code")
        assumeTrue("No pairing code was given.", text != null)
        val pc = PairingCode.parse(Base64.getUrlDecoder().decode(text).decodeToString())!!
        val home = HomeNetwork.find(contextWithNetwork())
        val start = System.nanoTime()
        val found = PcFinder.findAll(home, pc.port).filter { it.hasZoba }
        val seconds = (System.nanoTime() - start) / 1e9
        assertEquals(listOf(Triple(pc.pcName, pc.mac, pc.host)), found.map { Triple(it.name, it.mac, it.address) })
        assertTrue("It took $seconds seconds.", seconds < 5)
    }
}
