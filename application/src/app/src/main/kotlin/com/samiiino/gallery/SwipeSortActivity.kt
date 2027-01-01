package com.samiiino.gallery

import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.os.Bundle
import android.provider.MediaStore
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.samiiino.gallery.library.HiddenMedia
import com.samiiino.gallery.preferences.PreferenceStore
import com.samiiino.gallery.tools.DeviceItem
import com.samiiino.gallery.tools.loadSmall
import com.samiiino.gallery.tools.openItem
import com.samiiino.gallery.tools.queryDeviceMedia
import com.samiiino.gallery.tools.setToolContent
import com.samiiino.gallery.tools.visible
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** One picture at a time: left marks it for the trash, right keeps it. */
@AndroidEntryPoint
class SwipeSortActivity : AppCompatActivity() {
    @Inject lateinit var preferenceStore: PreferenceStore
    @Inject lateinit var hidden: HiddenMedia

    private var queue by mutableStateOf<List<DeviceItem>?>(null)
    private var position by mutableStateOf(0)
    private var marked by mutableStateOf(emptyList<DeviceItem>())
    private var drag by mutableFloatStateOf(0f)

    private val store by lazy { getSharedPreferences("gallery_swipe_sort", Context.MODE_PRIVATE) }

    private val confirm = registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        if (it.resultCode == Activity.RESULT_OK) {
            val gone = marked.take(BATCH).mapTo(HashSet()) { item -> item.uri }
            val list = queue.orEmpty()
            position -= list.take(position).count { item -> item.uri in gone }
            queue = list.filter { item -> item.uri !in gone }
            marked = marked.drop(BATCH)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setToolContent(preferenceStore, R.string.gallery_swipe_title) {
            val list = queue
            val item = list?.getOrNull(position)
            Text(stringResource(R.string.gallery_swipe_hint, (list?.size ?: 0) - position),
                style = MaterialTheme.typography.bodySmall)
            Box(Modifier.weight(1f).fillMaxWidth().pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        if (drag < -size.width / 4f) decide(false) else if (drag > size.width / 4f) decide(true)
                        drag = 0f
                    },
                    onDragCancel = { drag = 0f },
                ) { change, amount ->
                    change.consume()
                    drag += amount
                }
            }, contentAlignment = Alignment.Center) {
                when {
                    list == null -> CircularProgressIndicator()
                    item == null -> Text(stringResource(R.string.gallery_swipe_done))
                    else -> {
                        val bitmap by produceState<Bitmap?>(null, item.uri) {
                            value = null
                            value = withContext(Dispatchers.IO) { loadSmall(this@SwipeSortActivity, item.uri, 1440) }
                        }
                        bitmap?.let {
                            Image(it.asImageBitmap(), null, Modifier.fillMaxSize().clickable { openItem(item) }
                                .graphicsLayer { translationX = drag; rotationZ = drag / 80f },
                                contentScale = ContentScale.Fit)
                        } ?: CircularProgressIndicator()
                        if (drag != 0f) Text(
                            stringResource(if (drag < 0) R.string.gallery_swipe_trash else R.string.gallery_swipe_keep),
                            Modifier.align(Alignment.TopCenter), style = MaterialTheme.typography.headlineMedium,
                            color = if (drag < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { decide(false) }, Modifier.weight(1f), enabled = item != null) {
                    Text(stringResource(R.string.gallery_swipe_trash))
                }
                OutlinedButton(onClick = ::undo, Modifier.weight(1f), enabled = position > 0) {
                    Text(stringResource(R.string.gallery_markup_undo))
                }
                OutlinedButton(onClick = { decide(true) }, Modifier.weight(1f), enabled = item != null) {
                    Text(stringResource(R.string.gallery_swipe_keep))
                }
            }
            Button(onClick = ::trash, enabled = marked.isNotEmpty(), modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                Text(stringResource(R.string.gallery_swipe_move, marked.size))
            }
            TextButton(onClick = { store.edit().clear().apply(); load() }) {
                Text(stringResource(R.string.gallery_swipe_restart))
            }
        }
        load()
    }

    private fun load() {
        queue = null
        position = 0
        marked = emptyList()
        lifecycleScope.launch {
            val kept = store.getStringSet(KEPT, emptySet()).orEmpty()
            queue = withContext(Dispatchers.IO) { hidden.visible(queryDeviceMedia(this@SwipeSortActivity)) }
                .filter { it.uri.toString() !in kept }
        }
    }

    private fun decide(keep: Boolean) {
        val item = queue?.getOrNull(position) ?: return
        if (keep) remember(item, true) else marked = marked + item
        position++
    }

    private fun undo() {
        val item = queue?.getOrNull(position - 1) ?: return
        marked = marked.filter { it.uri != item.uri }
        remember(item, false)
        position--
    }

    private fun remember(item: DeviceItem, kept: Boolean) {
        val all = store.getStringSet(KEPT, emptySet()).orEmpty().toMutableSet()
        if (kept) all.add(item.uri.toString()) else all.remove(item.uri.toString())
        store.edit().putStringSet(KEPT, all).apply()
    }

    private fun trash() {
        val batch = marked.take(BATCH).map { it.uri }
        if (batch.isEmpty()) return
        val request = MediaStore.createTrashRequest(contentResolver, batch, true)
        confirm.launch(IntentSenderRequest.Builder(request.intentSender).build())
    }

    private companion object {
        const val KEPT = "kept"
        const val BATCH = 500
    }
}
