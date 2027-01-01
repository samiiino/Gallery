package com.samiiino.gallery.tools

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.provider.MediaStore
import android.util.Size
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import com.samiiino.gallery.domain.media.MediaKey
import com.samiiino.gallery.domain.media.MediaKind
import com.samiiino.gallery.library.HiddenMedia
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

internal data class DeviceItem(
    val uri: Uri,
    val id: Long,
    val volume: String,
    val video: Boolean,
    val size: Long,
    val added: Long,
    val path: String,
    val bucket: Long,
    val bucketName: String,
    /** When it was taken in milliseconds, or when it was added if the file does not say. */
    val taken: Long = added * 1000,
    /** Length of a video in milliseconds, zero for a photo. */
    val duration: Long = 0,
)

/** Every photo and video on the device that is not trashed, newest first. */
internal fun queryDeviceMedia(context: Context): List<DeviceItem> {
    val found = mutableListOf<DeviceItem>()
    val columns = arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.VOLUME_NAME, MediaStore.MediaColumns.SIZE,
        MediaStore.MediaColumns.DATE_ADDED, MediaStore.MediaColumns.RELATIVE_PATH, MediaStore.MediaColumns.BUCKET_ID,
        MediaStore.MediaColumns.BUCKET_DISPLAY_NAME, MediaStore.MediaColumns.DATE_TAKEN,
        MediaStore.MediaColumns.DURATION)
    listOf(false, true).forEach { video ->
        val all = if (video) MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
            else MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        context.contentResolver.query(all, columns, null, null, null)?.use { row ->
            while (row.moveToNext()) {
                val id = row.getLong(0)
                val volume = row.getString(1) ?: continue
                val base = if (video) MediaStore.Video.Media.getContentUri(volume)
                    else MediaStore.Images.Media.getContentUri(volume)
                found += DeviceItem(ContentUris.withAppendedId(base, id), id, volume, video, row.getLong(2),
                    row.getLong(3), row.getString(4).orEmpty(), row.getLong(5), row.getString(6).orEmpty(),
                    row.getLong(7).takeIf { it > 0 } ?: row.getLong(3) * 1000,
                    if (video) row.getLong(8) else 0)
            }
        }
    }
    return found.sortedByDescending { it.added }
}

/** Drops anything the user hid. If that cannot be read, nothing is shown rather than too much. */
internal suspend fun HiddenMedia.visible(items: List<DeviceItem>): List<DeviceItem> {
    val content = observe().first().getOrNull() ?: return emptyList()
    val hidden = content.items.mapTo(HashSet()) { Triple(it.media.key.volumeName, it.media.key.kind, it.media.key.mediaStoreId) }
    val albums = content.albums.isNotEmpty()
    return items.filter { item ->
        val kind = if (item.video) MediaKind.VIDEO else MediaKind.IMAGE
        if (Triple(item.volume, kind, item.id) in hidden) return@filter false
        if (!albums) return@filter true
        val key = MediaKey.create(item.volume, kind, item.id).getOrNull() ?: return@filter false
        inHiddenAlbum(key).getOrNull() == false
    }
}

internal fun loadSmall(context: Context, uri: Uri, edge: Int): Bitmap? = try {
    context.contentResolver.loadThumbnail(uri, Size(edge, edge), null)
} catch (_: IOException) {
    null
} catch (_: SecurityException) {
    null
}

@Composable
internal fun Thumbnail(uri: Uri, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val bitmap by produceState<Bitmap?>(null, uri) {
        value = withContext(Dispatchers.IO) { loadSmall(context, uri, 256) }
    }
    Box(modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
        bitmap?.let { Image(it.asImageBitmap(), null, Modifier.matchParentSize(), contentScale = ContentScale.Crop) }
    }
}
