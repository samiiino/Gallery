package com.samiiino.gallery.feature.browse

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.mutableStateMapOf
import com.samiiino.gallery.domain.media.AlbumId
import com.samiiino.gallery.domain.media.MediaSortField
import com.samiiino.gallery.domain.media.TimelineDirection
import com.samiiino.gallery.preferences.TimelineGridColumnChoice
import com.samiiino.gallery.preferences.TimelineGridProfile

/** Grid size and sort order remembered for each album. Albums without their own use the usual ones. */
internal object AlbumViews {
    private var stored: SharedPreferences? = null
    private val values = mutableStateMapOf<String, String>()

    fun load(context: Context) {
        if (stored != null) return
        stored = context.applicationContext.getSharedPreferences("gallery_album_views", Context.MODE_PRIVATE).also {
            it.all.forEach { (key, value) -> if (value is String) values[key] = value }
        }
    }

    private fun key(album: AlbumId, part: String) = part + "|" + album.volumeName + "|" + album.relativePath

    private fun put(key: String, value: String) {
        values[key] = value
        stored?.edit()?.putString(key, value)?.apply()
    }

    fun grid(album: AlbumId, profile: TimelineGridProfile): TimelineGridColumnChoice? {
        val name = values[key(album, "grid_" + profile.name)]
        return TimelineGridColumnChoice.entries.firstOrNull { it.name == name }
    }

    fun setGrid(album: AlbumId, profile: TimelineGridProfile, choice: TimelineGridColumnChoice) =
        put(key(album, "grid_" + profile.name), choice.name)

    fun sort(album: AlbumId): Pair<MediaSortField, TimelineDirection>? {
        val parts = values[key(album, "sort")]?.split(',') ?: return null
        val field = MediaSortField.entries.firstOrNull { it.name == parts.getOrNull(0) } ?: return null
        val direction = TimelineDirection.entries.firstOrNull { it.name == parts.getOrNull(1) } ?: return null
        return field to direction
    }

    fun setSort(album: AlbumId, field: MediaSortField, direction: TimelineDirection) =
        put(key(album, "sort"), field.name + "," + direction.name)
}
