package com.samiiino.gallery

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.os.Bundle
import android.os.Environment
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.samiiino.gallery.preferences.PreferenceStore
import com.samiiino.gallery.tools.chosenUris
import com.samiiino.gallery.tools.decodeImage
import com.samiiino.gallery.tools.saveImage
import com.samiiino.gallery.tools.say
import com.samiiino.gallery.tools.setToolContent
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Draw, highlight, point and hide parts of a picture, saved as a copy. */
@AndroidEntryPoint
class MarkupActivity : AppCompatActivity() {
    @Inject lateinit var preferenceStore: PreferenceStore

    private enum class Tool(val label: Int) {
        PEN(R.string.gallery_markup_pen), HIGHLIGHT(R.string.gallery_markup_highlight),
        ARROW(R.string.gallery_markup_arrow), BLUR(R.string.gallery_markup_blur), COVER(R.string.gallery_markup_cover)
    }

    /** One mark, in the picture's own pixels. */
    private data class Mark(val tool: Tool, val color: Int, val width: Float, val points: List<Offset>)

    private var image by mutableStateOf<Bitmap?>(null)
    private var mosaic: Bitmap? = null
    private val marks = mutableStateListOf<Mark>()
    private var drawing by mutableStateOf<Mark?>(null)
    private var tool by mutableStateOf(Tool.PEN)
    private var color by mutableIntStateOf(COLORS[0])
    private var thickness by mutableFloatStateOf(1f)
    private var saving by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val uri = intent.chosenUris().firstOrNull() ?: return finish()
        setToolContent(preferenceStore, R.string.gallery_markup_title) {
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                image?.let { Surface(it) } ?: CircularProgressIndicator()
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Tool.entries.forEach {
                    FilterChip(selected = tool == it, onClick = { tool = it }, label = { Text(stringResource(it.label)) })
                }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                COLORS.forEach { option ->
                    Box(Modifier.size(32.dp).clip(CircleShape).background(Color(option))
                        .border(if (color == option) 3.dp else 1.dp, MaterialTheme.colorScheme.primary, CircleShape)
                        .clickable { color = option })
                }
            }
            Slider(thickness, { thickness = it }, valueRange = 0.4f..3f)
            Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { marks.removeLastOrNull() }, Modifier.weight(1f), enabled = marks.isNotEmpty()) {
                    Text(stringResource(R.string.gallery_markup_undo))
                }
                Button(onClick = { save(uri) }, Modifier.weight(1f), enabled = marks.isNotEmpty() && !saving) {
                    Text(stringResource(R.string.gallery_markup_save))
                }
            }
        }
        lifecycleScope.launch {
            val loaded = withContext(Dispatchers.IO) { decodeImage(this@MarkupActivity, uri, 4096) }
            if (loaded == null) {
                say(R.string.gallery_tool_failed)
                finish()
            } else {
                mosaic = withContext(Dispatchers.Default) { pixelated(loaded) }
                image = loaded
            }
        }
    }

    @androidx.compose.runtime.Composable
    private fun Surface(picture: Bitmap) {
        val ratio = picture.width.toFloat() / picture.height
        ComposeCanvas(Modifier.aspectRatio(ratio).pointerInput(picture) {
            fun place(at: Offset) = Offset(at.x * picture.width / size.width, at.y * picture.height / size.height)
            detectDragGestures(
                onDragStart = {
                    val base = maxOf(picture.width, picture.height) / 150f
                    drawing = Mark(tool, color, base * thickness, listOf(place(it)))
                },
                onDrag = { change, _ ->
                    change.consume()
                    drawing = drawing?.let { mark ->
                        val next = place(change.position)
                        mark.copy(points = if (mark.tool == Tool.PEN || mark.tool == Tool.HIGHLIGHT) mark.points + next
                            else listOf(mark.points.first(), next))
                    }
                },
                onDragEnd = {
                    drawing?.takeIf { it.points.size > 1 }?.let { marks += it }
                    drawing = null
                },
                onDragCancel = { drawing = null },
            )
        }) {
            val shown = marks.toList() + listOfNotNull(drawing)
            drawIntoCanvas {
                val canvas = it.nativeCanvas
                canvas.save()
                canvas.scale(size.width / picture.width, size.height / picture.height)
                render(canvas, picture, shown)
                canvas.restore()
            }
        }
    }

    private fun pixelated(picture: Bitmap): Bitmap {
        val block = (maxOf(picture.width, picture.height) / 45).coerceAtLeast(8)
        val small = Bitmap.createScaledBitmap(picture, (picture.width / block).coerceAtLeast(1),
            (picture.height / block).coerceAtLeast(1), true)
        return Bitmap.createScaledBitmap(small, picture.width, picture.height, false)
    }

    private fun render(canvas: Canvas, picture: Bitmap, shown: List<Mark>) {
        canvas.drawBitmap(picture, 0f, 0f, null)
        shown.forEach { mark ->
            val start = mark.points.first()
            val end = mark.points.last()
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = mark.color
                style = Paint.Style.STROKE
                strokeWidth = mark.width
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }
            when (mark.tool) {
                Tool.PEN, Tool.HIGHLIGHT -> {
                    if (mark.tool == Tool.HIGHLIGHT) {
                        paint.alpha = 100
                        paint.strokeWidth = mark.width * 4
                        paint.strokeCap = Paint.Cap.SQUARE
                    }
                    val path = Path().apply {
                        moveTo(start.x, start.y)
                        mark.points.drop(1).forEach { lineTo(it.x, it.y) }
                    }
                    canvas.drawPath(path, paint)
                }
                Tool.ARROW -> {
                    canvas.drawLine(start.x, start.y, end.x, end.y, paint)
                    val angle = atan2(end.y - start.y, end.x - start.x)
                    val head = mark.width * 4
                    listOf(angle + 2.6f, angle - 2.6f).forEach {
                        canvas.drawLine(end.x, end.y, end.x + head * cos(it), end.y + head * sin(it), paint)
                    }
                }
                Tool.BLUR, Tool.COVER -> {
                    val area = Rect(minOf(start.x, end.x).toInt(), minOf(start.y, end.y).toInt(),
                        maxOf(start.x, end.x).toInt(), maxOf(start.y, end.y).toInt())
                    val hidden = mosaic
                    if (mark.tool == Tool.BLUR && hidden != null) canvas.drawBitmap(hidden, area, area, null)
                    else canvas.drawRect(area, paint.apply { style = Paint.Style.FILL })
                }
            }
        }
    }

    private fun save(uri: android.net.Uri) {
        val picture = image ?: return
        val chosen = marks.toList()
        saving = true
        lifecycleScope.launch {
            val saved = withContext(Dispatchers.IO) {
                val result = Bitmap.createBitmap(picture.width, picture.height, Bitmap.Config.ARGB_8888)
                render(Canvas(result), picture, chosen)
                saveImage(this@MarkupActivity, result, Environment.DIRECTORY_PICTURES + "/Markup",
                    "markup_" + System.currentTimeMillis(), png = contentResolver.getType(uri) == "image/png",
                    source = uri)
            }
            saving = false
            if (saved != null) {
                say(R.string.gallery_tool_saved)
                finish()
            } else say(R.string.gallery_tool_failed)
        }
    }

    private companion object {
        val COLORS = intArrayOf(0xFFE53935.toInt(), 0xFFFFEB3B.toInt(), 0xFF43A047.toInt(), 0xFF1E88E5.toInt(),
            0xFFFFFFFF.toInt(), 0xFF000000.toInt())
    }
}
