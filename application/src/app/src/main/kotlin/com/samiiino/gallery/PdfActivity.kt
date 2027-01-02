package com.samiiino.gallery

import android.graphics.Rect
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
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
import com.samiiino.gallery.tools.publish
import com.samiiino.gallery.tools.say
import com.samiiino.gallery.tools.setToolContent
import com.samiiino.gallery.tools.shareFiles
import dagger.hilt.android.AndroidEntryPoint
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Puts the chosen pictures into one PDF, a page each, in the order they were picked. */
@AndroidEntryPoint
class PdfActivity : AppCompatActivity() {
    @Inject lateinit var preferenceStore: PreferenceStore

    private var name by mutableStateOf("photos_" + System.currentTimeMillis() / 1000)
    private var working by mutableStateOf(false)
    private var saved by mutableStateOf<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val uris = intent.chosenUris()
        if (uris.isEmpty()) return finish()
        setToolContent(preferenceStore, R.string.gallery_pdf_title) {
            LazyVerticalGrid(GridCells.Adaptive(80.dp), Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(2.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                items(uris, key = Uri::toString) { Thumbnail(it, Modifier.aspectRatio(1f)) }
            }
            OutlinedTextField(name, { text -> name = text.filterNot { it in "/\\:*?\"<>|" }.take(60) },
                Modifier.fillMaxWidth(), singleLine = true,
                label = { Text(stringResource(R.string.gallery_pdf_name)) })
            if (working) LinearProgressIndicator(Modifier.fillMaxWidth())
            Button(onClick = { make(uris) }, enabled = !working && name.isNotBlank(),
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                Text(stringResource(R.string.gallery_pdf_save))
            }
            saved?.let { pdf ->
                Text(stringResource(R.string.gallery_pdf_where))
                OutlinedButton(onClick = { shareFiles(listOf(pdf), "application/pdf") }, Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.gallery_share))
                }
            }
        }
    }

    private fun make(uris: List<Uri>) {
        working = true
        val title = name.trim()
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) { write(uris, title) }
            working = false
            saved = result
            say(if (result != null) R.string.gallery_tool_saved else R.string.gallery_tool_failed)
        }
    }

    private fun write(uris: List<Uri>, title: String): Uri? {
        val document = PdfDocument()
        return try {
            var pages = 0
            uris.forEach { uri ->
                val picture = decodeImage(this, uri, 1754) ?: return@forEach
                // A4 in points, turned to suit the picture.
                val wide = picture.width > picture.height
                val width = if (wide) 842 else 595
                val height = if (wide) 595 else 842
                val page = document.startPage(PdfDocument.PageInfo.Builder(width, height, ++pages).create())
                val scale = minOf((width - 2f * MARGIN) / picture.width, (height - 2f * MARGIN) / picture.height)
                val w = (picture.width * scale).toInt()
                val h = (picture.height * scale).toInt()
                val left = (width - w) / 2
                val top = (height - h) / 2
                page.canvas.drawBitmap(picture, null, Rect(left, top, left + w, top + h), null)
                document.finishPage(page)
            }
            if (pages == 0) null
            else publish(this, MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY),
                Environment.DIRECTORY_DOCUMENTS + "/Gallery", "$title.pdf", "application/pdf") {
                document.writeTo(it)
                true
            }
        } catch (_: IOException) {
            null
        } finally {
            document.close()
        }
    }

    private companion object {
        const val MARGIN = 24
    }
}
