package com.samiiino.gallery.feature.settings

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.samiiino.gallery.design.GalleryGroupPosition
import com.samiiino.gallery.design.shape

private const val MAX_THEMES = 12

/** Whole looks kept by name, each applied with one tap. */
@Composable
internal fun SavedThemesSection(
    title: String,
    summary: String,
    enabled: Boolean,
    currentDesign: () -> String?,
    onApply: (String) -> Unit,
    position: GalleryGroupPosition,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val store = remember(context) { context.getSharedPreferences("gallery_themes", Context.MODE_PRIVATE) }
    var names by remember { mutableStateOf(store.all.keys.sorted()) }
    var naming by remember { mutableStateOf<String?>(null) }
    var removing by remember { mutableStateOf<String?>(null) }
    Surface(modifier = modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceContainer,
        shape = position.shape()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(summary, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                names.forEach { name ->
                    InputChip(
                        selected = false,
                        enabled = enabled,
                        onClick = { store.getString(name, null)?.let(onApply) },
                        label = { Text(name) },
                        trailingIcon = {
                            IconButton(onClick = { removing = name }) {
                                Icon(Icons.Filled.Close, stringResource(R.string.settings_theme_remove))
                            }
                        },
                    )
                }
            }
            FilledTonalButton(onClick = { naming = "" }, enabled = enabled && names.size < MAX_THEMES) {
                Text(stringResource(R.string.settings_theme_save))
            }
        }
    }
    naming?.let { name ->
        AlertDialog(
            onDismissRequest = { naming = null },
            title = { Text(stringResource(R.string.settings_theme_save)) },
            text = {
                OutlinedTextField(name, { naming = it.take(24) }, singleLine = true,
                    label = { Text(stringResource(R.string.settings_theme_name)) })
            },
            confirmButton = {
                TextButton(enabled = name.isNotBlank(), onClick = {
                    currentDesign()?.let { store.edit().putString(name.trim(), it).apply() }
                    names = store.all.keys.sorted()
                    naming = null
                }) { Text(stringResource(android.R.string.ok)) }
            },
            dismissButton = {
                TextButton(onClick = { naming = null }) { Text(stringResource(android.R.string.cancel)) }
            },
        )
    }
    removing?.let { name ->
        AlertDialog(
            onDismissRequest = { removing = null },
            title = { Text(stringResource(R.string.settings_theme_remove)) },
            text = { Text(name) },
            confirmButton = {
                TextButton(onClick = {
                    store.edit().remove(name).apply()
                    names = store.all.keys.sorted()
                    removing = null
                }) { Text(stringResource(android.R.string.ok)) }
            },
            dismissButton = {
                TextButton(onClick = { removing = null }) { Text(stringResource(android.R.string.cancel)) }
            },
        )
    }
}
