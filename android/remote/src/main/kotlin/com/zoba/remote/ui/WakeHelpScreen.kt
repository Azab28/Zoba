package com.zoba.remote.ui

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.zoba.core.PcRequest
import com.zoba.home.TitleWithBack
import com.zoba.remote.MainViewModel
import com.zoba.remote.R
import com.zoba.remote.data.Pc
import com.zoba.remote.unlock.PowerAction

/** One line of shared/wake-on-lan.txt. */
class BiosSetting(val maker: String, val key: String, val page: String, val name: String, val value: String)

/** By maker, in the order of the file. The last one is for all the others. */
fun readBiosSettings(context: Context): Map<String, List<BiosSetting>> =
    context.assets.open("wake-on-lan.txt").bufferedReader().useLines { lines ->
        lines.filter { it.isNotBlank() && !it.startsWith("#") }
            .map { it.split(" | ").let { (maker, key, page, name, value) -> BiosSetting(maker, key, page, name, value) } }
            .groupBy { it.maker }
    }

/** What a computer needs before the network can turn it on. It is here, because the BIOS leaves no room for it on the computer. */
@Composable
fun WakeHelpScreen(model: MainViewModel) {
    val context = LocalContext.current
    val makers = remember { readBiosSettings(context) }
    var maker by rememberSaveable { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 12.dp)) {
        TitleWithBack(stringResource(R.string.wake_help), model::back)
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            model.pc?.takeIf { it.link != null }?.let { WakeTest(it, model) }

            Heading(stringResource(R.string.wake_help_computer))
            Text(stringResource(R.string.wake_help_cable))
            Text(stringResource(R.string.wake_help_fast_startup))
            Text(stringResource(R.string.wake_help_card))

            Heading(stringResource(R.string.wake_help_bios))
            Text(stringResource(R.string.wake_help_maker))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (name in makers.keys) {
                    FilterChip(
                        selected = name == maker,
                        onClick = { maker = name },
                        label = { Text(if (name == makers.keys.last()) stringResource(R.string.wake_help_other_maker) else name) },
                    )
                }
            }
            makers[maker]?.let { settings ->
                Text(stringResource(R.string.wake_help_key, settings.first().key))
                settings.forEach { BiosSettingCard(it) }
                Text(stringResource(R.string.wake_help_names))
            }

            Heading(stringResource(R.string.wake_help_try))
            Text(stringResource(R.string.wake_help_light))
        }
    }
}

/**
 * Finds out whether the network or the computer itself is in the way. Only Zoba on the computer can say so,
 * which is why this is here for paired computers only.
 */
@Composable
private fun WakeTest(pc: Pc, model: MainViewModel) {
    val whenAllowed = rememberPermissionGate(model)
    val can = model.check?.can.orEmpty()
    var isAsking by remember { mutableStateOf(false) }
    Heading(stringResource(R.string.wake_test))
    Text(stringResource(R.string.wake_test_hint))
    FilledTonalButton(
        onClick = { whenAllowed(model::testSignal) },
        enabled = model.step == null,
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
    ) { Text(stringResource(R.string.wake_test_signal)) }
    Text(stringResource(R.string.wake_test_whole))
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        SmallButton(R.string.wake_test_sleep, model.step == null && PcRequest.SLEEP in can) {
            whenAllowed { model.testWaking(PowerAction.SLEEP) }
        }
        SmallButton(R.string.wake_test_off, model.step == null && PcRequest.SHUT_DOWN in can) { isAsking = true }
    }
    StatusText(model.step, model.outcome, idle = null, TextAlign.Start)
    if (isAsking) ShutDownDialog(pc, onDismiss = { isAsking = false }) { whenAllowed { model.testWaking(PowerAction.SHUT_DOWN) } }
}

@Composable
private fun Heading(text: String) = Text(
    text,
    style = MaterialTheme.typography.titleLarge,
    fontWeight = FontWeight.SemiBold,
    modifier = Modifier.padding(top = 12.dp),
)

@Composable
private fun BiosSettingCard(setting: BiosSetting) {
    Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text("${setting.name} = ${setting.value}", style = MaterialTheme.typography.titleMedium)
            Text(setting.page, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
