package com.zoba.remote

import android.content.Context
import androidx.core.content.edit
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.zoba.core.MacAddress
import com.zoba.remote.data.Pc
import com.zoba.remote.data.PcLink
import com.zoba.remote.data.PcStore
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PcStoreTest {
    private val context = EmptyContext()
    private val store = PcStore(context)

    @After
    fun clear() = context.clear()

    @Test
    fun aPhoneThatWasPairedBeforeVersion030StaysPaired() {
        // Exactly what 0.2.0 left on the disk.
        context.getSharedPreferences("pc", Context.MODE_PRIVATE).edit(commit = true) {
            putString("name", "Old PC")
            putString("mac", "00:1A:2B:3C:4D:5E")
            putString("host", "192.168.1.9")
            putInt("port", 47820)
            putString("pin", "pin")
            putString("phone_id", "phone")
            putString("key_tag", "tag")
            putBoolean("has_finger", true)
            putBoolean("use_finger", false)
        }

        val pc = store.loadAll().single()
        assertEquals(PcLink("192.168.1.9", 47820, "pin", "phone", "tag", hasFinger = true), pc.link)
        assertEquals("Old PC" to false, pc.name to pc.useFinger)

        val second = pc("Second", "02:00:00:00:00:02")
        store.save(second)
        assertEquals(listOf(pc, second), PcStore(context).loadAll())
    }

    @Test
    fun everyComputerKeepsItsOwnData() {
        assertEquals(emptyList<Pc>(), store.loadAll())
        val office = pc("Office", "02:00:00:00:00:01")
        val home = pc("Home", "02:00:00:00:00:02").copy(useFinger = false)
        store.save(office)
        store.save(home)

        store.moved(home.id, "192.168.1.30")
        store.save(office.copy(name = "Work"))
        val moved = home.copy(link = home.link!!.copy(host = "192.168.1.30"))
        assertEquals(listOf(office.copy(name = "Work"), moved), PcStore(context).loadAll())

        store.remove(office.id)
        assertEquals(listOf(moved), PcStore(context).loadAll())
        assertNull(store.load(office.id))
        store.remove(home.id)
        assertEquals(emptyList<Pc>(), PcStore(context).loadAll())
    }

    private fun pc(name: String, mac: String) = Pc(
        PcStore.newId(), name, MacAddress.parse(mac)!!, PcLink("192.168.1.20", 47820, "pin of $name", "phone", "tag of $name", hasFinger = true),
    )
}
