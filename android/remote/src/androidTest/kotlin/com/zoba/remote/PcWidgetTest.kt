package com.zoba.remote

import android.app.LocaleConfig
import android.content.res.Configuration
import android.os.Build
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.zoba.core.MacAddress
import com.zoba.home.Palette
import com.zoba.remote.data.Pc
import com.zoba.remote.data.PcLink
import com.zoba.remote.data.PcStore
import com.zoba.remote.widget.PcWidgets
import com.zoba.remote.widget.WidgetKind
import com.zoba.remote.widget.WidgetLook
import com.zoba.remote.widget.WidgetNote
import com.zoba.remote.widget.WidgetShape
import com.zoba.remote.widget.WidgetSize
import com.zoba.remote.widget.WidgetStyle
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PcWidgetTest {
    private val context = EmptyContext()
    private val store = PcStore(context)
    private val office = pc("Office", "02:00:00:00:00:01")
    private val home = pc("Home", "02:00:00:00:00:02")

    @After
    fun clear() = context.clear()

    @Test
    fun aWidgetKeepsItsComputer() {
        store.save(office)
        // It was on the home screen before there could be a second computer.
        assertEquals(office, PcWidgets.pcOf(context, WIDGET))
        store.save(home)
        assertEquals(office, PcWidgets.pcOf(context, WIDGET))

        assertNull("Nobody said which one this is for.", PcWidgets.pcOf(context, OTHER_WIDGET))
        PcWidgets.choose(context, WidgetKind.UNLOCK, OTHER_WIDGET, home.id, WidgetLook())
        assertEquals(home, PcWidgets.pcOf(context, OTHER_WIDGET))
    }

    @Test
    fun aWidgetOfARemovedComputerDoesNotTurnToAnotherOne() {
        store.save(office)
        store.save(home)
        PcWidgets.choose(context, WidgetKind.UNLOCK, WIDGET, office.id, WidgetLook())
        store.remove(office.id)
        assertNull(PcWidgets.pcOf(context, WIDGET))

        PcWidgets.forget(context, intArrayOf(WIDGET))
        assertEquals("A new widget may get the same number.", home, PcWidgets.pcOf(context, WIDGET))
    }

    @Test
    fun twoWidgetsNeverShareATap() {
        for (kind in WidgetKind.entries) {
            assertNotEquals("$kind", PcWidgets.tap(context, kind, WIDGET, office), PcWidgets.tap(context, kind, OTHER_WIDGET, home))
        }
    }

    @Test
    fun aWidgetKeepsItsLook() {
        store.save(office)
        val look = WidgetLook(WidgetShape.LEAF, Palette.ROSE, WidgetStyle.GLASS, showsName = false)
        PcWidgets.choose(context, WidgetKind.UNLOCK, WIDGET, office.id, look)
        assertEquals(look, PcWidgets.lookOf(context, WIDGET))
        assertEquals("It was placed before there were looks.", WidgetLook(), PcWidgets.lookOf(context, OTHER_WIDGET))
        assertEquals("The next one starts with the last choice.", look, PcWidgets.lookToChange(context, OTHER_WIDGET))

        PcWidgets.forget(context, intArrayOf(WIDGET))
        assertEquals("A new widget may get the same number.", WidgetLook(), PcWidgets.lookOf(context, WIDGET))
    }

    @Test
    fun aLookFromALaterVersionDoesNoHarm() =
        assertEquals(WidgetLook(style = WidgetStyle.SOFT), WidgetLook.read("STAR TURQUOISE SOFT true more"))

    @Test
    fun theLargestSizeThatFitsIsUsed() {
        val rooms = mapOf(
            (57 to 80) to WidgetSize.ICON, (92 to 110) to WidgetSize.ICON, (80 to 210) to WidgetSize.ICON, (0 to 0) to WidgetSize.ICON,
            (130 to 80) to WidgetSize.WIDE, (380 to 110) to WidgetSize.WIDE, (130 to 180) to WidgetSize.LARGE, (380 to 500) to WidgetSize.LARGE,
        )
        for ((room, size) in rooms) assertEquals("$room", size, WidgetSize.fitting(room.first, room.second))
    }

    /** The home screen draws a widget from a list of orders. One that it does not know leaves an error in place of the widget. */
    @Test
    fun everyWidgetCanBeDrawn() = InstrumentationRegistry.getInstrumentation().runOnMainSync {
        val all = WidgetShape.entries.map { WidgetLook(shape = it) } + Palette.all.map { WidgetLook(palette = it) } +
            WidgetStyle.entries.map { WidgetLook(style = it, palette = Palette.WALLPAPER) } + WidgetLook(showsName = false)
        for (kind in WidgetKind.entries) for (size in WidgetSize.entries) for (look in all) for (note in WidgetNote.entries + null) {
            val view = PcWidgets.face(context, kind, size, size.widths.last(), look, office, note).apply(context, FrameLayout(context))
            assertEquals("${context.getString(note?.text ?: kind.title)}, Office", view.contentDescription)
            val name = view.findViewById<TextView>(R.id.widget_name)
            // On an icon, a note takes the place of the name.
            val isShown = look.showsName && (size == WidgetSize.ICON || note == null)
            assertEquals("$kind $size $look $note", isShown, name.isVisible)
            if (isShown) assertEquals(if (note == null) "Office" else context.getString(note.text), name.text.toString())
        }
    }

    /**
     * Two columns are narrower on some phones, and the words are longer in some languages. Then a widget may have no words,
     * but not where two columns are as wide as on most phones.
     */
    @Test
    fun noLanguageBreaksItsWords() = InstrumentationRegistry.getInstrumentation().runOnMainSync {
        assumeTrue(Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
        val languages = LocaleConfig(context).supportedLocales!!
        val texts = WidgetNote.entries.map { it to null } + listOf(null, R.string.widget_open_app, R.string.widget_choose, R.string.widget_pair_first).map { null to it }
        val broken = (0 until languages.size()).flatMap { i ->
            val translated = context.createConfigurationContext(Configuration(context.resources.configuration).apply { setLocale(languages[i]) })
            WidgetKind.entries.flatMap { kind ->
                WidgetSize.entries.flatMap { size ->
                    size.widths.flatMap { width ->
                        texts.mapNotNull { (note, problem) ->
                            val view = PcWidgets.face(translated, kind, size, width, WidgetLook(), office, note, problem).apply(translated, FrameLayout(context))
                            val height = maxOf(size.minHeight, 80f)
                            view.measure(dp(width), dp(height))
                            val words = view.findViewById<TextView>(R.id.widget_action)
                            val isWhole = when (words) {
                                null -> size == WidgetSize.ICON || width < 150 || note != null || problem != null
                                else -> isWhole(words) && isWhole(view.findViewById(R.id.widget_name))
                            }
                            "${languages[i]} $size $width: ${words?.text}".takeUnless { isWhole }
                        }
                    }
                }
            }
        }.distinct()
        assertEquals("", broken.joinToString("\n"))
    }

    private fun dp(size: Float) =
        View.MeasureSpec.makeMeasureSpec((size * context.resources.displayMetrics.density).toInt(), View.MeasureSpec.EXACTLY)

    /** Whether all of it can be read, with no line that ends inside a word. Chinese and Japanese have no spaces to end at. */
    private fun isWhole(view: TextView): Boolean {
        if (!view.isVisible) return true
        val lines = view.layout
        return lines.height <= view.measuredHeight && (0 until lines.lineCount).all { line ->
            val end = lines.getLineEnd(line)
            lines.getEllipsisCount(line) == 0 && (end == view.text.length || view.text[end - 1].let { it in " -" || it > '\u2E80' })
        }
    }

    private fun pc(name: String, mac: String) =
        Pc(PcStore.newId(), name, MacAddress.parse(mac)!!, PcLink("192.168.1.20", 47820, "pin", "phone", "tag", hasFinger = true))

    private companion object {
        const val WIDGET = 1_000_001
        const val OTHER_WIDGET = 1_000_002
    }
}
