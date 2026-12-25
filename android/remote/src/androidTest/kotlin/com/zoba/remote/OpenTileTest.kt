package com.zoba.remote

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.zoba.core.MacAddress
import com.zoba.remote.data.Pc
import com.zoba.remote.data.PcLink
import com.zoba.remote.data.PcStore
import com.zoba.remote.widget.OpenTile
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OpenTileTest {
    private val context = EmptyContext()
    private val store = PcStore(context)
    private val link = PcLink("192.0.2.1", 47820, "pin", "phone", "keys", hasFinger = true)
    private val office = Pc(PcStore.newId(), "Office", MacAddress.parse("02:00:00:00:00:01")!!, link)
    private val home = office.copy(id = PcStore.newId(), name = "Home")

    @After
    fun clear() = context.clear()

    @Test
    fun theButtonOpensTheChosenComputerAndNoOther() {
        store.save(office.copy(id = PcStore.newId(), link = null))
        assertNull("It cannot unlock a computer that is not paired.", OpenTile.pcOf(context))

        store.save(office)
        store.save(home)
        assertEquals("Nobody has chosen yet.", office, OpenTile.pcOf(context))
        OpenTile.choose(context, home.id)
        assertEquals(home, OpenTile.pcOf(context))

        store.remove(home.id)
        assertNull("Another one must not take its place.", OpenTile.pcOf(context))
    }
}
