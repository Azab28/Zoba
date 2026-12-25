package com.zoba.home

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.zoba.core.Releases
import com.zoba.core.WayKind

@Composable
fun TitleWithBack(title: String, onBack: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 12.dp)) {
        IconButton(onClick = onBack) { Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back)) }
        Text(
            title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.semantics { heading() },
        )
    }
}

/**
 * Something that opens when it is tapped.
 *
 * @param isOn whether [detail] says that it works, and not only what it is.
 */
@Composable
fun SettingRow(title: String, detail: String, isOn: Boolean = false, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).padding(horizontal = 24.dp, vertical = 14.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(
            detail,
            style = MaterialTheme.typography.bodyMedium,
            color = if (isOn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

val WayKind.title: String
    @Composable get() = when (this) {
        WayKind.HOME -> stringResource(R.string.way_home)
        WayKind.DIRECT -> stringResource(R.string.way_direct)
        WayKind.RELAY -> stringResource(R.string.way_relay)
        WayKind.TAILSCALE -> "Tailscale"
        WayKind.VPN -> stringResource(R.string.way_vpn)
    }

@Composable
fun SwitchRow(title: String, detail: String?, isOn: Boolean, modifier: Modifier = Modifier, enabled: Boolean = true, onSwitch: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().toggleable(isOn, enabled, Role.Switch, onValueChange = onSwitch).then(modifier).padding(vertical = 8.dp),
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (detail != null) Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = isOn, onCheckedChange = null, enabled = enabled)
    }
}

/** Opens the phone's own page for the language of this app. */
@Composable
fun LanguageRow() {
    // Older phones have no language setting for a single app, so there it speaks the phone's language.
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val context = LocalContext.current
    val language = LocalConfiguration.current.locales[0].let { it.getDisplayLanguage(it).replaceFirstChar { first -> first.titlecase(it) } }
    SettingRow(stringResource(R.string.language), language) {
        val app = "package:${context.packageName}".toUri()
        if (!context.open(Intent(Settings.ACTION_APP_LOCALE_SETTINGS, app))) {
            context.open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, app))
        }
    }
}

fun Context.open(page: String) = open(Intent(Intent.ACTION_VIEW, page.toUri()))

/** @return false when the phone has nothing that opens it. */
fun Context.open(intent: Intent): Boolean = try {
    startActivity(intent)
    true
} catch (_: ActivityNotFoundException) {
    false
}

@Composable
fun LookRow(onClick: () -> Unit) = SettingRow(stringResource(R.string.look), stringResource(R.string.look_hint), onClick = onClick)

@Composable
fun AboutRow(onClick: () -> Unit) {
    val updates = Updates.of(LocalContext.current)
    val detail = updates.newer?.let { stringResource(R.string.update_ready, it) } ?: stringResource(R.string.version, updates.installed)
    SettingRow(stringResource(R.string.about), detail, onClick = onClick)
}

/** Opens a form on GitHub that already says which version and which phone it is about. */
@Composable
fun ReportRow() {
    val context = LocalContext.current
    SettingRow(stringResource(R.string.report), stringResource(R.string.report_hint)) {
        val app = "${context.appName} ${Updates.of(context).installed}"
        context.open(Releases.report(app, "Android ${Build.VERSION.RELEASE}, ${Build.MANUFACTURER} ${Build.MODEL}"))
    }
}

internal val Context.appName: String get() = applicationInfo.loadLabel(packageManager).toString()
