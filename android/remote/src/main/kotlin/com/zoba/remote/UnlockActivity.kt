package com.zoba.remote

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.zoba.home.ZobaTheme
import com.zoba.remote.ui.UnlockCard

/** What the unlocking widgets open: a small card over the home screen, because only an app on screen may ask for a fingerprint. */
class UnlockActivity : ComponentActivity() {
    private val model: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // When this computer is not here any more, no other one is opened in its place.
        if (!model.open(intent.getStringExtra(EXTRA_PC))) return finish()
        val wakeFirst = intent.getBooleanExtra(EXTRA_WAKE_FIRST, false)
        if (savedInstanceState == null) model.unlock(wakeFirst)
        setContent { ZobaTheme { UnlockCard(model, onRetry = { model.unlock(wakeFirst) }, onClose = ::finish) } }
    }

    override fun onStop() {
        super.onStop()
        // Nobody is looking any more, so nothing should be unlocked any more either.
        if (!isChangingConfigurations) finish()
    }

    companion object {
        private const val EXTRA_WAKE_FIRST = "com.zoba.remote.extra.WAKE_FIRST"

        /** @param wakeFirst turns the computer on when it does not answer. */
        fun intent(context: Context, pc: String, wakeFirst: Boolean): Intent = Intent(context, UnlockActivity::class.java)
            .putExtra(EXTRA_PC, pc)
            .putExtra(EXTRA_WAKE_FIRST, wakeFirst)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
