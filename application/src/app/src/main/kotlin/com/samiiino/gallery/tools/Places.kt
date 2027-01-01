package com.samiiino.gallery.tools

import android.annotation.SuppressLint
import android.content.Context
import android.media.ExifInterface
import android.media.MediaMetadataRetriever
import android.provider.MediaStore

internal data class Place(val latitude: Float, val longitude: Float)

/** Where a file says it was made, or null. Needs the media location permission for the real values. */
@SuppressLint("ExifInterface")
internal fun readPlace(context: Context, item: DeviceItem): Place? = try {
    val original = MediaStore.setRequireOriginal(item.uri)
    val found = if (item.video) {
        val reader = MediaMetadataRetriever()
        try {
            reader.setDataSource(context, original)
            // Written as +51.5074-000.1278/
            reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_LOCATION)
                ?.let { Regex("([+-][0-9.]+)([+-][0-9.]+)").find(it) }
                ?.let { Place(it.groupValues[1].toFloat(), it.groupValues[2].toFloat()) }
        } finally {
            reader.release()
        }
    } else {
        context.contentResolver.openInputStream(original)?.use {
            val values = FloatArray(2)
            @Suppress("DEPRECATION")
            if (ExifInterface(it).getLatLong(values)) Place(values[0], values[1]) else null
        }
    }
    found?.takeIf { it.latitude in -90f..90f && it.longitude in -180f..180f && (it.latitude != 0f || it.longitude != 0f) }
} catch (_: Exception) {
    // Unreadable or damaged files simply have no place.
    null
}
