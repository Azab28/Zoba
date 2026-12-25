package com.zoba.remote.widget

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.core.content.edit
import com.zoba.remote.MainActivity
import com.zoba.remote.R
import com.zoba.remote.UnlockActivity
import com.zoba.remote.data.Pc
import com.zoba.remote.data.PcStore

/** The button among the phone's quick settings. It turns a computer on and unlocks it. */
class OpenTile : TileService() {
    override fun onStartListening() {
        val tile = qsTile ?: return
        tile.label = pcOf(this)?.name?.ifBlank { null } ?: getString(R.string.app_name)
        tile.subtitle = getString(R.string.widget_open)
        tile.contentDescription = "${tile.label}, ${tile.subtitle}"
        // It is a button and not a switch, so it never looks switched on.
        tile.state = Tile.STATE_INACTIVE
        tile.updateTile()
    }

    override fun onClick() {
        // Newer phones ask for the PIN by themselves before they open something. Asking twice opens nothing.
        val asksItself = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE
        if (isLocked && !asksItself) unlockAndRun(::open) else open()
    }

    private fun open() {
        // Without a computer to open, the app is where one can be paired.
        val intent = pcOf(this)?.let { UnlockActivity.intent(this, it.id, wakeFirst = true) } ?: MainActivity.intent(this, null)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            startActivityAndCollapse(PendingIntent.getActivity(this, NOT_A_WIDGET, intent, flags))
        } else {
            @Suppress("DEPRECATION", "StartActivityAndCollapseDeprecated")
            startActivityAndCollapse(intent)
        }
    }

    companion object {
        /** The widgets have numbers of their own, which keep what they open apart. */
        private const val NOT_A_WIDGET = -1
        private const val PC = "pc"

        fun component(context: Context) = ComponentName(context, OpenTile::class.java)

        /** The one that was chosen, or the first paired one while none was. A computer that is gone gets no replacement. */
        fun pcOf(context: Context): Pc? {
            val paired = PcStore(context).loadAll().filter { it.link != null }
            val chosen = file(context).getString(PC, null) ?: return paired.firstOrNull()
            return paired.find { it.id == chosen }
        }

        fun choose(context: Context, pc: String) = file(context).edit(commit = true) { putString(PC, pc) }

        private fun file(context: Context) = context.applicationContext.getSharedPreferences("tile", Context.MODE_PRIVATE)
    }
}
