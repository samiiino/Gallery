package com.samiiino.gallery

import android.content.ContentValues
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.samiiino.gallery.preferences.PreferenceStore
import com.samiiino.gallery.tools.setToolContent
import dagger.hilt.android.AndroidEntryPoint
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Joins two to six photos into one square picture. */
@AndroidEntryPoint
class CollageActivity : AppCompatActivity() {
    @Inject lateinit var preferenceStore: PreferenceStore

    private enum class Layout(val label: Int) {
        GRID(R.string.gallery_collage_grid),
        HERO(R.string.gallery_collage_hero),
        COLUMNS(R.string.gallery_collage_columns),
        ROWS(R.string.gallery_collage_rows),
    }

    private var pictures by mutableStateOf<List<Bitmap>?>(null)
    private var layout by mutableStateOf(Layout.GRID)
    private var gap by mutableFloatStateOf(0.012f)
    private var dark by mutableStateOf(false)
    private var saving by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        @Suppress("DEPRECATION")
        val uris = intent.getParcelableArrayListExtra<Uri>("uris").orEmpty().take(6)
        if (uris.size < 2) return finish()
        setToolContent(preferenceStore, R.string.gallery_collage_title) {
            val ready = pictures
            Box(Modifier.fillMaxWidth().aspectRatio(1f), contentAlignment = Alignment.Center) {
                if (ready == null) CircularProgressIndicator() else {
                    val preview = remember(ready, layout, gap, dark) { render(ready, 720).asImageBitmap() }
                    Image(preview, null, Modifier.matchParentSize())
                }
            }
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Layout.entries.forEach { option ->
                    FilterChip(selected = layout == option, onClick = { layout = option },
                        label = { Text(stringResource(option.label)) })
                }
            }
            Text(stringResource(R.string.gallery_collage_spacing))
            Slider(value = gap, onValueChange = { gap = it }, valueRange = 0f..0.05f)
            FilterChip(selected = dark, onClick = { dark = !dark },
                label = { Text(stringResource(R.string.gallery_collage_dark)) })
            Button(onClick = ::save, enabled = ready != null && !saving,
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                Text(stringResource(R.string.gallery_collage_save))
            }
        }
        lifecycleScope.launch {
            val loaded = withContext(Dispatchers.IO) { uris.mapNotNull(::decode) }
            if (loaded.size < 2) fail() else pictures = loaded
        }
    }

    private fun decode(uri: Uri): Bitmap? = try {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(contentResolver, uri)) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val longest = maxOf(info.size.width, info.size.height)
            if (longest > 1600) decoder.setTargetSampleSize((longest + 1599) / 1600)
        }
    } catch (_: IOException) {
        null
    } catch (_: SecurityException) {
        null
    }

    /** Cell positions on a square of side 1. */
    private fun cells(count: Int): List<RectF> = when (layout) {
        Layout.COLUMNS -> List(count) { RectF(it / count.toFloat(), 0f, (it + 1) / count.toFloat(), 1f) }
        Layout.ROWS -> List(count) { RectF(0f, it / count.toFloat(), 1f, (it + 1) / count.toFloat()) }
        Layout.HERO -> listOf(RectF(0f, 0f, 1f, 0.64f)) + List(count - 1) {
            RectF(it / (count - 1f), 0.64f, (it + 1) / (count - 1f), 1f)
        }
        Layout.GRID -> {
            val rows = if (count == 2) 1 else 2
            val first = (count + 1) / rows
            val perRow = if (rows == 1) listOf(count) else listOf(first, count - first)
            perRow.flatMapIndexed { row, columns ->
                List(columns) {
                    RectF(it / columns.toFloat(), row / rows.toFloat(), (it + 1) / columns.toFloat(), (row + 1) / rows.toFloat())
                }
            }
        }
    }

    private fun render(images: List<Bitmap>, side: Int): Bitmap {
        val result = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        canvas.drawColor(if (dark) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        val half = gap * side / 2f
        cells(images.size).zip(images).forEach { (cell, image) ->
            val target = RectF(cell.left * side, cell.top * side, cell.right * side, cell.bottom * side)
            target.inset(half, half)
            // The middle of the photo, cut to the cell's shape.
            val shape = target.width() / target.height()
            val width = minOf(image.width.toFloat(), image.height * shape).toInt().coerceAtLeast(1)
            val height = minOf(image.height.toFloat(), image.width / shape).toInt().coerceAtLeast(1)
            val left = (image.width - width) / 2
            val top = (image.height - height) / 2
            canvas.drawBitmap(image, Rect(left, top, left + width, top + height), target, paint)
        }
        return result
    }

    private fun save() {
        val images = pictures ?: return
        saving = true
        lifecycleScope.launch {
            val saved = withContext(Dispatchers.IO) { write(render(images, 2400)) }
            if (saved) {
                Toast.makeText(this@CollageActivity, R.string.gallery_collage_saved, Toast.LENGTH_SHORT).show()
                finish()
            } else {
                saving = false
                fail()
            }
        }
    }

    private fun write(bitmap: Bitmap): Boolean {
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, "collage_" + System.currentTimeMillis() + ".jpg")
            put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Collages")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
        return try {
            val written = contentResolver.openOutputStream(uri)?.use {
                bitmap.compress(Bitmap.CompressFormat.JPEG, 94, it)
            } == true
            if (written) {
                contentResolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
            } else contentResolver.delete(uri, null, null)
            written
        } catch (_: IOException) {
            contentResolver.delete(uri, null, null)
            false
        }
    }

    private fun fail() {
        Toast.makeText(this, R.string.gallery_collage_failed, Toast.LENGTH_SHORT).show()
    }
}
