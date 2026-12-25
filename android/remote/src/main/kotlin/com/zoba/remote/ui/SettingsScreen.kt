package com.zoba.remote.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.zoba.home.AboutRow
import com.zoba.home.LanguageRow
import com.zoba.home.LookRow
import com.zoba.home.ReportRow
import com.zoba.home.SettingRow
import com.zoba.home.TitleWithBack
import com.zoba.remote.MainViewModel
import com.zoba.remote.R
import com.zoba.remote.Screen

@Composable
fun SettingsScreen(model: MainViewModel) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 12.dp)) {
        TitleWithBack(stringResource(R.string.settings), model::back)
        if (model.pc != null) {
            SettingRow(stringResource(R.string.add_pc), stringResource(R.string.add_pc_hint)) { model.go(Screen.ADD) }
        }
        SettingRow(stringResource(R.string.host), model.host?.name ?: stringResource(R.string.host_hint)) { model.go(Screen.HOST) }
        if (model.pcs.any { it.link != null }) {
            SettingRow(stringResource(R.string.tile), stringResource(R.string.tile_hint)) { model.go(Screen.TILE) }
        }
        LookRow { model.go(Screen.LOOK) }
        LanguageRow()
        SettingRow(stringResource(R.string.wake_help), stringResource(R.string.wake_help_detail)) { model.go(Screen.WAKE_HELP) }
        ReportRow()
        AboutRow { model.go(Screen.ABOUT) }
    }
}
