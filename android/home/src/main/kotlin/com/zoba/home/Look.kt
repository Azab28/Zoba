package com.zoba.home

import android.app.UiModeManager
import android.content.Context
import android.os.Build
import androidx.annotation.ColorInt
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import androidx.core.graphics.ColorUtils

/** @property mode what Android calls it. */
enum class Brightness(@param:StringRes val title: Int, internal val mode: Int) {
    PHONE(R.string.brightness_phone, UiModeManager.MODE_NIGHT_AUTO),
    LIGHT(R.string.brightness_light, UiModeManager.MODE_NIGHT_NO),
    DARK(R.string.brightness_dark, UiModeManager.MODE_NIGHT_YES),

    /** Dark, on a background that uses no power on most screens. */
    BLACK(R.string.brightness_black, UiModeManager.MODE_NIGHT_YES),
}

/**
 * The colors to choose from, for an app and for each widget. One hue makes all the tones of a color, and
 * two tones that are 50 apart can always be read on each other.
 *
 * @property chroma how colorful it is.
 */
enum class Palette(@param:StringRes val title: Int, private val hue: Float, private val chroma: Float) {
    GREEN(R.string.color_green, 173f, 40f),
    BLUE(R.string.color_blue, 262f, 58f),
    VIOLET(R.string.color_violet, 304f, 52f),
    ROSE(R.string.color_rose, 6f, 58f),
    ORANGE(R.string.color_orange, 48f, 72f),
    GRAPHITE(R.string.color_graphite, 250f, 7f),

    /** Those that Android makes from the wallpaper. Nobody knows them before they are used. */
    WALLPAPER(R.string.color_wallpaper, 0f, 0f);

    /** @param tone from 0, which is black, to 100, which is white. */
    @ColorInt
    fun tone(tone: Int): Int = make(chroma, tone)

    /** The same with less color, for larger areas. */
    @ColorInt
    fun soft(tone: Int): Int = make(minOf(chroma, SOFT_CHROMA), tone)

    /** For backgrounds and plain text: gray, with a trace of the color. */
    @ColorInt
    fun gray(tone: Int): Int = make(minOf(chroma, GRAY_CHROMA), tone)

    private fun make(chroma: Float, tone: Int) = ColorUtils.M3HCTToColor(hue, chroma, tone.toFloat())

    companion object {
        private const val SOFT_CHROMA = 20f
        private const val GRAY_CHROMA = 5f

        /** Those that this phone has. */
        val all: List<Palette> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) entries else entries - WALLPAPER
    }
}

/** How the app looks. */
class Look private constructor(private val context: Context) {
    private val file = context.getSharedPreferences("look", Context.MODE_PRIVATE)

    var brightness by mutableStateOf(read<Brightness>("brightness") ?: Brightness.PHONE)
        private set

    var palette by mutableStateOf(read<Palette>("palette") ?: Palette.GREEN)
        private set

    fun use(brightness: Brightness) {
        this.brightness = brightness
        file.edit { putString("brightness", brightness.name) }
        // Android then gives the app its light or its dark side everywhere, also while it starts.
        if (canBeDarkAlone) context.getSystemService(UiModeManager::class.java).setApplicationNightMode(brightness.mode)
    }

    fun use(palette: Palette) {
        this.palette = palette
        file.edit { putString("palette", palette.name) }
    }

    private inline fun <reified T : Enum<T>> read(key: String): T? = enumValues<T>().find { it.name == file.getString(key, null) }

    companion object {
        /** Whether an app can be light or dark apart from the phone. On older phones it always follows the phone. */
        val canBeDarkAlone = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

        @Volatile
        private var one: Look? = null

        fun of(context: Context): Look = one ?: Look(context.applicationContext).also { one = it }
    }
}
