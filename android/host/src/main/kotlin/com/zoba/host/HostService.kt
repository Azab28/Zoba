package com.zoba.host

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.wifi.WifiManager
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import com.zoba.core.HostCode
import com.zoba.core.HostServer
import com.zoba.core.HostSession
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Keeps the host answering while the phone's screen is off and the app is closed. */
class HostService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var awake: PowerManager.WakeLock
    private lateinit var wifi: WifiManager.WifiLock

    // This phone is on its charger, and it has to hear someone who comes at any time.
    @SuppressLint("WakelockTimeout")
    @Suppress("DEPRECATION") // The Wi-Fi mode that newer phones no longer need.
    override fun onCreate() {
        super.onCreate()
        awake = getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "zoba:host")
        wifi = getSystemService(WifiManager::class.java).createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "zoba:host")
        try {
            startForeground(NOTIFICATION, notification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)
        } catch (e: IllegalStateException) {
            // Android restarted the service by itself, and does not allow that any more.
            Log.w(TAG, "Not allowed to run", e)
            stopSelf()
            return
        }
        awake.acquire()
        wifi.acquire()
        scope.launch {
            try {
                ways(this@HostService).collect { host.ways.value = it }
            } finally {
                host.ways.value = emptyList()
            }
        }
        scope.launch { serve() }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onDestroy() {
        scope.cancel()
        host.closeCode()
        if (awake.isHeld) awake.release()
        if (wifi.isHeld) wifi.release()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private suspend fun serve() = try {
        while (true) {
            try {
                listen()
            } catch (e: IOException) {
                Log.w(TAG, "Port ${HostCode.PORT} is not free", e)
                host.state.value = HostState.PORT_TAKEN
            }
            delay(RETRY_MS)
        }
    } finally {
        host.state.value = HostState.OFF
    }

    /** Until the service ends. */
    private suspend fun listen() = coroutineScope {
        val server = HostServer(host.key.tls, HostSession(host), HostCode.PORT)
        // Undispatched, so that it closes the server even when the service has ended by now.
        val closer = launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                awaitCancellation()
            } finally {
                server.close()
            }
        }
        host.state.value = HostState.ON
        server.run()
        closer.cancel()
    }

    private fun notification(): Notification {
        val channel = NotificationChannel(CHANNEL, getString(R.string.notification_channel), NotificationManager.IMPORTANCE_LOW)
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_host)
            .setContentTitle(getString(R.string.notification_title))
            .setContentText(getString(R.string.notification_text))
            .setContentIntent(PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
            .setOngoing(true)
            .build()
    }

    companion object {
        private const val TAG = "HostService"
        private const val CHANNEL = "host"
        private const val NOTIFICATION = 1
        private const val RETRY_MS = 5_000L

        /** Starts or stops it, as the owner chose. */
        fun follow(context: Context) {
            val service = Intent(context, HostService::class.java)
            if (context.host.isWanted) context.startForegroundService(service) else context.stopService(service)
        }
    }
}

/** Brings the host back after the phone restarts or the app is updated. */
class StartReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) HostService.follow(context)
    }
}
