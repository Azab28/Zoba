package com.zoba.remote.ui

import android.widget.FrameLayout
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.drawable.toBitmap
import com.zoba.home.Choice
import com.zoba.home.PaletteChoice
import com.zoba.home.SwitchRow
import com.zoba.home.TitleWithBack
import com.zoba.remote.R
import com.zoba.remote.data.Pc
import com.zoba.remote.widget.PcWidgets
import com.zoba.remote.widget.WidgetKind
import com.zoba.remote.widget.WidgetLook
import com.zoba.remote.widget.WidgetShape
import com.zoba.remote.widget.WidgetSize
import com.zoba.remote.widget.WidgetStyle

/** What somebody chose on the [WidgetPage]. */
class WidgetChoice(val pc: Pc, val kind: WidgetKind, val size: WidgetSize, val look: WidgetLook)

/**
 * Everything about one widget, under a home screen that shows it.
 *
 * @param pcs the computers it can be for.
 * @param placed what it does, when it is on the home screen already. A new one is asked for that, and for its size.
 */
@Composable
fun WidgetPage(
    pcs: List<Pc>, firstPc: Pc?, firstLook: WidgetLook, placed: WidgetKind?, firstSize: WidgetSize, onBack: () -> Unit, onDone: (WidgetChoice) -> Unit,
) {
    var pcId by rememberSaveable { mutableStateOf((firstPc ?: pcs.first()).id) }
    val pc = pcs.find { it.id == pcId } ?: pcs.first()
    val kinds = WidgetKind.entries.filter { pc.link != null || !it.needsLink }
    var kind by rememberSaveable { mutableStateOf(placed ?: kinds.first()) }
    var size by rememberSaveable { mutableStateOf(firstSize) }
    var look by rememberSaveable { mutableStateOf(firstLook) }

    Column(Modifier.fillMaxSize().padding(vertical = 12.dp)) {
        TitleWithBack(stringResource(R.string.widget), onBack)
        HomeScreen(pc, kind, size, look, Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (pcs.size > 1) {
                Choice(stringResource(R.string.widget_which_pc)) {
                    for (one in pcs) FilterChip(one == pc, onClick = { pcId = one.id }, label = { Text(pcName(one), maxLines = 1) })
                }
            }
            if (placed == null) {
                Choice(stringResource(R.string.widget_kind)) {
                    for (one in kinds) {
                        FilterChip(
                            one == kind, onClick = { kind = one }, label = { Text(stringResource(one.title)) },
                            leadingIcon = { Icon(painterResource(one.symbol), contentDescription = null, Modifier.size(18.dp)) },
                        )
                    }
                }
                Column {
                    Choice(stringResource(R.string.widget_size)) {
                        for (one in WidgetSize.entries) {
                            FilterChip(one == size, onClick = { size = one }, label = { Text(stringResource(R.string.widget_cells, one.columns, one.rows)) })
                        }
                    }
                    Text(
                        stringResource(R.string.widget_size_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Choice(stringResource(R.string.widget_shape), stringResource(look.shape.title)) {
                for (one in WidgetShape.entries) ShapeButton(one, one == look.shape) { look = look.copy(shape = one) }
            }
            PaletteChoice(look.palette) { look = look.copy(palette = it) }
            Choice(stringResource(R.string.widget_style)) {
                for (one in WidgetStyle.entries) {
                    FilterChip(one == look.style, onClick = { look = look.copy(style = one) }, label = { Text(stringResource(one.title)) })
                }
            }
            SwitchRow(stringResource(R.string.widget_show_name), null, look.showsName) { look = look.copy(showsName = it) }
        }
        HorizontalDivider()
        Button(
            onClick = { onDone(WidgetChoice(pc, kind, size, look)) },
            modifier = Modifier.fillMaxWidth().padding(start = 24.dp, top = 12.dp, end = 24.dp).heightIn(min = 52.dp),
        ) { Text(stringResource(if (placed == null) R.string.widget_add else R.string.save)) }
    }
}

@Composable
private fun ShapeButton(shape: WidgetShape, isChosen: Boolean, onChoose: () -> Unit) {
    val resources = LocalResources.current
    val colors = MaterialTheme.colorScheme
    val picture = remember(shape, resources) { resources.getDrawable(shape.picture, null).toBitmap().asImageBitmap() }
    Image(
        picture, stringResource(shape.title),
        colorFilter = ColorFilter.tint(if (isChosen) colors.onSecondaryContainer else colors.outline),
        modifier = Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(if (isChosen) colors.secondaryContainer else Color.Transparent)
            .selectable(isChosen, role = Role.RadioButton, onClick = onChoose).padding(9.dp),
    )
}

/** Two rows of a home screen, with the real widget among apps that are only shadows. */
@Composable
private fun HomeScreen(pc: Pc, kind: WidgetKind, size: WidgetSize, look: WidgetLook, modifier: Modifier) {
    val context = LocalContext.current
    BoxWithConstraints(
        modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Brush.linearGradient(listOf(Color(0xFF2B3A4A), Color(0xFF6F6A86)))).padding(8.dp)
            // It is a picture. What it shows is said by the choices under it.
            .clearAndSetSemantics {},
    ) {
        val cell = maxWidth / COLUMNS
        Row {
            Column {
                val width = cell * size.columns - 8.dp
                AndroidView(
                    factory = ::FrameLayout,
                    modifier = Modifier.padding(4.dp).size(width, CELL_HEIGHT * size.rows - 8.dp),
                ) { frame ->
                    frame.removeAllViews()
                    frame.addView(PcWidgets.face(context, kind, size, width.value, look, pc).apply(context, frame))
                }
                if (size.rows < ROWS) Row { repeat(size.columns) { ShadowOfAnApp(cell) } }
            }
            repeat(COLUMNS - size.columns) { Column { repeat(ROWS) { ShadowOfAnApp(cell) } } }
        }
    }
}

@Composable
private fun ShadowOfAnApp(width: Dp) = Column(
    Modifier.size(width, CELL_HEIGHT),
    verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
    horizontalAlignment = Alignment.CenterHorizontally,
) {
    Box(Modifier.size(54.dp).background(Color.White.copy(alpha = 0.13f), RoundedCornerShape(15.dp)))
    Box(Modifier.size(34.dp, 6.dp).background(Color.White.copy(alpha = 0.13f), RoundedCornerShape(3.dp)))
}

private const val COLUMNS = 4
private const val ROWS = 2
private val CELL_HEIGHT = 90.dp
