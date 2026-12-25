package com.zoba.remote.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import com.zoba.core.HostAddress
import com.zoba.core.WayKind
import com.zoba.home.TitleWithBack
import com.zoba.home.title
import com.zoba.remote.MainViewModel
import com.zoba.remote.R
import com.zoba.remote.data.HostLink

/** The phone at home that this one goes through when it is somewhere else. */
@Composable
fun HostScreen(model: MainViewModel) {
    val host = model.host
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 12.dp)) {
        TitleWithBack(stringResource(R.string.host), model::back)
        Column(
            Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (host == null) NoHost(model) else PairedHost(host, model)
        }
    }
}

@Composable
private fun NoHost(model: MainViewModel) {
    Paragraph(R.string.host_what)
    Paragraph(R.string.host_install)
    Paragraph(R.string.host_ways)
    StatusText(model.step, model.outcome, idle = null, align = TextAlign.Start)
    PairHostButton(model)
}

@Composable
private fun PairedHost(host: HostLink, model: MainViewModel) {
    var typed by rememberSaveable(host.pin) { mutableStateOf(host.typed) }
    val isValid = typed.isBlank() || HostAddress.parse(typed, host.port) != null
    LaunchedEffect(host.phoneId) { model.checkHost() }

    Text(host.name, style = MaterialTheme.typography.titleLarge)
    StatusText(model.step, model.outcome, idle = null, align = TextAlign.Start)
    Text(stringResource(R.string.host_addresses), style = MaterialTheme.typography.titleMedium)
    for (way in host.everyWay) {
        WayRow(if (way in host.ways) way.kind.title else stringResource(R.string.host_typed), way.shown, model.answering?.contains(way))
    }
    if (host.everyWay.any { it.kind == WayKind.DIRECT && model.answering?.contains(it) == false }) Paragraph(R.string.way_direct_silent)
    OutlinedTextField(
        value = typed,
        onValueChange = { typed = it },
        label = { Text(stringResource(R.string.host_typed)) },
        supportingText = { Text(stringResource(if (isValid) R.string.host_typed_hint else R.string.host_typed_invalid)) },
        isError = !isValid,
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Ltr),
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Uri),
        modifier = Modifier.fillMaxWidth(),
    )
    FilledTonalButton(
        onClick = { model.saveHostAddress(typed) },
        enabled = isValid && model.step == null,
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
    ) { Text(stringResource(if (typed.trim() == host.typed) R.string.host_try else R.string.save)) }
    Paragraph(R.string.host_finger)
    AfterUnlock(host, model)
    PairHostButton(model)
    TextButton(onClick = model::removeHost, enabled = model.step == null, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.host_remove), color = MaterialTheme.colorScheme.error)
    }
}

/** @param answers null while nobody knows. */
@Composable
private fun WayRow(title: String, place: String, answers: Boolean?) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                place,
                style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Ltr),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (answers != null) Text(
            stringResource(if (answers) R.string.way_answers else R.string.way_silent),
            style = MaterialTheme.typography.bodyLarge,
            color = if (answers) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Somebody who unlocks a computer from outside wants to use it from there, and another app does that. */
@Composable
private fun AfterUnlock(host: HostLink, model: MainViewModel) {
    val packages = LocalContext.current.packageManager
    val name = remember(host.opens) { InstalledApp.find(packages, host.opens)?.name }
    var isChoosing by remember { mutableStateOf(false) }
    Text(stringResource(R.string.after_unlock), style = MaterialTheme.typography.titleMedium)
    Text(
        stringResource(R.string.after_unlock_hint),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    FilledTonalButton(onClick = { isChoosing = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
        Text(name ?: stringResource(R.string.after_unlock_nothing))
    }
    if (isChoosing) AppDialog(onDismiss = { isChoosing = false }) {
        model.chooseApp(it)
        isChoosing = false
    }
}

@Composable
private fun PairHostButton(model: MainViewModel) {
    val context = LocalContext.current
    val whenAllowed = rememberPermissionGate(model)
    val label = stringResource(if (model.host == null) R.string.host_pair else R.string.host_pair_again)
    val modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
    val onClick = { whenAllowed { model.pair(context) } }
    if (model.host == null) Button(onClick, modifier, enabled = model.step == null) { Text(label) }
    else TextButton(onClick, modifier, enabled = model.step == null) { Text(label) }
}

@Composable
private fun Paragraph(text: Int) = Text(stringResource(text), style = MaterialTheme.typography.bodyLarge)
