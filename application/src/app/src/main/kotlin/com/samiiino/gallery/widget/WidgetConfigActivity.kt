package com.samiiino.gallery.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.samiiino.gallery.R
import com.samiiino.gallery.library.HiddenMedia
import com.samiiino.gallery.preferences.PreferenceStore
import com.samiiino.gallery.tools.DeviceItem
import com.samiiino.gallery.tools.Thumbnail
import com.samiiino.gallery.tools.queryDeviceMedia
import com.samiiino.gallery.tools.setToolContent
import com.samiiino.gallery.tools.visible
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Asked by the launcher when the widget is placed. */
@AndroidEntryPoint
class WidgetConfigActivity : AppCompatActivity() {
    @Inject lateinit var preferenceStore: PreferenceStore
    @Inject lateinit var hidden: HiddenMedia
    private var photos by mutableStateOf(emptyList<DeviceItem>())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(Activity.RESULT_CANCELED)
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID) return finish()
        setToolContent(preferenceStore, R.string.gallery_widget_choose) {
            val albums = photos.groupBy { it.bucket }.values.toList()
            LazyVerticalGrid(GridCells.Adaptive(104.dp), horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                item(span = { GridItemSpan(maxLineSpan) }) { Text(stringResource(R.string.gallery_widget_albums)) }
                items(albums, key = { "album" + it.first().bucket }) { album ->
                    Column(Modifier.clickable { choose(id, null, album.first().bucket) }) {
                        Thumbnail(album.first().uri, Modifier.fillMaxWidth().aspectRatio(1f))
                        Text(album.first().bucketName, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelMedium)
                    }
                }
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(stringResource(R.string.gallery_widget_photos), Modifier.padding(top = 12.dp))
                }
                items(photos.take(300), key = { it.uri.toString() }) { photo ->
                    Thumbnail(photo.uri, Modifier.aspectRatio(1f).clickable { choose(id, photo, null) })
                }
            }
        }
        lifecycleScope.launch {
            photos = withContext(Dispatchers.IO) {
                try {
                    hidden.visible(queryDeviceMedia(this@WidgetConfigActivity).filter { !it.video })
                } catch (_: SecurityException) {
                    emptyList()
                }
            }
        }
    }

    private fun choose(id: Int, photo: DeviceItem?, album: Long?) {
        val edit = PhotoWidget.choices(this).edit().remove(PhotoWidget.photoKey(id)).remove(PhotoWidget.albumKey(id))
        if (photo != null) edit.putString(PhotoWidget.photoKey(id), photo.uri.toString())
        if (album != null) edit.putLong(PhotoWidget.albumKey(id), album)
        edit.apply()
        lifecycleScope.launch {
            withContext(Dispatchers.IO) { PhotoWidget.refresh(applicationContext, intArrayOf(id)) }
            setResult(Activity.RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
            finish()
        }
    }
}
