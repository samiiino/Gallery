package com.samiiino.gallery

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.samiiino.gallery.design.MusicChoice
import com.samiiino.gallery.preferences.PreferenceStore
import com.samiiino.gallery.tools.say
import com.samiiino.gallery.tools.setToolContent
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/** Picks the song that plays under memories and slideshows. */
@AndroidEntryPoint
class MusicActivity : AppCompatActivity() {
    @Inject lateinit var preferenceStore: PreferenceStore

    private var name by mutableStateOf<String?>(null)

    private val pick = registerForActivityResult(ActivityResultContracts.OpenDocument()) { song ->
        if (song != null) choose(song)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        name = MusicChoice.name(this)
        setToolContent(preferenceStore, R.string.gallery_music_title) {
            Text(stringResource(R.string.gallery_music_about), style = MaterialTheme.typography.bodyMedium)
            Text(name ?: stringResource(R.string.gallery_music_none), style = MaterialTheme.typography.titleMedium)
            Button(onClick = { pick.launch(arrayOf("audio/*")) }, Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.gallery_music_pick))
            }
            if (name != null) OutlinedButton(onClick = {
                MusicChoice.set(this@MusicActivity, null, null)
                name = null
            }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.gallery_music_remove)) }
        }
    }

    private fun choose(song: Uri) {
        try {
            contentResolver.takePersistableUriPermission(song, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (_: SecurityException) {
            return say(R.string.gallery_tool_failed)
        }
        val title = contentResolver.query(song, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        } ?: song.lastPathSegment.orEmpty()
        MusicChoice.set(this, song, title)
        name = title
    }
}
