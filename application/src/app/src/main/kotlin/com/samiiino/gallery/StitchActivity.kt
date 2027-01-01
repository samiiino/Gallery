package com.samiiino.gallery

import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.samiiino.gallery.preferences.PreferenceStore
import com.samiiino.gallery.tools.chosenUris
import com.samiiino.gallery.tools.decodeImage
import com.samiiino.gallery.tools.saveImage
import com.samiiino.gallery.tools.say
import com.samiiino.gallery.tools.setToolContent
import com.samiiino.gallery.tools.stitch
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Joins screenshots into one long picture. */
@AndroidEntryPoint
class StitchActivity : AppCompatActivity() {
    @Inject lateinit var preferenceStore: PreferenceStore

    private var sources = emptyList<Bitmap>()
    private var result by mutableStateOf<Bitmap?>(null)
    private var trim by mutableStateOf(true)
    private var reversed by mutableStateOf(false)
    private var working by mutableStateOf(true)
    private var job: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val uris = intent.chosenUris().take(MAX_PICTURES)
        if (uris.size < 2) return finish()
        setToolContent(preferenceStore, R.string.gallery_stitch_title) {
            Box(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
                contentAlignment = Alignment.TopCenter) {
                val shown = result
                if (working || shown == null) CircularProgressIndicator()
                else Image(shown.asImageBitmap(), null, Modifier.fillMaxWidth(0.8f), contentScale = ContentScale.FillWidth)
            }
            Column(Modifier.padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.gallery_stitch_trim), Modifier.weight(1f))
                    Switch(trim, { trim = it; join() })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { reversed = !reversed; join() }, Modifier.weight(1f)) {
                        Text(stringResource(R.string.gallery_stitch_reverse))
                    }
                    Button(onClick = { save(uris.first()) }, Modifier.weight(1f), enabled = !working && result != null) {
                        Text(stringResource(R.string.gallery_stitch_save))
                    }
                }
            }
        }
        lifecycleScope.launch {
            sources = withContext(Dispatchers.IO) { load(uris) }
            if (sources.size < 2) {
                say(R.string.gallery_tool_failed)
                finish()
            } else join()
        }
    }

    /** All at the width of the narrowest, and no wider than a phone screen. */
    private fun load(uris: List<Uri>): List<Bitmap> {
        val decoded = uris.mapNotNull { decodeImage(this, it, 3200) }
        val width = minOf(decoded.minOfOrNull { it.width } ?: return emptyList(), 1440)
        return decoded.map {
            if (it.width == width) it
            else Bitmap.createScaledBitmap(it, width, (it.height.toLong() * width / it.width).toInt().coerceAtLeast(1), true)
        }
    }

    private fun join() {
        if (sources.size < 2) return
        job?.cancel()
        working = true
        val ordered = if (reversed) sources.reversed() else sources
        val cut = trim
        job = lifecycleScope.launch {
            result = withContext(Dispatchers.Default) { stitch(ordered, cut) }
            working = false
            if (result == null) say(R.string.gallery_tool_failed)
        }
    }

    private fun save(source: Uri) {
        val picture = result ?: return
        working = true
        lifecycleScope.launch {
            val saved = withContext(Dispatchers.IO) {
                saveImage(this@StitchActivity, picture, Environment.DIRECTORY_PICTURES + "/Stitched",
                    "long_" + System.currentTimeMillis(), source = source)
            }
            working = false
            if (saved != null) {
                say(R.string.gallery_tool_saved)
                finish()
            } else say(R.string.gallery_tool_failed)
        }
    }

    private companion object {
        const val MAX_PICTURES = 10
    }
}
