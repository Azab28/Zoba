package com.zoba.host

import android.app.Application
import android.content.Context

class HostApp : Application() {
    /** One for the whole app: the service runs it and the screen shows it. */
    val host by lazy { Host(this) }
}

val Context.host: Host get() = (applicationContext as HostApp).host
