package com.zoba.remote.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.text.StaticLayout
import android.text.TextPaint
import android.util.SizeF
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.core.content.edit
import androidx.core.os.bundleOf
import com.zoba.home.LocalNetworkPermission
import com.zoba.home.Palette
import com.zoba.remote.EXTRA_PC
import com.zoba.remote.MainActivity
import com.zoba.remote.Outcome
import com.zoba.remote.R
import com.zoba.remote.UnlockActivity
import com.zoba.remote.data.Pc
import com.zoba.remote.data.PcStore
import com.zoba.remote.unlock.PcRemote
import java.text.BreakIterator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * What a widget does when it is tapped. Each kind is a receiver of its own, because the phone's list
 * of widgets has one entry for each receiver.
 *
 * @property needsLink whether the phone has to be paired with the computer.
 */
enum class WidgetKind(
    val receiver: Class<out PcWidget>, @param:StringRes val title: Int, @param:DrawableRes val symbol: Int, val needsLink: Boolean,
) {
    OPEN(OpenWidget::class.java, R.string.widget_open, R.drawable.ic_open, needsLink = true),
    WAKE(WakeWidget::class.java, R.string.widget_wake, R.drawable.ic_power, needsLink = false),
    UNLOCK(UnlockWidget::class.java, R.string.widget_unlock, R.drawable.ic_unlock, needsLink = true),
}

/** Turns the computer on when it is off, and unlocks it. */
class OpenWidget : PcWidget(WidgetKind.OPEN)

class WakeWidget : PcWidget(WidgetKind.WAKE)

class UnlockWidget : PcWidget(WidgetKind.UNLOCK)

/**
 * What a widget says for a moment, instead of what it does.
 *
 * @property symbol also for the widgets that show no words.
 */
enum class WidgetNote(@param:StringRes val text: Int, @param:DrawableRes val symbol: Int?) {
    SENDING(R.string.widget_sending, null),
    SENT(R.string.widget_sent, com.zoba.home.R.drawable.ic_check),
    NO_NETWORK(R.string.widget_no_network, R.drawable.ic_alert),
    FAILED(R.string.widget_failed, R.drawable.ic_alert),
}

/** A button on the home screen that does one thing to one computer. */
abstract class PcWidget(private val kind: WidgetKind) : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = ids.forEach { PcWidgets.draw(context, kind, it) }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) {
        // Newer phones have been given a widget for every size already.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) PcWidgets.draw(context, kind, id)
    }

    override fun onDeleted(context: Context, ids: IntArray) = PcWidgets.forget(context, ids)

    override fun onReceive(context: Context, intent: Intent) {
        val widget = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        when (intent.action) {
            PcWidgets.ACTION_WAKE -> wake(context, widget)
            PcWidgets.ACTION_PINNED -> intent.getStringExtra(EXTRA_PC)?.let {
                PcWidgets.choose(context, kind, widget, it, WidgetLook.read(intent.getStringExtra(PcWidgets.EXTRA_LOOK)))
                // To where it now is. See requestPin for why that cannot wait.
                context.startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            Intent.ACTION_LOCALE_CHANGED -> PcWidgets.refresh(context)
            else -> super.onReceive(context, intent)
        }
    }

    private fun wake(context: Context, widget: Int) {
        val pc = PcWidgets.pcOf(context, widget) ?: return PcWidgets.draw(context, kind, widget)
        PcWidgets.draw(context, kind, widget, WidgetNote.SENDING)
        // Finding the network takes at most 3 s, so this ends well inside the 10 s a receiver gets.
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                val note = when (PcRemote(context, pc.id).wake()) {
                    Outcome.WAKE_SENT, Outcome.WAKE_SENT_HERE -> WidgetNote.SENT
                    Outcome.NO_HOME_NETWORK -> WidgetNote.NO_NETWORK
                    else -> WidgetNote.FAILED
                }
                PcWidgets.draw(context, kind, widget, note)
                delay(NOTE_VISIBLE_MS)
            } finally {
                PcWidgets.draw(context, kind, widget)
                pending.finish()
            }
        }
    }

    private companion object {
        const val NOTE_VISIBLE_MS = 3_000L
    }
}

/** Draws the widgets, and remembers which computer each of them is for and how it looks. */
object PcWidgets {
    internal const val ACTION_WAKE = "com.zoba.remote.action.WAKE"
    internal const val ACTION_PINNED = "com.zoba.remote.action.PINNED"
    internal const val EXTRA_LOOK = "com.zoba.remote.extra.LOOK"

    fun refresh(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        for (kind in WidgetKind.entries) for (widget in manager.getAppWidgetIds(component(context, kind))) draw(context, kind, widget)
    }

    fun draw(context: Context, kind: WidgetKind, widget: Int, note: WidgetNote? = null) {
        val pc = pcOf(context, widget)
        val (problem, tap) = when {
            !LocalNetworkPermission.isGranted(context) || PcStore(context).loadAll().isEmpty() ->
                R.string.widget_open_app to app(context, widget, pc)
            pc == null -> R.string.widget_choose to activity(context, widget, WidgetActivity.intent(context, widget))
            kind.needsLink && pc.link == null -> R.string.widget_pair_first to app(context, widget, pc)
            else -> null to tap(context, kind, widget, pc)
        }
        val manager = AppWidgetManager.getInstance(context)
        fun face(size: WidgetSize, width: Float) = face(context, kind, size, width, lookOf(context, widget), pc, note, problem).apply {
            setOnClickPendingIntent(android.R.id.background, tap)
        }
        val views = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // The home screen itself takes the largest one that fits.
            RemoteViews(WidgetSize.entries.flatMap { size -> size.widths.map { SizeF(it, size.minHeight) to face(size, it) } }.toMap())
        } else {
            face(sizeOf(context, widget), manager.getAppWidgetOptions(widget).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH).toFloat())
        }
        manager.updateAppWidget(widget, views)
    }

    /**
     * The widget itself, without what a tap does. The app shows it while somebody designs one.
     *
     * @param width in dp, at least what it will have.
     * @param problem what has to be done before it can work, or null when it is ready.
     */
    fun face(
        context: Context, kind: WidgetKind, size: WidgetSize, width: Float, look: WidgetLook, pc: Pc?,
        note: WidgetNote? = null, @StringRes problem: Int? = null,
    ): RemoteViews {
        // The words always come from here: the home screen would use its own language, and this app may have another one.
        val action = context.getString(note?.text ?: problem ?: kind.title)
        val name = pc?.name?.ifBlank { null } ?: context.getString(R.string.pc_fallback_name)
        val letters = lettersFor(context, size, width, action)
        // Rather no words than broken ones: the symbol says what a tap does.
        if (letters == null && size != WidgetSize.ICON) return face(context, kind, WidgetSize.ICON, width, look, pc, note, problem)
        return RemoteViews(context.packageName, size.layout).apply {
            fun show(view: Int, isShown: Boolean) = setViewVisibility(view, if (isShown) View.VISIBLE else View.GONE)

            for (view in intArrayOf(R.id.widget_edge, R.id.widget_ground)) setImageViewResource(view, look.shape.picture)
            paint(context, R.id.widget_ground, COLOR, look.palette, look.style.ground)
            setInt(R.id.widget_ground, OPACITY, look.style.opacity)
            // The ground makes room for the edge, which lies under it.
            val edge = if (look.style.hasEdge) (EDGE_DP * context.resources.displayMetrics.density).toInt() else 0
            setViewPadding(R.id.widget_ground, edge, edge, edge, edge)
            show(R.id.widget_edge, look.style.hasEdge)
            paint(context, R.id.widget_edge, COLOR, look.palette, look.style.content)

            setImageViewResource(R.id.widget_symbol, note?.symbol ?: kind.symbol)
            paint(context, R.id.widget_symbol, COLOR, look.palette, look.style.content)
            setInt(R.id.widget_symbol, OPACITY, if (note == WidgetNote.SENDING || problem != null) 110 else 255)

            if (size == WidgetSize.ICON) {
                // There is room for one word, and the symbol says what a tap does.
                setTextViewText(R.id.widget_name, if (note != null || problem != null) action else name)
                // Without its name, it stays in line with the apps beside it.
                setViewVisibility(R.id.widget_name, if (look.showsName) View.VISIBLE else View.INVISIBLE)
            } else {
                setTextViewText(R.id.widget_action, action)
                setTextViewTextSize(R.id.widget_action, TypedValue.COMPLEX_UNIT_SP, letters!!)
                paint(context, R.id.widget_action, TEXT_COLOR, look.palette, look.style.content)
                setTextViewText(R.id.widget_name, name)
                paint(context, R.id.widget_name, TEXT_COLOR, look.palette, look.style.content)
                show(R.id.widget_name, look.showsName && note == null && pc != null)
            }
            setContentDescription(android.R.id.background, if (pc == null) action else "$action, $name")
        }
    }

    /** The largest that neither break a word of [text] nor need a third line for it. Null when they would be too small to read. */
    private fun lettersFor(context: Context, size: WidgetSize, width: Float, text: String): Float? {
        val metrics = context.resources.displayMetrics
        // One less, because the phone rounds every part of a layout by itself.
        val room = ((width - size.besideWords - 1) * metrics.density).toInt()
        val paint = TextPaint().apply { typeface = Typeface.DEFAULT_BOLD }
        val breaks = BreakIterator.getLineInstance(context.resources.configuration.locales[0]).apply { setText(text) }
        return generateSequence(size.letters) { it - 0.5f }.takeWhile { it >= SMALLEST_LETTERS }.firstOrNull { letters ->
            paint.textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, letters, metrics)
            val lines = StaticLayout.Builder.obtain(text, 0, text.length, paint, room).build()
            lines.lineCount <= 2 && (0 until lines.lineCount).all { breaks.isBoundary(lines.getLineEnd(it)) }
        }
    }

    /** From Android 12 on, the home screen follows the phone between day and night, and its wallpaper, by itself. */
    private fun RemoteViews.paint(context: Context, view: Int, method: String, palette: Palette, paint: Paint) = when {
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S -> {
            val isNight = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
            setInt(view, method, palette.run(if (isNight) paint.night else paint.day))
        }
        palette == Palette.WALLPAPER -> setColor(view, method, paint.fromWallpaper)
        else -> setColorInt(view, method, palette.run(paint.day), palette.run(paint.night))
    }

    /** The computer a widget is for, or null when nobody chose one yet or it was removed since. */
    fun pcOf(context: Context, widget: Int): Pc? {
        val pcs = PcStore(context).loadAll()
        val chosen = file(context).getString(widget.toString(), null)
            // Placed before there could be several computers, so it is for the only one.
            ?: return pcs.singleOrNull()?.also { pc -> file(context).edit(commit = true) { putString(widget.toString(), pc.id) } }
        return pcs.find { it.id == chosen }
    }

    fun lookOf(context: Context, widget: Int): WidgetLook = WidgetLook.read(file(context).getString(look(widget), null))

    /** What to start with when somebody chooses a look: the widget's own, or else the last one that was chosen for any. */
    fun lookToChange(context: Context, widget: Int?): WidgetLook =
        WidgetLook.read(file(context).run { getString(look(widget ?: 0), null) ?: getString(LAST_LOOK, null) })

    /** While the phone is held upright. */
    fun sizeOf(context: Context, widget: Int): WidgetSize {
        val room = AppWidgetManager.getInstance(context).getAppWidgetOptions(widget)
        return WidgetSize.fitting(room.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH), room.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT))
    }

    fun choose(context: Context, kind: WidgetKind, widget: Int, pc: String, look: WidgetLook) {
        file(context).edit(commit = true) {
            putString(widget.toString(), pc)
            putString(look(widget), look.toString())
            putString(LAST_LOOK, look.toString())
        }
        draw(context, kind, widget)
    }

    fun forget(context: Context, widgets: IntArray) = file(context).edit(commit = true) {
        for (widget in widgets) {
            remove(widget.toString())
            remove(look(widget))
        }
    }

    /** Null when it is not a widget of this app. */
    fun kindOf(context: Context, widget: Int): WidgetKind? {
        val provider = AppWidgetManager.getInstance(context).getAppWidgetInfo(widget)?.provider
        return WidgetKind.entries.find { component(context, it) == provider }
    }

    fun canPin(context: Context): Boolean = AppWidgetManager.getInstance(context).isRequestPinAppWidgetSupported

    /** Asks the home screen to add a widget for [pc]. It asks the person first. */
    fun requestPin(context: Context, kind: WidgetKind, size: WidgetSize, pc: Pc, look: WidgetLook) {
        val added = Intent(context, kind.receiver).setAction(ACTION_PINNED).putExtra(EXTRA_PC, pc.id).putExtra(EXTRA_LOOK, look.toString())
        // The system fills in which widget it became, so this one has to be mutable.
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        val preview = bundleOf(AppWidgetManager.EXTRA_APPWIDGET_PREVIEW to face(context, kind, size, size.widths.last(), look, pc))
        val manager = AppWidgetManager.getInstance(context)
        val provider = component(context, kind)
        // The home screen gives a new widget the size that its kind asks for. It looks that up when it makes room, and that
        // is when somebody goes there. So ACTION_PINNED goes there at once, before the next one can have another size.
        manager.updateAppWidgetProviderInfo(provider, size.key)
        manager.requestPinAppWidget(provider, preview, PendingIntent.getBroadcast(context, 0, added, flags))
    }

    /** What a tap does. Two widgets must never share one of these, or one would act on the other's computer. */
    internal fun tap(context: Context, kind: WidgetKind, widget: Int, pc: Pc): PendingIntent {
        if (kind != WidgetKind.WAKE) {
            return activity(context, widget, UnlockActivity.intent(context, pc.id, wakeFirst = kind == WidgetKind.OPEN))
        }
        val wake = Intent(context, kind.receiver)
            .setAction(ACTION_WAKE)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widget)
            .addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
        return PendingIntent.getBroadcast(context, widget, wake, FLAGS)
    }

    private fun app(context: Context, widget: Int, pc: Pc?) = activity(context, widget, MainActivity.intent(context, pc?.id))

    /** The widget's number keeps them apart: Android takes two that differ only in their extras for the same one. */
    private fun activity(context: Context, widget: Int, intent: Intent) = PendingIntent.getActivity(context, widget, intent, FLAGS)

    private const val FLAGS = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    private const val EDGE_DP = 2
    private const val SMALLEST_LETTERS = 10f
    private const val LAST_LOOK = "look"

    // What the views of a widget let others call.
    private const val COLOR = "setColorFilter"
    private const val OPACITY = "setImageAlpha"
    private const val TEXT_COLOR = "setTextColor"

    private fun look(widget: Int) = "look $widget"

    private fun file(context: Context) = context.applicationContext.getSharedPreferences("widgets", Context.MODE_PRIVATE)

    private fun component(context: Context, kind: WidgetKind) = ComponentName(context, kind.receiver)
}
