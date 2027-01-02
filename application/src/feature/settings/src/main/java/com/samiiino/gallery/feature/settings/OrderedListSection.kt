package com.samiiino.gallery.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.samiiino.gallery.design.GalleryGroupPosition
import com.samiiino.gallery.design.shape

internal val TAB_OPTIONS = listOf(
    "TIMELINE" to R.string.settings_tab_timeline,
    "ALBUMS" to R.string.settings_tab_albums,
    "FOLDERS" to R.string.settings_tab_folders,
    "MEMORIES" to R.string.settings_tab_memories,
    "TRASH" to R.string.settings_tab_trash,
)

internal val SELECTION_OPTIONS = listOf(
    "TRASH" to R.string.settings_action_trash,
    "SHARE" to R.string.settings_action_share,
    "FAVORITE" to R.string.settings_action_favorite,
    "COPY" to R.string.settings_action_copy,
    "MOVE" to R.string.settings_action_move,
    "HIDE" to R.string.settings_action_hide,
    "LOCK" to R.string.settings_action_lock,
    "DETAILS" to R.string.settings_action_details,
)

internal val VIEWER_MENU_OPTIONS = listOf(
    "SHARE" to R.string.settings_action_share,
    "EDIT" to R.string.settings_action_edit,
    "DETAILS" to R.string.settings_action_details,
    "FAVORITE" to R.string.settings_action_favorite,
    "SLIDESHOW" to R.string.settings_action_slideshow,
    "WALLPAPER" to R.string.settings_action_wallpaper,
    "MARKUP" to R.string.settings_action_markup,
    "TAGS" to R.string.settings_action_tags,
    "COPY" to R.string.settings_action_copy,
    "MOVE" to R.string.settings_action_move,
    "PIN" to R.string.settings_action_pin,
    "OPEN_IN_ALBUM" to R.string.settings_action_open_in_album,
    "HIDE" to R.string.settings_action_hide,
    "LOCK" to R.string.settings_action_lock,
    "TRASH" to R.string.settings_action_trash,
)

/** Switches items on and off and moves the shown ones up and down. */
@Composable
internal fun OrderedListSection(
    title: String,
    summary: String,
    options: List<Pair<String, Int>>,
    defaults: List<String>,
    saved: String,
    fixed: String?,
    maximum: Int,
    enabled: Boolean,
    onSave: (String) -> Unit,
    position: GalleryGroupPosition,
    modifier: Modifier = Modifier,
) {
    val labels = options.toMap()
    val shown = saved.split(',').filter { it in labels }.distinct().ifEmpty { defaults }
    val rows = shown + options.map { it.first }.filterNot { it in shown }
    fun save(next: List<String>) = onSave(if (next == defaults) "" else next.joinToString(","))
    fun move(index: Int, step: Int) = save(shown.toMutableList().apply { add(index + step, removeAt(index)) })
    Surface(modifier = modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceContainer,
        shape = position.shape()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(summary, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            rows.forEach { name ->
                val index = shown.indexOf(name)
                val on = index >= 0
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(labels.getValue(name)), Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyLarge)
                    IconButton(onClick = { move(index, -1) }, enabled = enabled && index > 0) {
                        Icon(Icons.Rounded.KeyboardArrowUp, stringResource(R.string.settings_move_up))
                    }
                    IconButton(onClick = { move(index, 1) }, enabled = enabled && on && index < shown.lastIndex) {
                        Icon(Icons.Rounded.KeyboardArrowDown, stringResource(R.string.settings_move_down))
                    }
                    Switch(
                        checked = on,
                        enabled = enabled && name != fixed &&
                            if (on) shown.size > 1 else shown.size < maximum,
                        onCheckedChange = { checked -> save(if (checked) shown + name else shown - name) },
                    )
                }
            }
            if (saved.isNotEmpty()) {
                TextButton(onClick = { onSave("") }, enabled = enabled) {
                    Text(stringResource(R.string.settings_reset_order))
                }
            }
        }
    }
}
