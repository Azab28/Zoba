package com.zoba.host

import android.graphics.Bitmap
import android.os.SystemClock
import android.text.format.DateUtils
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import com.zoba.home.AboutRow
import com.zoba.home.LanguageRow
import com.zoba.home.LookRow
import com.zoba.home.ReportRow
import com.zoba.home.UpdateNotice
import kotlinx.coroutines.delay

enum class Page { HOST, LOOK, ABOUT }

/**
 * The first page.
 *
 * @param isNetworkAllowed false when the owner refused the home network.
 * @param maySleep whether Android may put the host to sleep to save power.
 */
@Composable
fun HostScreen(
    host: Host, isNetworkAllowed: Boolean, maySleep: Boolean,
    onSwitch: (Boolean) -> Unit, onStayAwake: () -> Unit, onOpenSettings: () -> Unit, onOpen: (Page) -> Unit,
) {
    val state by host.state.collectAsState()
    val ways by host.ways.collectAsState()
    val code by host.code.collectAsState()
    val phones by host.phones.phones.collectAsState()

    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(vertical = 24.dp),
        ) {
            Column(Modifier.padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                Text(
                    stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.semantics { heading() },
                )
                UpdateNotice { onOpen(Page.ABOUT) }
                Paragraph(R.string.what)
                MainSwitch(state, onSwitch)

                if (!isNetworkAllowed) Notice(R.string.no_permission, R.string.open_settings, onOpenSettings)
                if (state == HostState.ON) {
                    WaysIn(ways)
                    code?.let { CodeCard(host, it, ways) }
                        ?: Button(host::openCode, Modifier.fillMaxWidth().heightIn(min = 52.dp), enabled = ways.isNotEmpty()) {
                            Text(stringResource(R.string.pair))
                        }
                    if (maySleep) Notice(R.string.may_sleep, R.string.stay_awake, onStayAwake)
                }

                if (phones.isNotEmpty()) Title(R.string.phones)
                for (phone in phones) PhoneRow(phone) { host.phones.remove(phone.id) }
            }
            Spacer(Modifier.height(20.dp))
            LookRow { onOpen(Page.LOOK) }
            LanguageRow()
            ReportRow()
            AboutRow { onOpen(Page.ABOUT) }
        }
    }
}

@Composable
private fun MainSwitch(state: HostState, onSwitch: (Boolean) -> Unit) {
    val isOn = state != HostState.OFF
    Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = MaterialTheme.shapes.large) {
        Row(
            Modifier.toggleable(isOn, role = Role.Switch, onValueChange = onSwitch).padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            val text = when (state) {
                HostState.OFF -> R.string.host_off
                HostState.ON -> R.string.host_on
                HostState.PORT_TAKEN -> R.string.host_port_taken
            }
            Text(stringResource(text), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            Switch(checked = isOn, onCheckedChange = null)
        }
    }
}

/** The addresses, and what is missing to be reached from outside. */
@Composable
private fun WaysIn(ways: List<Way>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Title(R.string.ways)
        for (way in ways) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    stringResource(if (way.isVpn) R.string.way_vpn else R.string.way_home),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f),
                )
                Text(way.address, style = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Ltr))
            }
        }
        if (ways.none { !it.isVpn }) {
            Text(stringResource(R.string.no_home), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyLarge)
        }
        if (ways.none { it.isVpn }) {
            Text(stringResource(R.string.no_vpn), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun CodeCard(host: Host, code: OpenCode, ways: List<Way>) {
    val text = remember(code, ways) { host.text(code, ways) }
    LaunchedEffect(code) {
        delay(code.end - SystemClock.elapsedRealtime())
        host.closeCode()
    }
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(R.string.scan_this), style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
        Image(
            remember(text) { qrCode(text) },
            contentDescription = stringResource(R.string.code),
            filterQuality = FilterQuality.None,
            modifier = Modifier.widthIn(max = 320.dp).fillMaxWidth().aspectRatio(1f),
        )
        TextButton(host::closeCode) { Text(stringResource(R.string.close_code)) }
    }
}

/** Black on white in the dark theme too, because not every scanner reads it the other way round. */
private fun qrCode(text: String): ImageBitmap {
    val code = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0)
    val pixels = IntArray(code.width * code.height) {
        if (code[it % code.width, it / code.width]) android.graphics.Color.BLACK else android.graphics.Color.WHITE
    }
    return Bitmap.createBitmap(pixels, code.width, code.height, Bitmap.Config.ARGB_8888).asImageBitmap()
}

@Composable
private fun PhoneRow(phone: PairedPhone, onRemove: () -> Unit) {
    var isAsking by rememberSaveable(phone.id) { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(phone.name, style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(R.string.last_used, DateUtils.getRelativeDateTimeString(
                    LocalContext.current, phone.used, DateUtils.MINUTE_IN_MILLIS, DateUtils.WEEK_IN_MILLIS, 0,
                )),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        TextButton({ isAsking = true }) { Text(stringResource(R.string.remove), color = MaterialTheme.colorScheme.error) }
    }
    if (isAsking) AlertDialog(
        onDismissRequest = { isAsking = false },
        title = { Text(stringResource(R.string.remove_title, phone.name)) },
        text = { Text(stringResource(R.string.remove_text)) },
        confirmButton = { TextButton(onRemove) { Text(stringResource(R.string.remove), color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton({ isAsking = false }) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Something that stands in the way, and the button that solves it. */
@Composable
private fun Notice(text: Int, button: Int, onClick: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.large) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Paragraph(text)
            FilledTonalButton(onClick, Modifier.heightIn(min = 48.dp)) { Text(stringResource(button)) }
        }
    }
}

@Composable
private fun Title(text: Int) =
    Text(stringResource(text), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })

@Composable
private fun Paragraph(text: Int) = Text(stringResource(text), style = MaterialTheme.typography.bodyLarge)
