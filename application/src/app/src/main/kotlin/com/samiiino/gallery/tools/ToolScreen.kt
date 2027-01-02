package com.samiiino.gallery.tools

import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.samiiino.gallery.design.GalleryPalette
import com.samiiino.gallery.design.GalleryTheme
import com.samiiino.gallery.design.GalleryThemeMode
import com.samiiino.gallery.integration.toGalleryPalette
import com.samiiino.gallery.integration.toGalleryThemeMode
import com.samiiino.gallery.preferences.PreferenceLoadState
import com.samiiino.gallery.preferences.PreferenceStore

@Suppress("DEPRECATION")
internal fun android.content.Intent.chosenUris(): List<android.net.Uri> =
    getParcelableArrayListExtra<android.net.Uri>("uris").orEmpty()

internal fun android.content.Context.say(message: Int) =
    android.widget.Toast.makeText(this, message, android.widget.Toast.LENGTH_SHORT).show()

internal fun android.content.Context.shareFiles(uris: List<android.net.Uri>, type: String) {
    if (uris.isEmpty()) return
    val send = android.content.Intent(if (uris.size == 1) android.content.Intent.ACTION_SEND
        else android.content.Intent.ACTION_SEND_MULTIPLE).setType(type)
    if (uris.size == 1) send.putExtra(android.content.Intent.EXTRA_STREAM, uris.first())
    else send.putParcelableArrayListExtra(android.content.Intent.EXTRA_STREAM, ArrayList(uris))
    // The clip carries the permission to read each file.
    send.clipData = android.content.ClipData.newRawUri(null, uris.first()).apply {
        uris.drop(1).forEach { addItem(android.content.ClipData.Item(it)) }
    }
    send.addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
    startActivity(android.content.Intent.createChooser(send, null))
}

/** A titled, themed screen for the small tools. */
internal fun AppCompatActivity.setToolContent(
    store: PreferenceStore,
    title: Int,
    content: @Composable ColumnScope.() -> Unit,
) {
    enableEdgeToEdge()
    setContent {
        val loaded by store.state.collectAsStateWithLifecycle(initialValue = PreferenceLoadState.Loading as PreferenceLoadState)
        val preferences = (loaded as? PreferenceLoadState.Ready)?.preferences
        GalleryTheme(preferences?.theme?.toGalleryThemeMode() ?: GalleryThemeMode.SYSTEM,
            preferences?.palette?.toGalleryPalette() ?: GalleryPalette.DYNAMIC) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                Column(Modifier.windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 12.dp)) {
                    Text(androidx.compose.ui.res.stringResource(title), Modifier.padding(vertical = 12.dp),
                        style = MaterialTheme.typography.headlineSmall)
                    content()
                }
            }
        }
    }
}
