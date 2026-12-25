package com.zoba.home

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build

/** Android 17 blocks home-network traffic until the person allows it. Older versions never ask. */
object LocalNetworkPermission {
    const val NAME = Manifest.permission.ACCESS_LOCAL_NETWORK
    private const val ANDROID_17 = 37

    fun isGranted(context: Context): Boolean =
        Build.VERSION.SDK_INT < ANDROID_17 ||
            context.checkSelfPermission(NAME) == PackageManager.PERMISSION_GRANTED
}
