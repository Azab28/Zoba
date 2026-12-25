package com.zoba.remote.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.zoba.home.ZobaTheme
import com.zoba.remote.data.PcStore
import com.zoba.remote.ui.WidgetPage

/**
 * Asks which computer a widget is for and how it should look. The home screen opens it when the widget is
 * added or changed, and the widget itself when its computer was removed.
 */
class WidgetActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val widget = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        val answer = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widget)
        // Without an answer the home screen takes a new widget away again.
        setResult(RESULT_CANCELED, answer)
        // Any app can open this, but only for a widget that is really on a home screen.
        val kind = PcWidgets.kindOf(this, widget) ?: return finish()

        fun done() {
            setResult(RESULT_OK, answer)
            finish()
        }

        val all = PcStore(this).loadAll()
        // With no computer yet, there is nothing to choose. The widget then opens the app.
        if (all.isEmpty()) {
            PcWidgets.draw(this, kind, widget)
            return done()
        }
        val pcs = all.filter { it.link != null || !kind.needsLink }.ifEmpty { all }
        setContent {
            ZobaTheme {
                Surface(Modifier.fillMaxSize()) {
                    Box(Modifier.safeDrawingPadding()) {
                        WidgetPage(
                            pcs, PcWidgets.pcOf(this@WidgetActivity, widget), PcWidgets.lookToChange(this@WidgetActivity, widget), kind,
                            PcWidgets.sizeOf(this@WidgetActivity, widget), onBack = ::finish,
                        ) { choice ->
                            PcWidgets.choose(this@WidgetActivity, kind, widget, choice.pc.id, choice.look)
                            done()
                        }
                    }
                }
            }
        }
    }

    companion object {
        fun intent(context: Context, widget: Int): Intent = Intent(context, WidgetActivity::class.java)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widget)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
