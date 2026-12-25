package com.zoba.remote.ui

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.zoba.remote.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** @property id its package name. */
class InstalledApp(val id: String, val name: String) {
    companion object {
        /** Null when it is not on this phone. */
        fun find(packages: PackageManager, id: String): InstalledApp? = try {
            InstalledApp(id, packages.getApplicationLabel(packages.getApplicationInfo(id, 0)).toString())
        } catch (_: PackageManager.NameNotFoundException) {
            null
        }

        /** Every other app that has an icon on the home screen. */
        fun all(context: Context): List<InstalledApp> =
            context.packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
                .map { it.activityInfo.packageName }.distinct().filter { it != context.packageName }
                .mapNotNull { find(context.packageManager, it) }.sortedBy { it.name.lowercase() }
    }
}

/** @param onChoose gets the package name of the app, or an empty text for none. */
@Composable
fun AppDialog(onDismiss: () -> Unit, onChoose: (String) -> Unit) {
    val context = LocalContext.current
    val apps by produceState(emptyList<InstalledApp>()) { value = withContext(Dispatchers.IO) { InstalledApp.all(context) } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.after_unlock_choose)) },
        text = {
            LazyColumn {
                item { AppRow(null, stringResource(R.string.after_unlock_nothing)) { onChoose("") } }
                items(apps, key = InstalledApp::id) { AppRow(it.id, it.name) { onChoose(it.id) } }
            }
        },
        confirmButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun AppRow(id: String?, name: String, onClick: () -> Unit) {
    val packages = LocalContext.current.packageManager
    val icon = remember(id) { id?.let { packages.getApplicationIcon(it).toBitmap(ICON_PIXELS, ICON_PIXELS).asImageBitmap() } }
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(36.dp)) { if (icon != null) Image(icon, contentDescription = null, Modifier.size(36.dp)) }
        Text(name, style = MaterialTheme.typography.bodyLarge)
    }
}

private const val ICON_PIXELS = 108
