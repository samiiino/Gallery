package com.samiiino.gallery

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.samiiino.gallery.library.HiddenMedia
import com.samiiino.gallery.preferences.PreferenceStore
import com.samiiino.gallery.tools.DeviceItem
import com.samiiino.gallery.tools.MediaGrid
import com.samiiino.gallery.tools.TagStore
import com.samiiino.gallery.tools.Tagged
import com.samiiino.gallery.tools.queryDeviceMedia
import com.samiiino.gallery.tools.setToolContent
import com.samiiino.gallery.tools.visible
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Finds files by their labels and notes. */
@AndroidEntryPoint
class TagSearchActivity : AppCompatActivity() {
    @Inject lateinit var preferenceStore: PreferenceStore
    @Inject lateinit var hidden: HiddenMedia

    private var all by mutableStateOf(emptyList<DeviceItem>())
    private var tagged by mutableStateOf(emptyMap<String, Tagged>())
    private var text by mutableStateOf("")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setToolContent(preferenceStore, R.string.gallery_tags_search) {
            OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth(), singleLine = true,
                label = { Text(stringResource(R.string.gallery_tags_find)) })
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                tagged.values.flatMap { it.tags }.distinct().sorted().forEach { tag ->
                    FilterChip(selected = text == tag, onClick = { text = if (text == tag) "" else tag },
                        label = { Text(tag) })
                }
            }
            val wanted = text.trim()
            val found = all.filter { item ->
                val entry = tagged[item.uri.toString()] ?: return@filter false
                wanted.isEmpty() || entry.note.contains(wanted, true) || entry.tags.any { it.contains(wanted, true) }
            }
            if (tagged.isEmpty()) Text(stringResource(R.string.gallery_tags_none))
            MediaGrid(this@TagSearchActivity, found, Modifier.weight(1f).padding(top = 8.dp))
        }
    }

    override fun onResume() {
        super.onResume()
        tagged = TagStore(this).all()
        lifecycleScope.launch {
            all = withContext(Dispatchers.IO) { hidden.visible(queryDeviceMedia(this@TagSearchActivity)) }
        }
    }
}
