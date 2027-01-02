package com.samiiino.gallery

import android.net.Uri
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.samiiino.gallery.preferences.PreferenceStore
import com.samiiino.gallery.tools.TagStore
import com.samiiino.gallery.tools.Tagged
import com.samiiino.gallery.tools.Thumbnail
import com.samiiino.gallery.tools.chosenUris
import com.samiiino.gallery.tools.say
import com.samiiino.gallery.tools.setToolContent
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/** Labels the chosen files. With one file chosen it also keeps a note. */
@AndroidEntryPoint
class TagsActivity : AppCompatActivity() {
    @Inject lateinit var preferenceStore: PreferenceStore

    private var chosen by mutableStateOf(emptySet<String>())
    private var note by mutableStateOf("")
    private var typed by mutableStateOf("")
    private var known by mutableStateOf(emptyList<String>())

    @OptIn(ExperimentalLayoutApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val uris = intent.chosenUris()
        if (uris.isEmpty()) return finish()
        val store = TagStore(this)
        val before = uris.map { store.get(it.toString()) }
        // Only what every chosen file already has starts switched on.
        val shared = before.map { it.tags.toSet() }.reduce { a, b -> a intersect b }
        chosen = shared
        note = if (uris.size == 1) before.first().note else ""
        known = (listOf(getString(R.string.gallery_tags_receipts), getString(R.string.gallery_tags_college)) +
            store.all().values.flatMap { it.tags }).distinct().sorted()
        setToolContent(preferenceStore, R.string.gallery_tags_title) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                    uris.take(4).forEach { Thumbnail(it, Modifier.size(72.dp)) }
                    if (uris.size > 4) Text("+${uris.size - 4}", Modifier.padding(start = 8.dp))
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    known.forEach { tag ->
                        FilterChip(selected = tag in chosen,
                            onClick = { chosen = if (tag in chosen) chosen - tag else chosen + tag },
                            label = { Text(tag) })
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(typed, { typed = it.take(24) }, Modifier.weight(1f), singleLine = true,
                        label = { Text(stringResource(R.string.gallery_tags_new)) })
                    TextButton(onClick = ::addTyped, enabled = typed.isNotBlank()) {
                        Text(stringResource(R.string.gallery_tags_add))
                    }
                }
                if (uris.size == 1) OutlinedTextField(note, { note = it.take(500) }, Modifier.fillMaxWidth(),
                    minLines = 3, label = { Text(stringResource(R.string.gallery_tags_note)) })
            }
            Button(onClick = { save(store, uris, shared) }, Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                Text(stringResource(R.string.gallery_stitch_save))
            }
        }
    }

    private fun addTyped() {
        val tag = typed.trim()
        if (tag.isEmpty()) return
        if (tag !in known) known = known + tag
        chosen = chosen + tag
        typed = ""
    }

    private fun save(store: TagStore, uris: List<Uri>, shared: Set<String>) {
        addTyped()
        val removed = shared - chosen
        uris.forEach { uri ->
            val old = store.get(uri.toString())
            val tags = (old.tags.filterNot { it in removed } + chosen).distinct()
            store.set(uri.toString(), Tagged(tags, if (uris.size == 1) note.trim() else old.note))
        }
        say(R.string.gallery_tool_saved)
        finish()
    }
}
