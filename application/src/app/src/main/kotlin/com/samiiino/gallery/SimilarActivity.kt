package com.samiiino.gallery

import android.app.Activity
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.text.format.Formatter
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.samiiino.gallery.library.HiddenMedia
import com.samiiino.gallery.preferences.PreferenceStore
import com.samiiino.gallery.tools.DeviceItem
import com.samiiino.gallery.tools.Thumbnail
import com.samiiino.gallery.tools.loadSmall
import com.samiiino.gallery.tools.queryDeviceMedia
import com.samiiino.gallery.tools.setToolContent
import com.samiiino.gallery.tools.similarGroups
import com.samiiino.gallery.tools.sketch
import com.samiiino.gallery.tools.visible
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Photos that look nearly the same, such as several tries at one shot. */
@AndroidEntryPoint
class SimilarActivity : AppCompatActivity() {
    @Inject lateinit var preferenceStore: PreferenceStore
    @Inject lateinit var hidden: HiddenMedia

    private var groups by mutableStateOf<List<List<DeviceItem>>?>(null)
    private var chosen by mutableStateOf(emptySet<Uri>())
    private var read by mutableIntStateOf(0)
    private var total by mutableIntStateOf(0)

    private val confirm = registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        if (it.resultCode == Activity.RESULT_OK) {
            val gone = chosen.take(BATCH).toSet()
            groups = groups?.map { group -> group.filter { item -> item.uri !in gone } }?.filter { group -> group.size > 1 }
            chosen = chosen - gone
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setToolContent(preferenceStore, R.string.gallery_similar_title) {
            val found = groups
            if (found == null) {
                Column(Modifier.weight(1f).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Text(stringResource(R.string.gallery_cleaner_comparing, read, total), Modifier.padding(top = 8.dp))
                }
            } else {
                if (found.isEmpty()) Text(stringResource(R.string.gallery_similar_none))
                else OutlinedButton(onClick = {
                    // The largest file of each set is usually the sharpest.
                    chosen = found.flatMap { group -> group.sortedByDescending { it.size }.drop(1) }.mapTo(HashSet()) { it.uri }
                }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.gallery_similar_pick)) }
                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(found) { group ->
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            items(group, key = { it.uri.toString() }) { item ->
                                val picked = item.uri in chosen
                                Box(Modifier.size(132.dp).aspectRatio(1f).clickable {
                                    chosen = if (picked) chosen - item.uri else chosen + item.uri
                                }) {
                                    Thumbnail(item.uri, Modifier.matchParentSize())
                                    Checkbox(picked, null, Modifier.align(Alignment.TopEnd).padding(4.dp))
                                    Text(Formatter.formatShortFileSize(this@SimilarActivity, item.size),
                                        Modifier.align(Alignment.BottomStart).background(Color.Black.copy(alpha = 0.6f))
                                            .padding(horizontal = 4.dp),
                                        color = Color.White, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
                Button(onClick = ::trash, enabled = chosen.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    Text(stringResource(R.string.gallery_swipe_move, chosen.size))
                }
            }
        }
        lifecycleScope.launch {
            groups = withContext(Dispatchers.IO) {
                val photos = hidden.visible(queryDeviceMedia(this@SimilarActivity)).filter { !it.video }
                total = photos.size
                val sketches = photos.mapNotNull { item ->
                    ensureActive()
                    read++
                    loadSmall(this@SimilarActivity, item.uri, 96)?.let(::sketch)?.let { item to it }
                }
                similarGroups(sketches, DISTANCE)
            }
        }
    }

    private fun trash() {
        val batch = chosen.take(BATCH)
        if (batch.isEmpty()) return
        val request = MediaStore.createTrashRequest(contentResolver, batch, true)
        confirm.launch(IntentSenderRequest.Builder(request.intentSender).build())
    }

    private companion object {
        const val DISTANCE = 7
        const val BATCH = 500
    }
}
