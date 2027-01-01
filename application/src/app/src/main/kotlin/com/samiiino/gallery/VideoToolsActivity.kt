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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.samiiino.gallery.media.VideoTools
import com.samiiino.gallery.preferences.PreferenceStore
import com.samiiino.gallery.tools.Thumbnail
import com.samiiino.gallery.tools.chosenUris
import com.samiiino.gallery.tools.displayName
import com.samiiino.gallery.tools.publishFile
import com.samiiino.gallery.tools.say
import com.samiiino.gallery.tools.setToolContent
import dagger.hilt.android.AndroidEntryPoint
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Joins clips, or saves a video without sound or its sound alone. */
@AndroidEntryPoint
class VideoToolsActivity : AppCompatActivity() {
    @Inject lateinit var preferenceStore: PreferenceStore

    private var clips by mutableStateOf(emptyList<Uri>())
    private var working by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        clips = intent.chosenUris()
        if (clips.isEmpty()) return finish()
        setToolContent(preferenceStore, R.string.gallery_video_title) {
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(clips) { index, clip ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Thumbnail(clip, Modifier.size(72.dp).aspectRatio(1f))
                        Text("${index + 1}", Modifier.weight(1f).padding(start = 12.dp))
                        if (index > 0) TextButton(enabled = !working, onClick = {
                            clips = clips.toMutableList().apply { add(index - 1, removeAt(index)) }
                        }) { Text(stringResource(R.string.gallery_video_up)) }
                    }
                }
            }
            if (working) {
                Text(stringResource(R.string.gallery_video_working))
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }
            if (clips.size > 1) {
                Action(R.string.gallery_video_join) {
                    run(".mp4", R.string.gallery_video_join) { VideoTools.join(this@VideoToolsActivity, clips, it) }
                }
            } else {
                Action(R.string.gallery_video_mute) {
                    run(".mp4", R.string.gallery_video_mute) { VideoTools.mute(this@VideoToolsActivity, clips.first(), it) }
                }
                Action(R.string.gallery_video_audio) {
                    run(".m4a", R.string.gallery_video_audio) { VideoTools.audio(this@VideoToolsActivity, clips.first(), it) }
                }
            }
        }
    }

    @androidx.compose.runtime.Composable
    private fun Action(label: Int, onClick: () -> Unit) {
        Button(onClick = onClick, enabled = !working, modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
            Text(stringResource(label))
        }
    }

    private fun run(extension: String, job: Int, export: suspend (File) -> Boolean) {
        working = true
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        lifecycleScope.launch {
            val work = File(cacheDir, "video_tool_" + System.currentTimeMillis() + extension)
            val saved = try {
                export(work) && withContext(Dispatchers.IO) {
                    val sound = extension == ".m4a"
                    val source = displayName(this@VideoToolsActivity, clips.first())?.substringBeforeLast('.') ?: "video"
                    val tag = when (job) {
                        R.string.gallery_video_join -> "joined"
                        R.string.gallery_video_mute -> "muted"
                        else -> "audio"
                    }
                    publishFile(this@VideoToolsActivity, work,
                        if (sound) MediaStore.Audio.Media.EXTERNAL_CONTENT_URI else MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                        (if (sound) Environment.DIRECTORY_MUSIC else Environment.DIRECTORY_MOVIES) + "/Gallery",
                        source + "_" + tag + "_" + System.currentTimeMillis() / 1000 + extension,
                        if (sound) "audio/mp4" else "video/mp4") != null
                }
            } finally {
                work.delete()
            }
            working = false
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            say(if (saved) R.string.gallery_tool_saved else R.string.gallery_tool_failed)
            if (saved) finish()
        }
    }
}
