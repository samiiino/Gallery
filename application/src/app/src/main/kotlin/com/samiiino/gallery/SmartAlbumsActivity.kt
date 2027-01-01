package com.samiiino.gallery

import android.content.Context
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.samiiino.gallery.library.HiddenMedia
import com.samiiino.gallery.preferences.PreferenceStore
import com.samiiino.gallery.tools.DeviceItem
import com.samiiino.gallery.tools.MediaGrid
import com.samiiino.gallery.tools.Thumbnail
import com.samiiino.gallery.tools.queryDeviceMedia
import com.samiiino.gallery.tools.setToolContent
import com.samiiino.gallery.tools.visible
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** Albums that fill themselves from a rule. */
@AndroidEntryPoint
class SmartAlbumsActivity : AppCompatActivity() {
    @Inject lateinit var preferenceStore: PreferenceStore
    @Inject lateinit var hidden: HiddenMedia

    /** [kind] is 0 for anything, 1 for photos, 2 for videos. */
    private data class Rule(val name: String, val kind: Int = 0, val contains: String = "", val seconds: Int = 0,
        val megabytes: Int = 0, val days: Int = 0, val custom: Boolean = false) {
        fun matches(item: DeviceItem, now: Long): Boolean =
            (kind == 0 || item.video == (kind == 2)) &&
                (contains.isEmpty() || item.path.contains(contains, true) || item.bucketName.contains(contains, true)) &&
                (seconds == 0 || item.duration > seconds * 1000L) &&
                (megabytes == 0 || item.size > megabytes * 1_000_000L) &&
                (days == 0 || item.added * 1000 > now - days * 86_400_000L)
    }

    private var all by mutableStateOf<List<DeviceItem>>(emptyList())
    private var rules by mutableStateOf(emptyList<Rule>())
    private var open by mutableStateOf<Rule?>(null)
    private var creating by mutableStateOf(false)

    private val store by lazy { getSharedPreferences("gallery_smart_albums", Context.MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        rules = builtIn() + saved()
        setToolContent(preferenceStore, R.string.gallery_smart_title) {
            val now = System.currentTimeMillis()
            val current = open
            BackHandler(current != null) { open = null }
            if (current == null) {
                val contents = remember(all, rules) { rules.map { rule -> rule to all.filter { rule.matches(it, now) } } }
                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(contents) { (rule, found) ->
                        Row(Modifier.fillMaxWidth().clickable { open = rule }, verticalAlignment = Alignment.CenterVertically) {
                            found.firstOrNull()?.let { Thumbnail(it.uri, Modifier.size(64.dp)) }
                            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                Text(rule.name, style = MaterialTheme.typography.titleMedium)
                                Text(found.size.toString(), style = MaterialTheme.typography.bodySmall)
                            }
                            if (rule.custom) TextButton(onClick = { remove(rule) }) {
                                Text(stringResource(R.string.gallery_smart_remove))
                            }
                        }
                    }
                }
                Button(onClick = { creating = true }, Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    Text(stringResource(R.string.gallery_smart_new))
                }
            } else {
                Text(current.name, style = MaterialTheme.typography.titleMedium)
                val found = remember(all, current) { all.filter { current.matches(it, now) } }
                MediaGrid(this@SmartAlbumsActivity, found, Modifier.weight(1f).padding(top = 8.dp))
            }
            if (creating) Create()
        }
        lifecycleScope.launch { all = withContext(Dispatchers.IO) { hidden.visible(queryDeviceMedia(this@SmartAlbumsActivity)) } }
    }

    private fun builtIn(): List<Rule> = listOf(
        Rule(getString(R.string.gallery_smart_long_videos), kind = 2, seconds = 60),
        Rule("WhatsApp", contains = "WhatsApp"),
        Rule(getString(R.string.gallery_cleaner_screenshots), kind = 1, contains = "Screenshot"),
        Rule(getString(R.string.gallery_smart_camera), contains = "DCIM/Camera"),
        Rule(getString(R.string.gallery_smart_downloads), contains = "Download"),
        Rule(getString(R.string.gallery_smart_large), megabytes = 50),
        Rule(getString(R.string.gallery_smart_week), days = 7),
    )

    private fun saved(): List<Rule> = store.all.entries.sortedBy { it.key }.mapNotNull { (name, value) ->
        val json = runCatching { JSONObject(value as String) }.getOrNull() ?: return@mapNotNull null
        Rule(name, json.optInt("kind"), json.optString("contains"), json.optInt("seconds"), json.optInt("megabytes"),
            custom = true)
    }

    private fun remove(rule: Rule) {
        store.edit().remove(rule.name).apply()
        rules = builtIn() + saved()
    }

    @Composable
    private fun Create() {
        var name by remember { mutableStateOf("") }
        var kind by remember { mutableStateOf(0) }
        var contains by remember { mutableStateOf("") }
        var seconds by remember { mutableStateOf("") }
        var megabytes by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { creating = false },
            title = { Text(stringResource(R.string.gallery_smart_new)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(name, { name = it.take(30) }, singleLine = true,
                        label = { Text(stringResource(R.string.gallery_smart_name)) })
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(R.string.gallery_smart_any, R.string.gallery_year_photos, R.string.gallery_year_videos)
                            .forEachIndexed { index, label ->
                                FilterChip(selected = kind == index, onClick = { kind = index },
                                    label = { Text(stringResource(label)) })
                            }
                    }
                    OutlinedTextField(contains, { contains = it.take(40) }, singleLine = true,
                        label = { Text(stringResource(R.string.gallery_smart_folder)) })
                    OutlinedTextField(seconds, { seconds = it.filter(Char::isDigit).take(5) }, singleLine = true,
                        label = { Text(stringResource(R.string.gallery_smart_seconds)) })
                    OutlinedTextField(megabytes, { megabytes = it.filter(Char::isDigit).take(5) }, singleLine = true,
                        label = { Text(stringResource(R.string.gallery_smart_megabytes)) })
                }
            },
            confirmButton = {
                TextButton(enabled = name.isNotBlank(), onClick = {
                    store.edit().putString(name.trim(), JSONObject().put("kind", kind).put("contains", contains.trim())
                        .put("seconds", seconds.toIntOrNull() ?: 0).put("megabytes", megabytes.toIntOrNull() ?: 0)
                        .toString()).apply()
                    rules = builtIn() + saved()
                    creating = false
                }) { Text(stringResource(android.R.string.ok)) }
            },
            dismissButton = { TextButton(onClick = { creating = false }) { Text(stringResource(android.R.string.cancel)) } },
        )
    }
}
