package com.zoba.host

import android.Manifest
import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.zoba.home.AboutPage
import com.zoba.home.LocalNetworkPermission
import com.zoba.home.LookPage
import com.zoba.home.Updates
import com.zoba.home.ZobaTheme

class MainActivity : ComponentActivity() {
    /** False once the owner has refused it, until it is allowed after all. */
    private var isNetworkAllowed by mutableStateOf(true)
    private var maySleep by mutableStateOf(false)

    private val permissions = registerForActivityResult(RequestMultiplePermissions()) {
        isNetworkAllowed = LocalNetworkPermission.isGranted(this)
        // Notifications are up to the owner. The host works without them.
        if (isNetworkAllowed) set(true)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Updates.of(this).start()
        setContent {
            var page by rememberSaveable { mutableStateOf(Page.HOST) }
            BackHandler(enabled = page != Page.HOST) { page = Page.HOST }
            ZobaTheme {
                when (page) {
                    Page.HOST -> HostScreen(
                        host, isNetworkAllowed, maySleep,
                        onSwitch = { if (it) turnOn() else set(false) },
                        onStayAwake = ::askToStayAwake,
                        onOpenSettings = { open(Settings.ACTION_APPLICATION_DETAILS_SETTINGS) },
                        onOpen = { page = it },
                    )
                    Page.DIRECT -> OtherPage { DirectPage(host) { page = Page.HOST } }
                    Page.RELAY -> OtherPage { RelayPage(host) { page = Page.HOST } }
                    Page.LOOK -> OtherPage { LookPage { page = Page.HOST } }
                    Page.ABOUT -> OtherPage { AboutPage { page = Page.HOST } }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Either may have been changed in the phone's settings meanwhile.
        if (LocalNetworkPermission.isGranted(this)) isNetworkAllowed = true else if (host.isWanted) isNetworkAllowed = false
        maySleep = !getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName)
        // Android may have stopped it, for example after the app was closed by force.
        if (host.isWanted) HostService.follow(this)
    }

    private fun turnOn() {
        val missing = buildList {
            if (!LocalNetworkPermission.isGranted(this@MainActivity)) add(LocalNetworkPermission.NAME)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) add(Manifest.permission.POST_NOTIFICATIONS)
        }.filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isEmpty()) set(true) else permissions.launch(missing.toTypedArray())
    }

    private fun set(isOn: Boolean) {
        host.isWanted = isOn
        HostService.follow(this)
    }

    // The store that frowns on this does not carry the app, and a host that sleeps is of no use.
    @SuppressLint("BatteryLife")
    private fun askToStayAwake() = open(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)

    /** Opens one of the phone's own pages about this app. */
    private fun open(page: String) {
        val app = Uri.fromParts("package", packageName, null)
        try {
            startActivity(Intent(page, app))
        } catch (_: ActivityNotFoundException) {
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, app))
        }
    }
}

@Composable
private fun OtherPage(content: @Composable () -> Unit) = Surface(Modifier.fillMaxSize()) { Box(Modifier.safeDrawingPadding()) { content() } }
