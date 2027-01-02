package com.samiiino.gallery

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.text.format.DateUtils
import android.view.WindowManager
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.samiiino.gallery.preferences.PreferenceStore
import com.samiiino.gallery.tools.GifEncoder
import com.samiiino.gallery.tools.chosenUris
import com.samiiino.gallery.tools.publish
import com.samiiino.gallery.tools.say
import com.samiiino.gallery.tools.setToolContent
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Turns a short part of a video into a GIF. */
@AndroidEntryPoint
class GifActivity : AppCompatActivity() {
    @Inject lateinit var preferenceStore: PreferenceStore

    private var duration by mutableLongStateOf(0L)
    private var start by mutableFloatStateOf(0f)
    private var length by mutableFloatStateOf(3f)
    private var width by mutableIntStateOf(360)
    private var done by mutableStateOf<Float?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val video = intent.chosenUris().firstOrNull() ?: return finish()
        setToolContent(preferenceStore, R.string.gallery_gif_title) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                val preview by produceState<Bitmap?>(null, start.toInt()) {
                    value = withContext(Dispatchers.IO) { frameAt(video, start.toInt() * 1000L) }
                }
                preview?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
                    ?: CircularProgressIndicator()
            }
            Text(stringResource(R.string.gallery_gif_start, DateUtils.formatElapsedTime(start.toLong())))
            Slider(start, { start = it }, valueRange = 0f..((duration / 1000f - 1f).coerceAtLeast(0.1f)))
            Text(stringResource(R.string.gallery_gif_length, length.toInt()))
            Slider(length, { length = it }, valueRange = 1f..10f, steps = 8)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(240, 360, 480).forEach {
                    FilterChip(selected = width == it, onClick = { width = it }, label = { Text("$it px") })
                }
            }
            done?.let { LinearProgressIndicator({ it }, Modifier.fillMaxWidth()) }
            Button(onClick = { make(video) }, enabled = done == null && duration > 0,
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                Text(stringResource(R.string.gallery_gif_make))
            }
        }
        lifecycleScope.launch {
            duration = withContext(Dispatchers.IO) {
                val reader = MediaMetadataRetriever()
                try {
                    reader.setDataSource(this@GifActivity, video)
                    reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                } catch (_: RuntimeException) {
                    0L
                } finally {
                    reader.release()
                }
            }
            if (duration <= 0) say(R.string.gallery_tool_failed)
        }
    }

    private fun frameAt(video: Uri, millis: Long): Bitmap? {
        val reader = MediaMetadataRetriever()
        return try {
            reader.setDataSource(this, video)
            reader.getScaledFrameAtTime(millis * 1000, MediaMetadataRetriever.OPTION_CLOSEST, 720, 720)
        } catch (_: RuntimeException) {
            null
        } finally {
            reader.release()
        }
    }

    private fun make(video: Uri) {
        val from = start.toLong() * 1000
        val until = minOf(from + length.toInt() * 1000L, duration)
        val wanted = width
        done = 0f
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        lifecycleScope.launch {
            val saved = withContext(Dispatchers.IO) {
                val reader = MediaMetadataRetriever()
                try {
                    reader.setDataSource(this@GifActivity, video)
                    val times = (from until until step STEP_MILLIS).toList()
                    fun frame(millis: Long) = reader.getScaledFrameAtTime(
                        millis * 1000, MediaMetadataRetriever.OPTION_CLOSEST, wanted, wanted * 4)
                    val first = times.firstOrNull()?.let(::frame) ?: return@withContext false
                    publish(this@GifActivity, MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                        Environment.DIRECTORY_PICTURES + "/GIFs", "clip_${System.currentTimeMillis()}.gif",
                        "image/gif") { stream ->
                        val out = stream.buffered()
                        val encoder = GifEncoder(out, first.width, first.height)
                        val pixels = IntArray(first.width * first.height)
                        times.forEachIndexed { index, time ->
                            // Stops here if the screen is closed part way.
                            ensureActive()
                            val next = if (index == 0) first else frame(time) ?: return@forEachIndexed
                            val sized = if (next.width == first.width && next.height == first.height) next
                                else Bitmap.createScaledBitmap(next, first.width, first.height, true)
                            sized.getPixels(pixels, 0, first.width, 0, 0, first.width, first.height)
                            encoder.frame(pixels, (STEP_MILLIS / 10).toInt())
                            done = (index + 1f) / times.size
                        }
                        encoder.finish()
                        true
                    } != null
                } catch (_: RuntimeException) {
                    false
                } finally {
                    reader.release()
                }
            }
            done = null
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            say(if (saved) R.string.gallery_tool_saved else R.string.gallery_tool_failed)
            if (saved) finish()
        }
    }

    private companion object {
        const val STEP_MILLIS = 100L
    }
}
