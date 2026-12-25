package com.zoba.home

import android.Manifest.permission.POST_NOTIFICATIONS
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.app.NotificationCompat
import androidx.core.content.edit
import androidx.core.net.toUri
import com.zoba.core.Releases
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.concurrent.TimeUnit.DAYS

/** Knows whether there is a newer Zoba than this one, and says so. */
class Updates private constructor(private val context: Context) {
    private val file = context.getSharedPreferences("updates", Context.MODE_PRIVATE)

    val installed: String = context.packageManager.getPackageInfo(context.packageName, 0).versionName!!

    /** The newest version, or null when that is the installed one as far as anyone knows. */
    var newer by mutableStateOf(file.getString(NEWEST, null)?.takeIf(::isNewer))
        private set

    /** Whether to look for a newer one every day. */
    var isOn by mutableStateOf(file.getBoolean(ON, true))
        private set

    fun turn(on: Boolean) {
        file.edit { putBoolean(ON, on) }
        isOn = on
        start()
    }

    /** Sees to it that the phone looks for a newer version every day, also when nobody opens the app. */
    fun start() {
        if (newer == null) notifications().cancel(NOTIFICATION)
        val jobs = context.getSystemService(JobScheduler::class.java)
        if (!isOn) return jobs.cancel(JOB)
        if (jobs.getPendingJob(JOB) != null) return
        jobs.schedule(
            JobInfo.Builder(JOB, ComponentName(context, UpdateJob::class.java))
                .setPeriodic(DAYS.toMillis(1))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPersisted(true)
                .build(),
        )
    }

    /** @return false when GitHub could not be asked. */
    suspend fun look(project: String = Releases.PROJECT): Boolean {
        val newest = try {
            withContext(Dispatchers.IO) { Releases.newest(project) }
        } catch (_: IOException) {
            return false
        }
        file.edit { putString(NEWEST, newest) }
        newer = newest?.takeIf(::isNewer)
        return true
    }

    /** Shows a notification, but only once for each version. */
    fun tell() {
        val version = newer ?: return
        if (version == file.getString(TOLD, null) || !mayNotify()) return
        notifications().createNotificationChannel(
            NotificationChannel(CHANNEL, context.getString(R.string.update_channel), NotificationManager.IMPORTANCE_DEFAULT),
        )
        val download = PendingIntent.getActivity(context, 0, Intent(Intent.ACTION_VIEW, file(version).toUri()), PendingIntent.FLAG_IMMUTABLE)
        val everywhere = context.getString(R.string.update_everywhere)
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_update)
            .setContentTitle(context.getString(R.string.update_ready, version))
            .setContentText(everywhere)
            .setStyle(NotificationCompat.BigTextStyle().bigText(everywhere))
            .setContentIntent(download)
            .addAction(0, context.getString(R.string.update_download), download)
            .setAutoCancel(true)
            .build()
        notifications().notify(NOTIFICATION, notification)
        file.edit { putString(TOLD, version) }
    }

    /** Whether to ask for the permission to show notifications: once, and only on phones that want to be asked. */
    fun shouldAsk(): Boolean = isOn && !mayNotify() && !file.getBoolean(ASKED, false).also { file.edit { putBoolean(ASKED, true) } }

    /** Where this app itself is downloaded from. */
    fun file(version: String): String = Releases.apk(context.getString(R.string.release_file), version)

    private fun isNewer(version: String) = Releases.isNewer(version, installed)

    private fun mayNotify() =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || context.checkSelfPermission(POST_NOTIFICATIONS) == PERMISSION_GRANTED

    private fun notifications() = context.getSystemService(NotificationManager::class.java)

    companion object {
        private const val ON = "on"
        private const val NEWEST = "newest"
        private const val TOLD = "told"
        private const val ASKED = "asked"
        private const val CHANNEL = "updates"

        // The host has notification 1 for its service.
        private const val NOTIFICATION = 2
        private const val JOB = 1

        @Volatile
        private var one: Updates? = null

        fun of(context: Context): Updates = one ?: Updates(context.applicationContext).also { one = it }
    }
}

/** What the phone runs once a day. */
class UpdateJob : JobService() {
    private val scope = CoroutineScope(Dispatchers.Main)

    override fun onStartJob(params: JobParameters): Boolean {
        scope.launch {
            val updates = Updates.of(this@UpdateJob)
            if (updates.look()) updates.tell()
            jobFinished(params, false)
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        scope.cancel()
        return false
    }
}
