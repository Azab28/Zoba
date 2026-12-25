package com.zoba.home

import android.Manifest.permission.POST_NOTIFICATIONS
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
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
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zoba.core.Releases
import kotlinx.coroutines.launch

/** Which version this is, whether there is a newer one, and where the project is. */
@Composable
fun AboutPage(onBack: () -> Unit) {
    val context = LocalContext.current
    val updates = Updates.of(context)
    val askToNotify = rememberLauncherForActivityResult(RequestPermission()) {}
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 12.dp)) {
        TitleWithBack(stringResource(R.string.about), onBack)
        Column(Modifier.fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(context.appName, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
            Text(stringResource(R.string.version, updates.installed), style = MaterialTheme.typography.bodyLarge)
            Text(
                stringResource(R.string.designed_by, stringResource(R.string.designer)),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        UpdateCheck(updates, Modifier.padding(horizontal = 24.dp))
        SwitchRow(
            stringResource(R.string.update_tell), stringResource(R.string.update_tell_detail), updates.isOn,
            Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
        ) {
            updates.turn(it)
            if (it && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) askToNotify.launch(POST_NOTIFICATIONS)
        }
        SettingRow(stringResource(R.string.project), Releases.PROJECT.removePrefix("https://")) { context.open(Releases.PROJECT) }
        SettingRow(stringResource(R.string.all_versions), Releases.ALL.removePrefix("https://")) { context.open(Releases.ALL) }
    }
}

@Composable
private fun UpdateCheck(updates: Updates, modifier: Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isLooking by remember { mutableStateOf(false) }
    var answer by remember { mutableStateOf<Int?>(null) }
    val version = updates.newer
    if (version != null) {
        Surface(modifier, color = MaterialTheme.colorScheme.primaryContainer, shape = MaterialTheme.shapes.large) {
            Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.update_ready, version), style = MaterialTheme.typography.titleLarge)
                Text(stringResource(R.string.update_everywhere), style = MaterialTheme.typography.bodyMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                    Button({ context.open(updates.file(version)) }) { Text(stringResource(R.string.update_download)) }
                    TextButton({ context.open(Releases.page(version)) }) { Text(stringResource(R.string.update_new)) }
                }
            }
        }
        return
    }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FilledTonalButton(
            onClick = {
                isLooking = true
                scope.launch {
                    answer = if (updates.look()) R.string.update_none else R.string.update_failed
                    isLooking = false
                }
            },
            enabled = !isLooking,
            modifier = Modifier.heightIn(min = 48.dp),
        ) { Text(stringResource(if (isLooking) R.string.update_checking else R.string.update_check)) }
        answer?.takeIf { !isLooking }?.let {
            Text(
                stringResource(it),
                style = MaterialTheme.typography.bodyMedium,
                color = if (it == R.string.update_failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
}

/** For the first page: nothing at all, until there is a newer version. */
@Composable
fun UpdateNotice(modifier: Modifier = Modifier, onOpen: () -> Unit) {
    val version = Updates.of(LocalContext.current).newer ?: return
    Surface(onOpen, modifier, color = MaterialTheme.colorScheme.primaryContainer, shape = MaterialTheme.shapes.large) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.update_ready, version), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            Text(stringResource(R.string.update_new), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
    }
}

/** Asks once for the permission to show notifications. Without it, nobody hears of a new version outside the app. */
@Composable
fun AskToNotify() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val updates = Updates.of(LocalContext.current)
    val ask = rememberLauncherForActivityResult(RequestPermission()) {}
    LaunchedEffect(Unit) { if (updates.shouldAsk()) ask.launch(POST_NOTIFICATIONS) }
}
