package com.zoba.remote

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.zoba.remote.ui.readBiosSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WakeHelpTest {
    @Test
    fun everyMakerHasItsSettings() {
        val makers = readBiosSettings(InstrumentationRegistry.getInstrumentation().targetContext)
        assertEquals(listOf("ASUS", "MSI", "GIGABYTE", "ASRock", "Dell", "HP", "Lenovo", "Other"), makers.keys.toList())
        for ((maker, settings) in makers) {
            assertEquals("$maker opens with one key.", 1, settings.distinctBy { it.key }.size)
            assertEquals(maker, 2, settings.size)
            assertTrue(maker, settings.all { it.page.isNotBlank() && it.name.isNotBlank() && it.value.isNotBlank() })
        }
    }
}
