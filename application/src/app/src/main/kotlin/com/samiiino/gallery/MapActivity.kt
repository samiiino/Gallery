package com.samiiino.gallery

import android.Manifest
import android.content.Context
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.samiiino.gallery.library.HiddenMedia
import com.samiiino.gallery.preferences.PreferenceStore
import com.samiiino.gallery.tools.DeviceItem
import com.samiiino.gallery.tools.MediaGrid
import com.samiiino.gallery.tools.Place
import com.samiiino.gallery.tools.queryDeviceMedia
import com.samiiino.gallery.tools.readPlace
import com.samiiino.gallery.tools.setToolContent
import com.samiiino.gallery.tools.visible
import dagger.hilt.android.AndroidEntryPoint
import java.io.DataInputStream
import java.io.EOFException
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Where photos were taken, on an offline outline of the world (Natural Earth, public domain). */
@AndroidEntryPoint
class MapActivity : AppCompatActivity() {
    @Inject lateinit var preferenceStore: PreferenceStore
    @Inject lateinit var hidden: HiddenMedia

    private var land by mutableStateOf<Path?>(null)
    private var placed by mutableStateOf(emptyList<Pair<Place, DeviceItem>>())
    private var left by mutableIntStateOf(-1)
    private var open by mutableStateOf<List<DeviceItem>?>(null)
    private var zoom by mutableFloatStateOf(1f)
    private var shift by mutableStateOf(Offset.Zero)

    private val access = registerForActivityResult(ActivityResultContracts.RequestPermission()) { scan() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setToolContent(preferenceStore, R.string.gallery_map_title) {
            val shown = open
            BackHandler(shown != null) { open = null }
            if (shown != null) MediaGrid(this@MapActivity, shown, Modifier.weight(1f))
            else {
                Text(if (left > 0) stringResource(R.string.gallery_map_reading, left)
                    else stringResource(R.string.gallery_map_found, placed.size), style = MaterialTheme.typography.bodySmall)
                World(Modifier.weight(1f).fillMaxWidth().padding(vertical = 8.dp))
            }
        }
        lifecycleScope.launch { land = withContext(Dispatchers.IO) { readLand() } }
        access.launch(Manifest.permission.ACCESS_MEDIA_LOCATION)
    }

    /** The world in degrees: x is longitude + 180, y is 90 - latitude. */
    private fun readLand(): Path = Path().apply {
        DataInputStream(resources.openRawResource(R.raw.gallery_land).buffered()).use { input ->
            try {
                while (true) {
                    val count = input.readUnsignedShort()
                    repeat(count) {
                        val x = input.readShort() / 100f + 180f
                        val y = 90f - input.readShort() / 100f
                        if (it == 0) moveTo(x, y) else lineTo(x, y)
                    }
                    close()
                }
            } catch (_: EOFException) {
                // The end of the file.
            }
        }
    }

    @Composable
    private fun World(modifier: Modifier) {
        val sea = MaterialTheme.colorScheme.surfaceContainerLow
        val ground = MaterialTheme.colorScheme.surfaceContainerHighest
        val dot = MaterialTheme.colorScheme.primary
        val onDot = MaterialTheme.colorScheme.onPrimary
        val density = LocalDensity.current
        val cell = with(density) { 40.dp.toPx() }
        val radius = with(density) { 14.dp.toPx() }
        val text = with(density) { 11.dp.toPx() }
        val clusters = remember { mutableListOf<Pair<Offset, List<DeviceItem>>>() }
        Canvas(modifier.clipToBounds().background(sea)
            .pointerInput(Unit) {
                detectTransformGestures { centre, pan, change, _ ->
                    val next = (zoom * change).coerceIn(1f, 80f)
                    val moved = centre - (centre - shift) * (next / zoom) + pan
                    zoom = next
                    val width = size.width * next
                    shift = Offset(moved.x.coerceIn(size.width - width, 0f),
                        moved.y.coerceIn(minOf(0f, size.height - width / 2), maxOf(0f, size.height - width / 2)))
                }
            }
            .pointerInput(Unit) {
                detectTapGestures { tap ->
                    clusters.minByOrNull { (it.first - tap).getDistance() }
                        ?.takeIf { (it.first - tap).getDistance() < radius * 2 }?.let { open = it.second }
                }
            }) {
            val scale = size.width / 360f * zoom
            land?.let { path ->
                withTransform({
                    translate(shift.x, shift.y)
                    scale(scale, scale, Offset.Zero)
                }) { drawPath(path, ground) }
            }
            clusters.clear()
            placed.groupBy { (place, _) ->
                val x = (place.longitude + 180f) * scale
                val y = (90f - place.latitude) * scale
                (x / cell).toInt() to (y / cell).toInt()
            }.values.forEach { group ->
                val x = group.map { it.first.longitude + 180f }.average().toFloat() * scale + shift.x
                val y = group.map { 90f - it.first.latitude }.average().toFloat() * scale + shift.y
                clusters += Offset(x, y) to group.map { it.second }
                if (x in -radius..size.width + radius && y in -radius..size.height + radius) {
                    drawCircle(dot, radius, Offset(x, y))
                    drawContext.canvas.nativeCanvas.drawText(group.size.toString(), x, y + text / 3,
                        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                            color = android.graphics.Color.argb(255, (onDot.red * 255).toInt(),
                                (onDot.green * 255).toInt(), (onDot.blue * 255).toInt())
                            textAlign = android.graphics.Paint.Align.CENTER
                            textSize = text
                        })
                }
            }
        }
    }

    /** Each file is read once; what it said is remembered. */
    private fun scan() {
        lifecycleScope.launch {
            val cache = getSharedPreferences("gallery_places", Context.MODE_PRIVATE)
            // Without the permission the system blanks locations, which must not be remembered as "none".
            val permitted = checkSelfPermission(Manifest.permission.ACCESS_MEDIA_LOCATION) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED
            withContext(Dispatchers.IO) {
                val all = hidden.visible(queryDeviceMedia(this@MapActivity))
                val found = mutableListOf<Pair<Place, DeviceItem>>()
                var edit = cache.edit()
                var unsaved = 0
                all.forEachIndexed { index, item ->
                    ensureActive()
                    val key = "${item.volume}:${item.id}:${item.size}"
                    val known = cache.getString(key, null)
                    val place = if (known != null) {
                        known.split(',').takeIf { it.size == 2 }?.let { Place(it[0].toFloat(), it[1].toFloat()) }
                    } else readPlace(this@MapActivity, item).also {
                        if (permitted) {
                            edit.putString(key, it?.let { place -> "${place.latitude},${place.longitude}" }.orEmpty())
                            if (++unsaved == 100) {
                                edit.apply()
                                edit = cache.edit()
                                unsaved = 0
                            }
                        }
                    }
                    if (place != null) found += place to item
                    if (index % 100 == 0) {
                        left = all.size - index
                        placed = found.toList()
                    }
                }
                edit.apply()
                placed = found.toList()
                left = 0
            }
        }
    }
}
