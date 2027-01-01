package com.samiiino.gallery

import android.graphics.Bitmap
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.samiiino.gallery.preferences.PreferenceStore
import com.samiiino.gallery.tools.chosenUris
import com.samiiino.gallery.tools.decodeImage
import com.samiiino.gallery.tools.say
import com.samiiino.gallery.tools.setToolContent
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Two pictures on top of each other, split by a line that follows the finger. */
@AndroidEntryPoint
class CompareActivity : AppCompatActivity() {
    @Inject lateinit var preferenceStore: PreferenceStore

    private var pictures by mutableStateOf<List<Bitmap>>(emptyList())
    private var split by mutableFloatStateOf(0.5f)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val uris = intent.chosenUris().take(2)
        if (uris.size < 2) return finish()
        setToolContent(preferenceStore, R.string.gallery_compare_title) {
            val line = MaterialTheme.colorScheme.primary
            Box(
                Modifier.fillMaxWidth().weight(1f)
                    .pointerInput(Unit) { detectTapGestures { split = it.x / size.width } }
                    .pointerInput(Unit) {
                        detectDragGestures { change, _ -> split = (change.position.x / size.width).coerceIn(0f, 1f) }
                    },
                contentAlignment = Alignment.Center,
            ) {
                if (pictures.size < 2) CircularProgressIndicator() else {
                    Image(pictures[1].asImageBitmap(), null, Modifier.fillMaxSize().drawWithContent {
                        clipRect(left = size.width * split) { this@drawWithContent.drawContent() }
                    }, contentScale = ContentScale.Fit)
                    Image(pictures[0].asImageBitmap(), null, Modifier.fillMaxSize().drawWithContent {
                        clipRect(right = size.width * split) { this@drawWithContent.drawContent() }
                        val x = size.width * split
                        drawLine(line, Offset(x, 0f), Offset(x, size.height), 3.dp.toPx())
                        drawCircle(line, 14.dp.toPx(), Offset(x, size.height / 2))
                    }, contentScale = ContentScale.Fit)
                }
            }
            OutlinedButton(onClick = { pictures = pictures.reversed() }, Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.gallery_compare_swap))
            }
        }
        lifecycleScope.launch {
            val loaded = withContext(Dispatchers.IO) { uris.mapNotNull { decodeImage(this@CompareActivity, it, 2048) } }
            if (loaded.size < 2) {
                say(R.string.gallery_tool_failed)
                finish()
            } else pictures = loaded
        }
    }
}
