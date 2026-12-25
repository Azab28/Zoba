package com.zoba.remote

import android.content.Context
import android.content.ContextWrapper
import androidx.test.platform.app.InstrumentationRegistry
import com.zoba.home.LocalNetworkPermission

/** The app's context, already allowed to use the home network. */
fun contextWithNetwork(): Context {
    val instrumentation = InstrumentationRegistry.getInstrumentation()
    val context = instrumentation.targetContext
    if (!LocalNetworkPermission.isGranted(context)) {
        instrumentation.uiAutomation.grantRuntimePermission(context.packageName, LocalNetworkPermission.NAME)
    }
    return context
}

/** Keeps its files apart from the app's own, so a test never touches a computer the phone is really paired with. */
class EmptyContext : ContextWrapper(InstrumentationRegistry.getInstrumentation().targetContext) {
    private val files = mutableSetOf<String>()

    override fun getApplicationContext(): Context = this
    override fun getSharedPreferences(name: String, mode: Int) = super.getSharedPreferences(own(name), mode)
    override fun deleteSharedPreferences(name: String) = super.deleteSharedPreferences(own(name))

    fun clear() = files.forEach { super.deleteSharedPreferences(it) }

    private fun own(name: String) = "test-$name".also(files::add)
}
