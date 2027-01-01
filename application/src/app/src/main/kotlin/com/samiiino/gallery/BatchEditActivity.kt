package com.samiiino.gallery

import android.app.Activity
import android.content.ContentValues
import android.graphics.Bitmap
import android.graphics.Matrix
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.samiiino.gallery.preferences.PreferenceStore
import com.samiiino.gallery.tools.Thumbnail
import com.samiiino.gallery.tools.chosenUris
import com.samiiino.gallery.tools.decodeImage
import com.samiiino.gallery.tools.displayName
import com.samiiino.gallery.tools.saveImage
import com.samiiino.gallery.tools.say
import com.samiiino.gallery.tools.setToolContent
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Rotates and resizes many pictures into copies, or renames the files themselves. */
@AndroidEntryPoint
class BatchEditActivity : AppCompatActivity() {
    @Inject lateinit var preferenceStore: PreferenceStore

    private var turn by mutableIntStateOf(0)
    private var percent by mutableIntStateOf(100)
    private var name by mutableStateOf("")
    private var done by mutableIntStateOf(-1)
    private var uris = emptyList<Uri>()

    private val rename = registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        if (it.resultCode == Activity.RESULT_OK) renameAll()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        uris = intent.chosenUris()
        if (uris.isEmpty()) return finish()
        setToolContent(preferenceStore, R.string.gallery_batch_title) {
            LazyVerticalGrid(GridCells.Adaptive(80.dp), Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(2.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                items(uris, key = Uri::toString) { Thumbnail(it, Modifier.aspectRatio(1f)) }
            }
            Text(stringResource(R.string.gallery_batch_rotate))
            Chips(listOf(0, 90, 180, 270), turn, { "$it°" }) { turn = it }
            Text(stringResource(R.string.gallery_batch_size))
            Chips(listOf(100, 75, 50, 25), percent, { "$it%" }) { percent = it }
            OutlinedTextField(name, { text -> name = text.filterNot { it in "/\\:*?\"<>|" }.take(60) },
                Modifier.fillMaxWidth(), singleLine = true,
                label = { Text(stringResource(R.string.gallery_batch_name)) })
            val copies = turn != 0 || percent != 100
            Text(stringResource(if (copies) R.string.gallery_batch_copies else R.string.gallery_batch_renames),
                Modifier.padding(top = 4.dp))
            if (done >= 0) LinearProgressIndicator({ done.toFloat() / uris.size }, Modifier.fillMaxWidth())
            Button(onClick = ::apply, enabled = done < 0 && (copies || name.isNotBlank()),
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                Text(stringResource(R.string.gallery_batch_apply))
            }
        }
    }

    @androidx.compose.runtime.Composable
    private fun Chips(options: List<Int>, chosen: Int, label: (Int) -> String, onChoose: (Int) -> Unit) {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { FilterChip(selected = it == chosen, onClick = { onChoose(it) }, label = { Text(label(it)) }) }
        }
    }

    private fun apply() {
        if (turn == 0 && percent == 100) {
            val request = MediaStore.createWriteRequest(contentResolver, uris)
            rename.launch(IntentSenderRequest.Builder(request.intentSender).build())
        } else copyAll()
    }

    private fun renameAll() {
        val base = name.trim()
        done = 0
        lifecycleScope.launch {
            var failed = 0
            uris.forEachIndexed { index, uri ->
                val renamed = withContext(Dispatchers.IO) {
                    val extension = displayName(this@BatchEditActivity, uri)?.substringAfterLast('.', "").orEmpty()
                    val next = base + "_" + (index + 1) + if (extension.isEmpty()) "" else ".$extension"
                    try {
                        contentResolver.update(uri,
                            ContentValues().apply { put(MediaStore.MediaColumns.DISPLAY_NAME, next) }, null, null) > 0
                    } catch (_: SecurityException) {
                        false
                    } catch (_: IllegalArgumentException) {
                        false
                    } catch (_: IllegalStateException) {
                        false
                    }
                }
                if (!renamed) failed++
                done = index + 1
            }
            end(failed)
        }
    }

    private fun copyAll() {
        val degrees = turn
        val scale = percent / 100f
        val base = name.trim()
        done = 0
        lifecycleScope.launch {
            var failed = 0
            val stamp = System.currentTimeMillis()
            uris.forEachIndexed { index, uri ->
                val saved = withContext(Dispatchers.IO) {
                    val picture = decodeImage(this@BatchEditActivity, uri, 8192) ?: return@withContext false
                    val matrix = Matrix().apply {
                        postScale(scale, scale)
                        postRotate(degrees.toFloat())
                    }
                    val changed = try {
                        Bitmap.createBitmap(picture, 0, 0, picture.width, picture.height, matrix, true)
                    } catch (_: OutOfMemoryError) {
                        return@withContext false
                    }
                    saveImage(this@BatchEditActivity, changed, Environment.DIRECTORY_PICTURES + "/Edited",
                        base.ifEmpty { "edited_$stamp" } + "_" + (index + 1),
                        png = contentResolver.getType(uri) == "image/png", source = uri) != null
                }
                if (!saved) failed++
                done = index + 1
            }
            end(failed)
        }
    }

    private fun end(failed: Int) {
        say(if (failed == 0) R.string.gallery_tool_saved else R.string.gallery_batch_some_failed)
        finish()
    }
}
