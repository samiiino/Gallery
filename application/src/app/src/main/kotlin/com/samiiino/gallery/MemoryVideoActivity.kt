package com.samiiino.gallery

import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.view.WindowManager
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.samiiino.gallery.design.MusicChoice
import com.samiiino.gallery.media.VideoTools
import com.samiiino.gallery.preferences.PreferenceStore
import com.samiiino.gallery.tools.Thumbnail
import com.samiiino.gallery.tools.chosenUris
import com.samiiino.gallery.tools.publishFile
import com.samiiino.gallery.tools.say
import com.samiiino.gallery.tools.setToolContent
import com.samiiino.gallery.tools.shareFiles
import dagger.hilt.android.AndroidEntryPoint
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Saves the photos of a memory as a video, with the chosen song. */
@AndroidEntryPoint
class MemoryVideoActivity : AppCompatActivity() {
    @Inject lateinit var preferenceStore: PreferenceStore

    private var seconds by mutableIntStateOf(3)
    private var withMusic by mutableStateOf(true)
    private var song by mutableStateOf<Uri?>(null)
    private var working by mutableStateOf(false)
    private var saved by mutableStateOf<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val all = intent.chosenUris()
        // Spread across the whole memory when there are too many to show them all.
        val pictures = if (all.size <= MOST) all else List(MOST) { all[(it.toLong() * all.size / MOST).toInt()] }
        if (pictures.isEmpty()) {
            say(R.string.gallery_video_no_photos)
            return finish()
        }
        setToolContent(preferenceStore, R.string.gallery_memory_video_title) {
            LazyVerticalGrid(GridCells.Adaptive(80.dp), Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(2.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                items(pictures, key = Uri::toString) { Thumbnail(it, Modifier.aspectRatio(1f)) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(2, 3, 5).forEach {
                    FilterChip(selected = seconds == it, onClick = { seconds = it },
                        label = { Text(stringResource(R.string.gallery_memory_video_seconds, it)) })
                }
            }
            if (song != null) FilterChip(selected = withMusic, onClick = { withMusic = !withMusic },
                label = { Text(stringResource(R.string.gallery_music_title)) })
            if (working) {
                Text(stringResource(R.string.gallery_video_working))
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }
            Button(onClick = { make(pictures) }, enabled = !working,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                Text(stringResource(R.string.gallery_memory_video_save))
            }
            saved?.let { video ->
                OutlinedButton(onClick = { shareFiles(listOf(video), "video/mp4") }, Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.gallery_share))
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        song = MusicChoice.song(this)
    }

    private fun make(pictures: List<Uri>) {
        working = true
        val music = song.takeIf { withMusic }
        val each = seconds * 1000L
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        lifecycleScope.launch {
            val work = File(cacheDir, "memory_${System.currentTimeMillis()}.mp4")
            val result = try {
                if (VideoTools.slideshow(this@MemoryVideoActivity, pictures, music, each, work)) {
                    withContext(Dispatchers.IO) {
                        publishFile(this@MemoryVideoActivity, work, MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                            Environment.DIRECTORY_MOVIES + "/Gallery", "memory_${System.currentTimeMillis() / 1000}.mp4",
                            "video/mp4")
                    }
                } else null
            } finally {
                work.delete()
            }
            working = false
            saved = result
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            say(if (result != null) R.string.gallery_tool_saved else R.string.gallery_tool_failed)
        }
    }

    private companion object {
        const val MOST = 60
    }
}
