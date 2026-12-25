package com.zoba.remote

import android.content.Context
import androidx.core.content.edit
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.zoba.core.HostWay
import com.zoba.remote.data.HostStore
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HostStoreTest {
    private val context = EmptyContext()

    @After
    fun clear() = context.clear()

    @Test
    fun keepsAHostThatWasPairedWithAnOlderVersion() {
        context.getSharedPreferences("host", Context.MODE_PRIVATE).edit(commit = true) {
            putString("name", "Old phone").putString("pin", "PIN").putInt("port", 47830).putString("phone_id", "ID").putString("key_tag", "TAG")
            putString("addresses", "192.168.1.30,100.64.0.7").putString("typed", "home.example.com:40000").putString("opens", "com.example.screen")
        }
        val old = HostStore(context).load()!!
        assertEquals(listOf("home 192.168.1.30:47830", "tailscale 100.64.0.7:47830"), old.ways.map { "$it" })
        assertEquals("direct home.example.com:40000", "${old.everyWay.last()}")

        val now = old.copy(ways = old.ways + HostWay.parse("relay https://relay.example.com/${"r".repeat(43)}")!!)
        HostStore(context).save(now)
        assertEquals(now, HostStore(context).load())
    }
}
