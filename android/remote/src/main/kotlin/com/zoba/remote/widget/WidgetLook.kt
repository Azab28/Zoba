package com.zoba.remote.widget

import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.annotation.LayoutRes
import androidx.annotation.StringRes
import com.zoba.home.Palette
import com.zoba.remote.R
import java.io.Serializable

enum class WidgetShape(@param:StringRes val title: Int, @param:DrawableRes val picture: Int) {
    ROUNDED(R.string.shape_rounded, R.drawable.widget_shape_rounded),
    CIRCLE(R.string.shape_circle, R.drawable.widget_shape_circle),
    SQUIRCLE(R.string.shape_squircle, R.drawable.widget_shape_squircle),
    SQUARE(R.string.shape_square, R.drawable.widget_shape_square),
    LEAF(R.string.shape_leaf, R.drawable.widget_shape_leaf),
    DROP(R.string.shape_drop, R.drawable.widget_shape_drop),
}

/**
 * How strongly a widget shows its color.
 *
 * @property ground what the shape is filled with.
 * @property content the symbol and the words on it.
 * @property opacity of the ground, up to 255.
 * @property hasEdge whether a line in the color of the content goes around the shape.
 */
enum class WidgetStyle(
    @param:StringRes val title: Int, val ground: Paint, val content: Paint, val opacity: Int = 255, val hasEdge: Boolean = false,
) {
    FILLED(R.string.style_filled, Paint(R.color.widget_accent, { tone(40) }), Paint(R.color.widget_on_accent, { tone(100) })),
    SOFT(R.string.style_soft, Paint(R.color.widget_soft, { soft(90) }, { soft(28) }), Paint(R.color.widget_on_soft, { tone(25) }, { soft(90) })),
    OUTLINE(
        R.string.style_outline, Paint(R.color.widget_ground, { gray(98) }, { gray(10) }), Paint(R.color.widget_line, { tone(40) }, { tone(80) }),
        hasEdge = true,
    ),
    GLASS(R.string.style_glass, Paint(R.color.widget_glass, { gray(10) }), Paint(R.color.widget_on_glass, { soft(95) }), opacity = 140),
}

/**
 * A color of a widget, whatever [Palette] it has.
 *
 * @property fromWallpaper the one for [Palette.WALLPAPER].
 */
class Paint(@param:ColorRes val fromWallpaper: Int, val day: Palette.() -> Int, val night: Palette.() -> Int = day)

/**
 * How much room a widget has.
 *
 * @property widths in dp, like [minHeight]. It is drawn for each of them, and the largest one that fits is used.
 * @property letters the size of its words in sp, where there is room for that.
 * @property besideWords in dp, what its layout keeps free or shows next to them.
 * @property key under which the manifest has what the home screen must know to add one of this size.
 */
enum class WidgetSize(
    val columns: Int, val rows: Int, val widths: List<Float>, val minHeight: Float, val letters: Float, val besideWords: Float,
    @param:LayoutRes val layout: Int, val key: String?,
) {
    ICON(1, 1, listOf(1f), 1f, 0f, 0f, R.layout.widget_icon, null),
    WIDE(2, 1, listOf(110f, 130f, 150f, 170f, 190f), 1f, 14f, 66f, R.layout.widget_wide, "com.zoba.remote.widget.2x1"),
    LARGE(2, 2, WIDE.widths, 150f, 17f, 28f, R.layout.widget_large, "com.zoba.remote.widget.2x2");

    companion object {
        fun fitting(width: Int, height: Int): WidgetSize = entries.last { width >= it.widths.first() && height >= it.minHeight || it == ICON }
    }
}

/** How one widget looks. The size is up to the home screen. */
data class WidgetLook(
    val shape: WidgetShape = WidgetShape.ROUNDED, val palette: Palette = Palette.GREEN,
    val style: WidgetStyle = WidgetStyle.FILLED, val showsName: Boolean = true,
) : Serializable {
    /** For [read]. */
    override fun toString() = "$shape $palette $style $showsName"

    companion object {
        /** What this version does not know becomes what a widget looks like when nobody chose. */
        fun read(text: String?): WidgetLook {
            val words = text.orEmpty().split(' ')
            val usual = WidgetLook()
            return WidgetLook(
                WidgetShape.entries.find { it.name in words } ?: usual.shape,
                Palette.all.find { it.name in words } ?: usual.palette,
                WidgetStyle.entries.find { it.name in words } ?: usual.style,
                "false" !in words,
            )
        }
    }
}
