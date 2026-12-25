package com.zoba.home

import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** The whole app changes at once, so it is its own preview. */
@Composable
fun LookPage(onBack: () -> Unit) {
    val look = Look.of(LocalContext.current)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 12.dp)) {
        TitleWithBack(stringResource(R.string.look), onBack)
        Column(Modifier.padding(horizontal = 24.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(28.dp)) {
            if (Look.canBeDarkAlone) {
                Choice(stringResource(R.string.brightness)) {
                    for (one in Brightness.entries) {
                        FilterChip(one == look.brightness, onClick = { look.use(one) }, label = { Text(stringResource(one.title)) })
                    }
                }
            }
            PaletteChoice(look.palette, look::use)
        }
    }
}

/**
 * A name, and under it the things to choose from.
 *
 * @param chosen the name of the chosen one, where the things themselves do not say it.
 */
@Composable
fun Choice(title: String, chosen: String? = null, options: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (chosen != null) Text(chosen, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        // Pictures stay in one line, and can be moved on a small screen. Words go on in the next line.
        if (chosen != null) {
            Row(Modifier.horizontalScroll(rememberScrollState()).selectableGroup(), Arrangement.spacedBy(4.dp)) { options() }
        } else {
            // Each chip brings room for a finger with it, so the lines need none between them.
            FlowRow(Modifier.selectableGroup(), Arrangement.spacedBy(8.dp)) { options() }
        }
    }
}

@Composable
fun PaletteChoice(chosen: Palette, onChoose: (Palette) -> Unit) = Choice(stringResource(R.string.color), stringResource(chosen.title)) {
    for (one in Palette.all) Swatch(one, one == chosen) { onChoose(one) }
}

@Composable
private fun Swatch(palette: Palette, isChosen: Boolean, onChoose: () -> Unit) {
    val name = stringResource(palette.title)
    // The wallpaper gives several colors, so that one shows two of them.
    val (color, other) = if (palette == Palette.WALLPAPER && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        dynamicLightColorScheme(LocalContext.current).let { it.primary to it.tertiary }
    } else {
        Color(palette.tone(45)).let { it to it }
    }
    val ring = MaterialTheme.colorScheme.onSurface
    val check = painterResource(R.drawable.ic_check)
    Canvas(
        Modifier.size(48.dp).clip(CircleShape).selectable(isChosen, role = Role.RadioButton, onClick = onChoose)
            .semantics { contentDescription = name },
    ) {
        val radius = if (isChosen) 17.dp.toPx() else 20.dp.toPx()
        drawCircle(color, radius)
        drawArc(other, 45f, 180f, true, center - Offset(radius, radius), Size(radius * 2, radius * 2))
        if (isChosen) {
            drawCircle(ring, 21.dp.toPx(), style = Stroke(2.dp.toPx()))
            val side = 20.dp.toPx()
            translate(center.x - side / 2, center.y - side / 2) { with(check) { draw(Size(side, side)) } }
        }
    }
}
