package com.zoba.remote

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.service.quicksettings.TileService
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.zoba.home.Updates
import com.zoba.home.ZobaTheme
import com.zoba.remote.ui.ZobaApp
import com.zoba.remote.widget.PcWidgets
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val model: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) showWanted(intent)
        Updates.of(this).start()
        setContent { ZobaTheme { ZobaApp(model) } }
        lifecycleScope.launch { repeatOnLifecycle(Lifecycle.State.STARTED) { model.watch() } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        showWanted(intent)
    }

    override fun onResume() {
        super.onResume()
        // The permission or the language may have been changed in the phone's settings meanwhile.
        PcWidgets.refresh(this)
    }

    private fun showWanted(intent: Intent) {
        intent.getStringExtra(EXTRA_PC)?.let(model::show)
        if (intent.action == TileService.ACTION_QS_TILE_PREFERENCES && model.screen != Screen.TILE) model.go(Screen.TILE)
    }

    companion object {
        /** @param pc the computer to show, or null for the one that was shown last. */
        fun intent(context: Context, pc: String?): Intent =
            Intent(context, MainActivity::class.java).putExtra(EXTRA_PC, pc).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}

/** The [com.zoba.remote.data.Pc.id] of the computer an intent is about. */
const val EXTRA_PC = "com.zoba.remote.extra.PC"
