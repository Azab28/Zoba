package com.zoba.remote.ui

import android.annotation.SuppressLint
import android.app.StatusBarManager
import android.content.Context
import android.graphics.drawable.Icon
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.zoba.home.Choice
import com.zoba.home.TitleWithBack
import com.zoba.remote.MainViewModel
import com.zoba.remote.R
import com.zoba.remote.widget.OpenTile

/** Puts Zoba among the phone's quick settings, and says for which computer. */
@Composable
fun TileScreen(model: MainViewModel) {
    val context = LocalContext.current
    val paired = model.pcs.filter { it.link != null }
    var pc by remember { mutableStateOf(OpenTile.pcOf(context)?.id) }
    var isThere by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 12.dp)) {
        TitleWithBack(stringResource(R.string.tile), model::back)
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(stringResource(R.string.tile_what), style = MaterialTheme.typography.bodyLarge)
            if (paired.size > 1) {
                Choice(stringResource(R.string.tile_which_pc)) {
                    for (one in paired) {
                        val choose = {
                            OpenTile.choose(context, one.id)
                            pc = one.id
                        }
                        FilterChip(one.id == pc, onClick = choose, label = { Text(pcName(one), maxLines = 1) })
                    }
                }
            }
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                Text(stringResource(R.string.tile_by_hand, stringResource(R.string.widget_open)), style = MaterialTheme.typography.bodyLarge)
            } else if (isThere) {
                Text(stringResource(R.string.tile_added), style = MaterialTheme.typography.bodyLarge)
            } else {
                Button(
                    onClick = { askForTile(context) { isThere = true } },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                ) { Text(stringResource(R.string.tile_add)) }
            }
        }
    }
}

/** The phone itself asks whether the button may be added. */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@SuppressLint("WrongConstant") // The answers of this call are not in Android's own list of status bar constants.
private fun askForTile(context: Context, onAdded: () -> Unit) =
    context.getSystemService(StatusBarManager::class.java).requestAddTileService(
        OpenTile.component(context), context.getString(R.string.widget_open), Icon.createWithResource(context, R.drawable.ic_open),
        context.mainExecutor,
    ) { answer ->
        if (answer == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED ||
            answer == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED
        ) onAdded()
    }
