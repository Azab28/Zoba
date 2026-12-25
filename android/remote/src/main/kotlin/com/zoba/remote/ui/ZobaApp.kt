package com.zoba.remote.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.modifiers.TextAutoSizeLayoutScope
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.zoba.core.MacAddress
import com.zoba.home.AboutPage
import com.zoba.home.AskToNotify
import com.zoba.home.FoundPc
import com.zoba.home.LocalNetworkPermission
import com.zoba.home.LookPage
import com.zoba.home.SwitchRow
import com.zoba.home.UpdateNotice
import com.zoba.remote.MainViewModel
import com.zoba.remote.Outcome
import com.zoba.remote.R
import com.zoba.remote.Screen
import com.zoba.remote.data.Pc
import com.zoba.remote.unlock.PcCheck
import com.zoba.remote.unlock.PcStatus
import com.zoba.remote.unlock.PowerAction
import com.zoba.remote.unlock.Step
import com.zoba.remote.widget.PcWidgets
import com.zoba.remote.widget.WidgetSize

@Composable
fun ZobaApp(model: MainViewModel) {
    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Box(Modifier.safeDrawingPadding()) {
            BackHandler(enabled = model.canGoBack, onBack = model::back)
            when (model.screen) {
                Screen.HOME -> model.pc?.let { HomeScreen(it, model) }
                Screen.EDIT -> SetupScreen(model.pc, model)
                Screen.ADD -> SetupScreen(null, model)
                Screen.SETTINGS -> SettingsScreen(model)
                Screen.WAKE_HELP -> WakeHelpScreen(model)
                Screen.HOST -> HostScreen(model)
                Screen.WIDGET -> model.pc?.let { NewWidget(it, model::back) }
                Screen.TILE -> TileScreen(model)
                Screen.LOOK -> LookPage(model::back)
                Screen.ABOUT -> AboutPage(model::back)
            }
        }
    }
}

@Composable
private fun NewWidget(pc: Pc, onBack: () -> Unit) {
    val context = LocalContext.current
    WidgetPage(listOf(pc), pc, PcWidgets.lookToChange(context, null), placed = null, WidgetSize.ICON, onBack) {
        PcWidgets.requestPin(context, it.kind, it.size, it.pc, it.look)
    }
}

@Composable
private fun HomeScreen(pc: Pc, model: MainViewModel) {
    val context = LocalContext.current
    val paired = pc.link != null
    val whenAllowed = rememberPermissionGate(model)
    // What just happened matters more than what the computer reports in the background.
    val outcome = model.outcome ?: model.check?.problem
    AskToNotify()

    Column(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 12.dp)) {
        UpdateNotice(Modifier.padding(bottom = 8.dp)) { model.go(Screen.ABOUT) }
        if (model.pcs.size > 1) PcChips(model)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(pcName(pc), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                if (paired) PcStatusLine(model.check)
            }
            IconButton(onClick = { model.go(Screen.EDIT) }, enabled = model.step == null) {
                Icon(painterResource(R.drawable.ic_edit), stringResource(R.string.edit_pc))
            }
            SettingsButton(model)
        }

        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            PowerButton(
                label = stringResource(if (paired) R.string.wake_and_unlock else R.string.wake),
                busy = model.step != null,
            ) { whenAllowed { if (paired) model.unlock(wakeFirst = true) else model.wake() } }
            Spacer(Modifier.size(20.dp))
            if (paired) {
                Row(Modifier.widthIn(max = 360.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SmallButton(R.string.wake, model.step == null) { whenAllowed(model::wake) }
                    SmallButton(R.string.unlock, model.step == null) { whenAllowed { model.unlock(wakeFirst = false) } }
                }
                Spacer(Modifier.size(20.dp))
                PowerRow(pc, model, whenAllowed)
                Spacer(Modifier.size(20.dp))
            }
            StatusText(model.step, outcome, idle = if (paired) R.string.status_ready else R.string.status_idle)
            if (outcome == Outcome.NO_PERMISSION) {
                TextButton(onClick = {
                    context.startActivity(
                        Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", context.packageName, null),
                        ),
                    )
                }) { Text(stringResource(R.string.open_settings)) }
            }
            if (outcome == Outcome.DID_NOT_WAKE) {
                TextButton(onClick = { model.go(Screen.WAKE_HELP) }) { Text(stringResource(R.string.wake_help)) }
            }
        }

        when {
            !paired -> PairButton(model, whenAllowed)
            outcome?.needsPairing == true -> PairButton(model, whenAllowed, explain = false)
            else -> FingerSwitch(pc, model)
        }
        if (PcWidgets.canPin(context)) {
            TextButton(onClick = { model.go(Screen.WIDGET) }, Modifier.align(Alignment.CenterHorizontally)) { Text(stringResource(R.string.add_widget)) }
        }
    }
}

/** The other computers are one tap away. */
@Composable
private fun PcChips(model: MainViewModel) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (pc in model.pcs) {
            FilterChip(
                selected = pc.id == model.pc?.id,
                onClick = { model.show(pc.id) },
                enabled = model.step == null,
                label = { Text(pcName(pc), maxLines = 1) },
            )
        }
    }
}

@Composable
private fun SettingsButton(model: MainViewModel) {
    IconButton(onClick = { model.go(Screen.SETTINGS) }, enabled = model.step == null) {
        Icon(painterResource(R.drawable.ic_settings), stringResource(R.string.settings))
    }
}

/** Runs something that needs the home network, after asking for the permission when it is missing. */
@Composable
fun rememberPermissionGate(model: MainViewModel): (() -> Unit) -> Unit {
    val context = LocalContext.current
    var waiting by remember { mutableStateOf<(() -> Unit)?>(null) }
    val ask = rememberLauncherForActivityResult(RequestPermission()) { granted ->
        if (granted) waiting?.invoke() else model.failed(Outcome.NO_PERMISSION)
        waiting = null
    }
    return { action ->
        if (LocalNetworkPermission.isGranted(context)) {
            action()
        } else {
            waiting = action
            ask.launch(LocalNetworkPermission.NAME)
        }
    }
}

@Composable
private fun PcStatusLine(check: PcCheck?) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val color = when (check?.status) {
            PcStatus.LOCKED, PcStatus.OPEN -> MaterialTheme.colorScheme.primary
            PcStatus.OFFLINE, null -> MaterialTheme.colorScheme.outline
        }
        Box(Modifier.size(10.dp).background(color, CircleShape))
        Text(
            stringResource(check?.status?.text ?: R.string.pc_looking) +
                if (check?.isAway == true) stringResource(R.string.pc_through_host) else "",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PowerButton(label: String, busy: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        enabled = !busy,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(208.dp),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Box(Modifier.size(72.dp), contentAlignment = Alignment.Center) {
                if (busy) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.onPrimary)
                } else {
                    Icon(painterResource(R.drawable.ic_power), contentDescription = null, Modifier.size(64.dp))
                }
            }
            Spacer(Modifier.size(8.dp))
            val style = MaterialTheme.typography.headlineSmall
            Text(
                label,
                style = style.copy(lineHeight = 1.25.em, lineBreak = LineBreak.Heading.copy(wordBreak = LineBreak.WordBreak.Default)),
                autoSize = WholeWords(style.fontSize),
                maxLines = 2,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 30.dp),
            )
        }
    }
}

/** What the computer can be told while it is on. It keeps its place while it is off, so that nothing moves under a finger. */
@Composable
private fun PowerRow(pc: Pc, model: MainViewModel, whenAllowed: (() -> Unit) -> Unit) {
    val check = model.check
    var isAsking by remember { mutableStateOf(false) }
    Row(Modifier.widthIn(max = 360.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (action in PowerAction.entries) {
            // A computer that cannot do anything has an old version, and hears about that when it is asked.
            val isPossible = check != null && check.status != PcStatus.OFFLINE && (check.can.isEmpty() || action.request in check.can) &&
                !(action == PowerAction.LOCK && check.status == PcStatus.LOCKED)
            ActionButton(action, isPossible && model.step == null) {
                if (action == PowerAction.SHUT_DOWN) isAsking = true else whenAllowed { model.tell(action) }
            }
        }
    }
    if (isAsking) ShutDownDialog(pc, onDismiss = { isAsking = false }) { whenAllowed { model.tell(PowerAction.SHUT_DOWN) } }
}

@Composable
private fun RowScope.ActionButton(action: PowerAction, enabled: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier
            .weight(1f)
            .clip(MaterialTheme.shapes.large)
            .clickable(enabled, role = Role.Button, onClick = onClick)
            .padding(vertical = 8.dp)
            .alpha(if (enabled) 1f else 0.38f),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(48.dp).background(colors.secondaryContainer, CircleShape), contentAlignment = Alignment.Center) {
            Icon(painterResource(action.symbol), contentDescription = null, Modifier.size(24.dp), tint = colors.onSecondaryContainer)
        }
        val style = MaterialTheme.typography.labelLarge
        Text(
            stringResource(action.title), style = style, color = colors.onSurfaceVariant, textAlign = TextAlign.Center,
            autoSize = WholeWords(style.fontSize), maxLines = 1,
        )
    }
}

/** Asks first: whatever is open on the computer is closed without a question there. */
@Composable
fun ShutDownDialog(pc: Pc, onDismiss: () -> Unit, onConfirm: () -> Unit) = AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.shut_down_question, pcName(pc))) },
    text = { Text(stringResource(R.string.shut_down_detail)) },
    confirmButton = {
        TextButton(onClick = {
            onDismiss()
            onConfirm()
        }) { Text(stringResource(R.string.shut_down), color = MaterialTheme.colorScheme.error) }
    },
    dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
)

@Composable
internal fun RowScope.SmallButton(@StringRes text: Int, enabled: Boolean, onClick: () -> Unit) {
    FilledTonalButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.weight(1f).heightIn(min = 52.dp),
    ) {
        val style = MaterialTheme.typography.titleMedium
        Text(stringResource(text), style = style, autoSize = WholeWords(style.fontSize), maxLines = 1)
    }
}

/** Makes a text smaller where one of its words would not fit in a line. Some languages have long ones. */
private data class WholeWords(private val largest: TextUnit) : TextAutoSize {
    override fun TextAutoSizeLayoutScope.getFontSize(constraints: Constraints, text: AnnotatedString): TextUnit =
        generateSequence(largest) { it * 0.95f }.first { size ->
            val layout = performLayout(constraints, text, size)
            size < 10.sp || !layout.hasVisualOverflow && layout.multiParagraph.minIntrinsicWidth <= constraints.maxWidth
        }
}

@Composable
private fun FingerSwitch(pc: Pc, model: MainViewModel) {
    val possible = pc.link?.hasFinger == true
    val detail = when {
        !possible -> R.string.use_finger_impossible
        pc.useFinger -> R.string.use_finger_on
        else -> R.string.use_finger_off
    }
    SwitchRow(
        stringResource(R.string.use_finger), stringResource(detail), pc.useFinger,
        enabled = possible && model.step == null, onSwitch = model::askForFinger,
    )
}

@Composable
private fun PairButton(model: MainViewModel, whenAllowed: (() -> Unit) -> Unit, explain: Boolean = true) {
    val context = LocalContext.current
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (explain) {
            Text(
                stringResource(R.string.pair_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Button(
            onClick = { whenAllowed { model.pair(context) } },
            enabled = model.step == null,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        ) { Text(stringResource(R.string.pair)) }
    }
}

/** What is going on, or how it ended, or [idle] when nothing has happened yet. */
@Composable
fun StatusText(step: Step?, outcome: Outcome?, @StringRes idle: Int?, align: TextAlign = TextAlign.Center) {
    val text = step?.text ?: outcome?.text ?: idle ?: return
    val isError = step == null && outcome != null && !outcome.isGood && outcome != Outcome.CANCELLED
    LocalView.current.keepScreenOn = step != null
    Text(
        text = stringResource(text),
        style = MaterialTheme.typography.bodyLarge,
        color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = align,
        modifier = Modifier
            .widthIn(max = 320.dp)
            .heightIn(min = 56.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
    )
}

@Composable
fun pcName(pc: Pc?): String = pc?.name?.ifBlank { null } ?: stringResource(R.string.pc_fallback_name)

@Composable
private fun SetupScreen(pc: Pc?, model: MainViewModel) {
    val isFirst = model.pcs.isEmpty()
    var name by rememberSaveable { mutableStateOf(pc?.name.orEmpty()) }
    var macText by rememberSaveable { mutableStateOf(pc?.mac?.toString().orEmpty()) }
    val mac = MacAddress.parse(macText)
    val whenAllowed = rememberPermissionGate(model)

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(if (pc == null && !isFirst) R.string.add_pc else R.string.setup_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            if (isFirst) SettingsButton(model)
        }
        PairButton(model, whenAllowed)
        if (pc == null) SearchButton(model, whenAllowed)
        StatusText(model.step, model.outcome, idle = null)
        for (one in model.found) FoundRow(one, model)
        HorizontalDivider()
        Text(stringResource(R.string.by_hand), style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text(stringResource(R.string.pc_name)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = macText,
            onValueChange = { macText = it },
            label = { Text(stringResource(R.string.mac_address)) },
            supportingText = {
                Text(stringResource(if (mac == null && macText.isNotBlank()) R.string.mac_invalid else R.string.mac_hint))
            },
            isError = mac == null && macText.isNotBlank(),
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Ltr),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Characters,
                autoCorrectEnabled = false,
                keyboardType = KeyboardType.Ascii,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        FilledTonalButton(
            onClick = { mac?.let { model.save(name.trim(), it) } },
            enabled = mac != null && model.step == null,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        ) { Text(stringResource(R.string.save)) }
        if (pc?.link != null) {
            TextButton(onClick = model::unpair, enabled = model.step == null, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.unpair), color = MaterialTheme.colorScheme.error)
            }
        }
        if (pc != null) RemoveButton(pc, model)
        if (model.canGoBack) {
            TextButton(onClick = model::back, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.cancel)) }
        }
    }
}

@Composable
private fun SearchButton(model: MainViewModel, whenAllowed: (() -> Unit) -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FilledTonalButton(
            onClick = { whenAllowed(model::search) },
            enabled = model.step == null,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        ) { Text(stringResource(R.string.search)) }
        Text(
            stringResource(R.string.search_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Adds the computer, or shows it when this phone already has it. */
@Composable
private fun FoundRow(found: FoundPc, model: MainViewModel) {
    val known = model.pcs.find { it.mac == found.mac }
    Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.medium) {
        Column(
            Modifier
                .fillMaxWidth()
                .clickable(enabled = model.step == null, role = Role.Button) {
                    if (known == null) model.save(found.name, found.mac) else model.show(known.id)
                }
                .padding(16.dp),
        ) {
            Text(found.name.ifBlank { found.address }, style = MaterialTheme.typography.titleMedium)
            val about = when {
                known != null -> R.string.found_known
                found.hasZoba -> R.string.found_with_zoba
                else -> null
            }
            Text(
                listOfNotNull(found.address, about?.let { stringResource(it) }).joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Asks first: the pairing and the widgets go with it. */
@Composable
private fun RemoveButton(pc: Pc, model: MainViewModel) {
    var asking by remember { mutableStateOf(false) }
    TextButton(onClick = { asking = true }, enabled = model.step == null, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.remove_pc), color = MaterialTheme.colorScheme.error)
    }
    if (asking) AlertDialog(
        onDismissRequest = { asking = false },
        title = { Text(stringResource(R.string.remove_pc_question, pcName(pc))) },
        text = { Text(stringResource(R.string.remove_pc_detail)) },
        confirmButton = {
            TextButton(onClick = model::remove) { Text(stringResource(R.string.remove), color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onClick = { asking = false }) { Text(stringResource(R.string.cancel)) } },
    )
}
