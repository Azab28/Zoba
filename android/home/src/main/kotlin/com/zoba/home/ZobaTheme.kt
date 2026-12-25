package com.zoba.home

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

/** The colors that the owner chose. */
@Composable
fun ZobaTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val look = Look.of(context)
    val isDark = isSystemInDarkTheme()
    val isFromWallpaper = look.palette == Palette.WALLPAPER && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val colors = remember(look.palette, look.brightness, isDark, context) {
        val colors = when {
            isFromWallpaper -> if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            isDark -> dark(look.palette)
            else -> light(look.palette)
        }
        if (isDark && look.brightness == Brightness.BLACK) colors.copy(background = Color.Black, surface = Color.Black) else colors
    }
    MaterialTheme(colorScheme = colors, content = content)
}

// Which tone goes where is how Material 3 does it.
private fun light(palette: Palette): ColorScheme {
    fun color(tone: Int) = Color(palette.tone(tone))
    fun soft(tone: Int) = Color(palette.soft(tone))
    fun gray(tone: Int) = Color(palette.gray(tone))
    return lightColorScheme(
        primary = color(40), onPrimary = color(100),
        primaryContainer = soft(90), onPrimaryContainer = soft(20),
        secondaryContainer = soft(90), onSecondaryContainer = soft(20),
        background = gray(97), onBackground = gray(11),
        surface = gray(97), onSurface = gray(11),
        surfaceVariant = gray(92), onSurfaceVariant = gray(40),
        surfaceContainerLow = gray(96), surfaceContainer = gray(94), surfaceContainerHigh = gray(92), surfaceContainerHighest = gray(90),
        outline = gray(70), outlineVariant = gray(84),
        inverseSurface = gray(20), inverseOnSurface = gray(95), inversePrimary = color(80),
        error = Color(0xFFB3261E),
    )
}

private fun dark(palette: Palette): ColorScheme {
    fun color(tone: Int) = Color(palette.tone(tone))
    fun soft(tone: Int) = Color(palette.soft(tone))
    fun gray(tone: Int) = Color(palette.gray(tone))
    return darkColorScheme(
        primary = color(80), onPrimary = color(20),
        primaryContainer = soft(28), onPrimaryContainer = soft(90),
        secondaryContainer = soft(28), onSecondaryContainer = soft(90),
        background = gray(6), onBackground = gray(91),
        surface = gray(6), onSurface = gray(91),
        surfaceVariant = gray(18), onSurfaceVariant = gray(72),
        surfaceContainerLow = gray(10), surfaceContainer = gray(13), surfaceContainerHigh = gray(17), surfaceContainerHighest = gray(22),
        outline = gray(45), outlineVariant = gray(26),
        inverseSurface = gray(90), inverseOnSurface = gray(20), inversePrimary = color(40),
        error = Color(0xFFFFB4AB),
    )
}
