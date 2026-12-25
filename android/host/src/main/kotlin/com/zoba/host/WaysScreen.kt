package com.zoba.host

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import com.zoba.core.HostAddress
import com.zoba.core.HostCode
import com.zoba.core.Relay
import com.zoba.core.Releases
import com.zoba.core.WayKind
import com.zoba.home.SettingRow
import com.zoba.home.TitleWithBack
import com.zoba.home.open
import com.zoba.home.title

/** The four ways to this phone from outside. One is enough, and phones try all that there are. */
@Composable
fun WaysFromOutside(host: Host, onOpen: (Page) -> Unit) {
    val context = LocalContext.current
    val ways by host.ways.collectAsState()
    val outside by host.outside.collectAsState()

    val nameState by host.nameState.collectAsState()
    val direct = if (outside.name.isEmpty()) R.string.direct_hint else nameState?.takeIf { it != NameState.KNOWN }?.text
    SettingRow(WayKind.DIRECT.title, direct?.let { stringResource(it) } ?: outside.name, isOn = direct == null) { onOpen(Page.DIRECT) }

    val isRelayUp by host.isRelayUp.collectAsState()
    val relay = if (outside.relay.isEmpty()) R.string.relay_hint else if (isRelayUp) R.string.relay_up else R.string.relay_down
    SettingRow(WayKind.RELAY.title, stringResource(relay), isOn = isRelayUp) { onOpen(Page.RELAY) }

    val tailscale = ways.find { it.kind == WayKind.TAILSCALE }?.shown
    SettingRow(WayKind.TAILSCALE.title, tailscale ?: stringResource(R.string.tailscale_hint), isOn = tailscale != null) {
        context.open("https://tailscale.com/download/android")
    }
    val vpn = ways.find { it.kind == WayKind.VPN }?.shown
    SettingRow(WayKind.VPN.title, vpn ?: stringResource(R.string.vpn_hint), isOn = vpn != null) {
        context.open(Intent(Settings.ACTION_VPN_SETTINGS))
    }
}

/** The router passes a port on to this phone, and nobody stands in between. */
@Composable
fun DirectPage(host: Host, onBack: () -> Unit) = WayPage(WayKind.DIRECT, onBack) {
    val context = LocalContext.current
    val ways by host.ways.collectAsState()
    val outside by host.outside.collectAsState()
    val nameState by host.nameState.collectAsState()
    var name by rememberSaveable { mutableStateOf(outside.name) }
    var token by rememberSaveable { mutableStateOf(outside.token) }
    val isValid = name.isBlank() || HostAddress.parse(name, HostCode.PORT) != null

    Paragraph(R.string.direct_what)
    Text(
        stringResource(R.string.direct_router, ways.find { it.kind == WayKind.HOME }?.shown ?: "?"),
        style = MaterialTheme.typography.bodyLarge,
    )
    Paragraph(R.string.direct_name)
    FilledTonalButton({ context.open(DuckDns.PAGE) }, Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.open_duckdns)) }
    AddressField(name, { name = it }, R.string.name, R.string.name_example, isValid)
    if (DuckDns.has(name.trim())) AddressField(token, { token = it }, R.string.token, R.string.token_hint, isValid = true)
    SaveButton(isValid, outside, outside.copy(name = name.trim(), token = token.trim()), host)
    if (outside.name.isNotEmpty()) {
        nameState?.let { Paragraph(it.text) }
        Paragraph(R.string.tell_phone)
    }
}

/** A program on the internet joins the two phones. It is in relay/, and Cloudflare runs it for nothing. */
@Composable
fun RelayPage(host: Host, onBack: () -> Unit) = WayPage(WayKind.RELAY, onBack) {
    val context = LocalContext.current
    val outside by host.outside.collectAsState()
    val isUp by host.isRelayUp.collectAsState()
    var address by rememberSaveable { mutableStateOf(outside.relay) }
    val isValid = address.isBlank() || Relay.parse(address) != null

    Paragraph(R.string.relay_what)
    Paragraph(R.string.relay_make)
    FilledTonalButton({ context.open(Releases.MAKE_RELAY) }, Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.relay_open)) }
    Paragraph(R.string.relay_type)
    AddressField(address, { address = it }, R.string.relay_address, R.string.relay_example, isValid)
    SaveButton(isValid, outside, outside.copy(relay = Relay.parse(address)?.toString().orEmpty()), host)
    if (outside.relay.isNotEmpty()) {
        Paragraph(if (isUp) R.string.relay_up else R.string.relay_down)
        Paragraph(R.string.tell_phone)
    }
}

private val NameState.text: Int
    get() = when (this) {
        NameState.KNOWN -> R.string.name_known
        NameState.REFUSED -> R.string.name_refused
        NameState.UNREACHABLE -> R.string.name_unreachable
    }

@Composable
private fun WayPage(way: WayKind, onBack: () -> Unit, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 12.dp)) {
        TitleWithBack(way.title, onBack)
        Column(Modifier.padding(horizontal = 24.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) { content() }
    }
}

@Composable
private fun AddressField(text: String, onChange: (String) -> Unit, label: Int, hint: Int, isValid: Boolean) = OutlinedTextField(
    value = text,
    onValueChange = onChange,
    label = { Text(stringResource(label)) },
    supportingText = { Text(stringResource(if (isValid) hint else R.string.not_an_address)) },
    isError = !isValid,
    singleLine = true,
    textStyle = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Ltr),
    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Uri),
    modifier = Modifier.fillMaxWidth(),
)

@Composable
private fun SaveButton(isValid: Boolean, before: Outside, now: Outside, host: Host) =
    Button({ host.save(now) }, Modifier.fillMaxWidth().heightIn(min = 52.dp), enabled = isValid && now != before) {
        Text(stringResource(R.string.save))
    }
