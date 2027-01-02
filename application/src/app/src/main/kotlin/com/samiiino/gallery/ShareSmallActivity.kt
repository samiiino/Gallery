package com.samiiino.gallery

import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.text.format.Formatter
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import com.samiiino.gallery.preferences.PreferenceStore
import com.samiiino.gallery.tools.Thumbnail
import com.samiiino.gallery.tools.chosenUris
import com.samiiino.gallery.tools.decodeImage
import com.samiiino.gallery.tools.say
import com.samiiino.gallery.tools.setToolContent
import com.samiiino.gallery.tools.shareFiles
import dagger.hilt.android.AndroidEntryPoint
import java.io.File
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Sends reduced copies. The originals are not touched, and the copies carry no location. */
@AndroidEntryPoint
class ShareSmallActivity : AppCompatActivity() {
    @Inject lateinit var preferenceStore: PreferenceStore

    private var edge by mutableIntStateOf(1600)
    private var done by mutableIntStateOf(-1)
    private var note by mutableStateOf("")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val uris = intent.chosenUris()
        if (uris.isEmpty()) return finish()
        setToolContent(preferenceStore, R.string.gallery_small_title) {
            LazyVerticalGrid(GridCells.Adaptive(80.dp), Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(2.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                items(uris, key = Uri::toString) { Thumbnail(it, Modifier.aspectRatio(1f)) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(2560 to R.string.gallery_small_large, 1600 to R.string.gallery_small_medium,
                    960 to R.string.gallery_small_small).forEach { (size, label) ->
                    FilterChip(selected = edge == size, onClick = { edge = size }, label = { Text(stringResource(label)) })
                }
            }
            if (note.isNotEmpty()) Text(note)
            if (done >= 0) LinearProgressIndicator({ done.toFloat() / uris.size }, Modifier.fillMaxWidth())
            Button(onClick = { send(uris) }, enabled = done < 0,
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                Text(stringResource(R.string.gallery_small_send))
            }
        }
    }

    private fun send(uris: List<Uri>) {
        val size = edge
        done = 0
        lifecycleScope.launch {
            val folder = File(cacheDir, "share")
            withContext(Dispatchers.IO) {
                folder.deleteRecursively()
                folder.mkdirs()
            }
            val made = mutableListOf<File>()
            uris.forEachIndexed { index, uri ->
                withContext(Dispatchers.IO) {
                    val picture = decodeImage(this@ShareSmallActivity, uri, size) ?: return@withContext
                    val file = File(folder, "photo_${index + 1}.jpg")
                    try {
                        file.outputStream().use { picture.compress(Bitmap.CompressFormat.JPEG, 82, it) }
                        made += file
                    } catch (_: IOException) {
                        // Left out; the count below says how many are going.
                    }
                }
                done = index + 1
            }
            done = -1
            if (made.isEmpty()) return@launch say(R.string.gallery_tool_failed)
            note = getString(R.string.gallery_small_ready, made.size,
                Formatter.formatShortFileSize(this@ShareSmallActivity, made.sumOf { it.length() }))
            shareFiles(made.map { FileProvider.getUriForFile(this@ShareSmallActivity, "$packageName.share", it) },
                "image/jpeg")
        }
    }
}
