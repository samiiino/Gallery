package com.samiiino.gallery

import android.content.ContentValues
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Matrix
import android.graphics.Path
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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

/** Joins two to six photos into one picture; each photo can be moved, zoomed, turned and swapped. */
@AndroidEntryPoint
class CollageActivity : AppCompatActivity() {
    @Inject lateinit var preferenceStore: PreferenceStore

    private enum class Layout(val label: Int) {
        GRID(R.string.gallery_collage_grid),
        HERO(R.string.gallery_collage_hero),
        SIDE(R.string.gallery_collage_side),
        COLUMNS(R.string.gallery_collage_columns),
        ROWS(R.string.gallery_collage_rows),
    }

    /** Width over height. */
    private enum class Shape(val label: String, val ratio: Float) {
        SQUARE("1:1", 1f), PORTRAIT("4:5", 0.8f), TALL("9:16", 9f / 16f), PHOTO("4:3", 4f / 3f), WIDE("16:9", 16f / 9f)
    }

    /** How one photo sits in its cell. The pan runs from -1 to 1 across what the cell cuts off. */
    private data class Tile(
        val image: Bitmap,
        val zoom: Float = 1f,
        val panX: Float = 0f,
        val panY: Float = 0f,
        val turns: Int = 0,
        val mirrored: Boolean = false,
    )

    private data class Design(
        val tiles: List<Tile> = emptyList(),
        val layout: Layout = Layout.GRID,
        val shape: Shape = Shape.SQUARE,
        val gap: Float = 0.012f,
        val margin: Float = 0.006f,
        val corner: Float = 0f,
        val color: Int = android.graphics.Color.WHITE,
    )

    private var design by mutableStateOf(Design())
    private var selected by mutableIntStateOf(-1)
    private var swapping by mutableStateOf(false)
    private var saving by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        @Suppress("DEPRECATION")
        val uris = intent.getParcelableArrayListExtra<Uri>("uris").orEmpty().take(6)
        if (uris.size < 2) return finish()
        setToolContent(preferenceStore, R.string.gallery_collage_title) {
            Box(Modifier.fillMaxWidth().weight(1.2f), contentAlignment = Alignment.Center) {
                if (design.tiles.isEmpty()) CircularProgressIndicator() else Preview()
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) { Controls() }
            Button(onClick = ::save, enabled = design.tiles.isNotEmpty() && !saving,
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                Text(stringResource(R.string.gallery_collage_save))
            }
        }
        lifecycleScope.launch {
            val loaded = withContext(Dispatchers.IO) { uris.mapNotNull(::decode) }
            if (loaded.size < 2) fail() else design = design.copy(tiles = loaded.map { Tile(it) })
        }
    }

    @androidx.compose.runtime.Composable
    private fun Preview() {
        val highlight = MaterialTheme.colorScheme.primary
        val description = stringResource(R.string.gallery_collage_hint)
        ComposeCanvas(
            Modifier.aspectRatio(design.shape.ratio)
                .semantics { contentDescription = description }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        val index = rects(design, size.width.toFloat(), size.height.toFloat())
                            .indexOfFirst { it.contains(down.position.x, down.position.y) }
                        var travelled = 0f
                        var zoomed = false
                        while (true) {
                            val event = awaitPointerEvent()
                            if (event.changes.none { it.pressed }) break
                            val pan = event.calculatePan()
                            val zoom = event.calculateZoom()
                            travelled += pan.getDistance()
                            zoomed = zoomed || zoom != 1f
                            if (index >= 0 && (zoomed || travelled > viewConfiguration.touchSlop)) {
                                selected = index
                                move(index, pan.x, pan.y, zoom, size.width.toFloat(), size.height.toFloat())
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                            }
                        }
                        if (index >= 0 && !zoomed && travelled <= viewConfiguration.touchSlop) tap(index)
                    }
                },
        ) {
            drawIntoCanvas { canvas -> draw(canvas.nativeCanvas, design, size.width, size.height) }
            rects(design, size.width, size.height).getOrNull(selected)?.let { rect ->
                drawRect(highlight, androidx.compose.ui.geometry.Offset(rect.left, rect.top),
                    androidx.compose.ui.geometry.Size(rect.width(), rect.height()),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(3.dp.toPx()))
            }
        }
    }

    @androidx.compose.runtime.Composable
    private fun Controls() {
        val tile = design.tiles.getOrNull(selected)
        Text(stringResource(if (swapping) R.string.gallery_collage_swap_hint else R.string.gallery_collage_hint),
            Modifier.padding(vertical = 6.dp), style = MaterialTheme.typography.bodySmall)
        if (tile != null) {
            Chips {
                AssistChip(onClick = { edit { it.copy(turns = (it.turns + 1) % 4, panX = 0f, panY = 0f) } },
                    label = { Text(stringResource(R.string.gallery_collage_rotate)) })
                AssistChip(onClick = { edit { it.copy(mirrored = !it.mirrored, panX = -it.panX) } },
                    label = { Text(stringResource(R.string.gallery_collage_flip)) })
                FilterChip(selected = swapping, onClick = { swapping = !swapping },
                    label = { Text(stringResource(R.string.gallery_collage_swap)) })
                AssistChip(onClick = { edit { Tile(it.image) } },
                    label = { Text(stringResource(R.string.gallery_collage_reset)) })
            }
            Text(stringResource(R.string.gallery_collage_zoom))
            Slider(value = tile.zoom, onValueChange = { value -> edit { it.copy(zoom = value) } }, valueRange = 1f..MAX_ZOOM)
        }
        Chips {
            Layout.entries.forEach { option ->
                FilterChip(selected = design.layout == option, onClick = { design = design.copy(layout = option) },
                    label = { Text(stringResource(option.label)) })
            }
            AssistChip(onClick = { design = design.copy(tiles = design.tiles.shuffled()); selected = -1; swapping = false },
                label = { Text(stringResource(R.string.gallery_collage_shuffle)) })
        }
        Chips {
            Shape.entries.forEach { option ->
                FilterChip(selected = design.shape == option, onClick = { design = design.copy(shape = option) },
                    label = { Text(option.label) })
            }
        }
        Text(stringResource(R.string.gallery_collage_spacing))
        Slider(value = design.gap, onValueChange = { design = design.copy(gap = it) }, valueRange = 0f..0.05f)
        Text(stringResource(R.string.gallery_collage_margin))
        Slider(value = design.margin, onValueChange = { design = design.copy(margin = it) }, valueRange = 0f..0.08f)
        Text(stringResource(R.string.gallery_collage_corners))
        Slider(value = design.corner, onValueChange = { design = design.copy(corner = it) }, valueRange = 0f..0.12f)
        Text(stringResource(R.string.gallery_collage_color))
        Chips {
            val names = androidx.compose.ui.res.stringArrayResource(R.array.gallery_collage_colors)
            COLORS.forEachIndexed { index, color ->
                Box(Modifier.size(40.dp).clip(CircleShape).background(Color(color))
                    .border(if (design.color == color) 3.dp else 1.dp,
                        if (design.color == color) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        CircleShape)
                    .semantics { contentDescription = names[index] }
                    .clickable { design = design.copy(color = color) })
            }
        }
    }

    @androidx.compose.runtime.Composable
    private fun Chips(content: @androidx.compose.runtime.Composable () -> Unit) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) { content() }
    }

    private fun edit(change: (Tile) -> Tile) {
        val index = selected
        val tile = design.tiles.getOrNull(index) ?: return
        design = design.copy(tiles = design.tiles.toMutableList().apply { set(index, change(tile)) })
    }

    private fun tap(index: Int) {
        val from = selected
        if (swapping && from in design.tiles.indices && from != index) {
            val tiles = design.tiles.toMutableList()
            tiles[from] = design.tiles[index].copy(panX = 0f, panY = 0f)
            tiles[index] = design.tiles[from].copy(panX = 0f, panY = 0f)
            design = design.copy(tiles = tiles)
            swapping = false
            selected = index
        } else {
            swapping = false
            selected = if (from == index) -1 else index
        }
    }

    /** Drags and pinches the photo in one cell of a preview of the given size. */
    private fun move(index: Int, dx: Float, dy: Float, zoom: Float, width: Float, height: Float) {
        val rect = rects(design, width, height).getOrNull(index) ?: return
        val tile = design.tiles.getOrNull(index) ?: return
        val zoomed = tile.copy(zoom = (tile.zoom * zoom).coerceIn(1f, MAX_ZOOM))
        val (drawnWidth, drawnHeight) = drawnSize(zoomed, rect)
        val spareX = drawnWidth - rect.width()
        val spareY = drawnHeight - rect.height()
        val moved = zoomed.copy(
            panX = if (spareX > 0.5f) (zoomed.panX + 2f * dx / spareX).coerceIn(-1f, 1f) else 0f,
            panY = if (spareY > 0.5f) (zoomed.panY + 2f * dy / spareY).coerceIn(-1f, 1f) else 0f,
        )
        design = design.copy(tiles = design.tiles.toMutableList().apply { set(index, moved) })
    }

    /** The photo's size on the canvas: enough to fill its cell, times the zoom. */
    private fun drawnSize(tile: Tile, rect: RectF): Pair<Float, Float> {
        val sideways = tile.turns % 2 == 1
        val width = if (sideways) tile.image.height else tile.image.width
        val height = if (sideways) tile.image.width else tile.image.height
        val scale = maxOf(rect.width() / width, rect.height() / height) * tile.zoom
        return width * scale to height * scale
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
    private fun cells(layout: Layout, count: Int): List<RectF> = when (layout) {
        Layout.COLUMNS -> List(count) { RectF(it / count.toFloat(), 0f, (it + 1) / count.toFloat(), 1f) }
        Layout.ROWS -> List(count) { RectF(0f, it / count.toFloat(), 1f, (it + 1) / count.toFloat()) }
        Layout.HERO -> listOf(RectF(0f, 0f, 1f, 0.64f)) + List(count - 1) {
            RectF(it / (count - 1f), 0.64f, (it + 1) / (count - 1f), 1f)
        }
        Layout.SIDE -> listOf(RectF(0f, 0f, 0.64f, 1f)) + List(count - 1) {
            RectF(0.64f, it / (count - 1f), 1f, (it + 1) / (count - 1f))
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

    private fun rects(design: Design, width: Float, height: Float): List<RectF> {
        if (design.tiles.size < 2) return emptyList()
        val short = minOf(width, height)
        val half = design.gap * short / 2f
        val edge = (design.margin * short - half).coerceAtLeast(-half)
        val innerWidth = width - 2 * edge
        val innerHeight = height - 2 * edge
        return cells(design.layout, design.tiles.size).map { cell ->
            RectF(edge + cell.left * innerWidth, edge + cell.top * innerHeight,
                edge + cell.right * innerWidth, edge + cell.bottom * innerHeight).apply { inset(half, half) }
        }
    }

    private fun draw(canvas: Canvas, design: Design, width: Float, height: Float) {
        val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        paint.color = design.color
        canvas.drawRect(0f, 0f, width, height, paint)
        val radius = design.corner * minOf(width, height)
        rects(design, width, height).zip(design.tiles).forEach { (rect, tile) ->
            val (drawnWidth, drawnHeight) = drawnSize(tile, rect)
            val scale = drawnWidth / if (tile.turns % 2 == 1) tile.image.height else tile.image.width
            val matrix = Matrix().apply {
                postTranslate(-tile.image.width / 2f, -tile.image.height / 2f)
                postRotate(tile.turns * 90f)
                // Mirrored after turning, so "flip" is always left to right on screen.
                postScale(if (tile.mirrored) -scale else scale, scale)
                postTranslate(rect.centerX() + tile.panX * (drawnWidth - rect.width()) / 2f,
                    rect.centerY() + tile.panY * (drawnHeight - rect.height()) / 2f)
            }
            canvas.save()
            canvas.clipPath(Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) })
            canvas.drawBitmap(tile.image, matrix, paint)
            canvas.restore()
        }
    }

    private fun save() {
        val chosen = design.takeIf { it.tiles.isNotEmpty() } ?: return
        saving = true
        lifecycleScope.launch {
            val saved = withContext(Dispatchers.IO) {
                val ratio = chosen.shape.ratio
                val width = if (ratio >= 1f) SAVE_SIDE else (SAVE_SIDE * ratio).toInt()
                val height = if (ratio >= 1f) (SAVE_SIDE / ratio).toInt() else SAVE_SIDE
                val result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                draw(Canvas(result), chosen, width.toFloat(), height.toFloat())
                write(result)
            }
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

    private companion object {
        const val SAVE_SIDE = 2400
        const val MAX_ZOOM = 4f
        val COLORS = intArrayOf(0xFFFFFFFF.toInt(), 0xFF000000.toInt(), 0xFFF5F0E1.toInt(), 0xFFE5D4C4.toInt(),
            0xFFC5E2F6.toInt(), 0xFFD5C0DC.toInt(), 0xFF2B3B4C.toInt())
    }
}
