package com.zoba.home

import android.content.Context
import android.os.Build
import android.provider.Settings

/** What the owner calls this phone. */
fun deviceName(context: Context): String =
    Settings.Global.getString(context.contentResolver, Settings.Global.DEVICE_NAME)?.ifBlank { null } ?: Build.MODEL
