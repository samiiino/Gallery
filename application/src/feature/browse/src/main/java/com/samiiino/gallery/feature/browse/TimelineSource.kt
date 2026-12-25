package com.samiiino.gallery.feature.browse

import android.os.Bundle
import androidx.core.os.bundleOf
import androidx.lifecycle.SavedStateHandle
import arrow.core.Either
import com.samiiino.gallery.domain.media.AlbumId
import com.samiiino.gallery.domain.media.MediaCollectionMembership
import com.samiiino.gallery.domain.media.MediaSortField
import com.samiiino.gallery.domain.media.TimelineDirection
import com.samiiino.gallery.library.AlbumReader
import com.samiiino.gallery.library.AlbumTimelineReader
import com.samiiino.gallery.library.AlbumWarmupReader
import com.samiiino.gallery.library.TimelineReader
import com.samiiino.gallery.library.TimelineWarmupReader
import com.samiiino.gallery.preferences.MediaGridDensity
import com.samiiino.gallery.preferences.MediaGridSurface
import com.samiiino.gallery.preferences.PreferenceStore
import com.samiiino.gallery.preferences.PreferenceUpdateFailure
import com.samiiino.gallery.preferences.TimelineGridColumnChoice
import com.samiiino.gallery.preferences.TimelineGridProfile
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private const val ALBUM_VOLUME = "timeline.album.volume"
private const val ALBUM_PATH = "timeline.album.path"

fun timelineAlbumArguments(album: AlbumId): Bundle = bundleOf(ALBUM_VOLUME to album.volumeName, ALBUM_PATH to album.relativePath)

internal fun SavedStateHandle.timelineAlbum(): AlbumId? {
    val volume = get<String>(ALBUM_VOLUME) ?: return null
    return AlbumId(volume, get<String>(ALBUM_PATH) ?: return null)
}

private const val SORT_DIRECTION = "timeline.sort.direction"
private const val SORT_FIELD = "timeline.sort.field"

internal fun timelineSortArguments(arguments: Bundle?, field: MediaSortField, direction: TimelineDirection): Bundle =
    Bundle(arguments ?: Bundle.EMPTY).apply {
        putString(SORT_DIRECTION, direction.name)
        putString(SORT_FIELD, field.name)
    }

internal fun SavedStateHandle.timelineSortDirection(): TimelineDirection =
    TimelineDirection.entries.firstOrNull { it.name == get<String>(SORT_DIRECTION) } ?: TimelineDirection.NEWEST_FIRST

internal fun SavedStateHandle.timelineSortField(): MediaSortField =
    MediaSortField.entries.firstOrNull { it.name == get<String>(SORT_FIELD) } ?: MediaSortField.DATE_TAKEN

internal fun SavedStateHandle.writeTimelineSort(field: MediaSortField, direction: TimelineDirection) {
    this[SORT_DIRECTION] = direction.name
    this[SORT_FIELD] = field.name
}

internal class TimelineSource(
    val reader: TimelineReader,
    val warmup: TimelineWarmupReader?,
    val membership: MediaCollectionMembership,
    val writeGridColumns: suspend (TimelineGridProfile, TimelineGridColumnChoice) -> Either<PreferenceUpdateFailure, Unit>,
) {
    companion object {
        fun of(
            handle: SavedStateHandle,
            timelineReader: TimelineReader,
            timelineWarmup: TimelineWarmupReader,
            albumReader: AlbumReader,
            albumWarmup: AlbumWarmupReader,
            preferences: PreferenceStore,
        ): TimelineSource {
            val album = handle.timelineAlbum() ?: return TimelineSource(timelineReader, timelineWarmup,
                MediaCollectionMembership.Timeline, preferences::updateTimelineGridColumns)
            val reader = AlbumTimelineReader(album, albumReader, albumWarmup)
            return TimelineSource(reader, reader, MediaCollectionMembership.Album(album), { profile, choice ->
                preferences.updateMediaGridDensity(MediaGridSurface.ALBUM_CONTENT, profile, MediaGridDensity.valueOf(choice.name))
            })
        }
    }
}

internal class TimelineGridPreferenceWriter(
    private val write: suspend (TimelineGridProfile, TimelineGridColumnChoice) -> Either<PreferenceUpdateFailure, Unit>,
) {
    private val mutex = Mutex()

    suspend fun update(profile: TimelineGridProfile, choice: TimelineGridColumnChoice): TimelineGridPreferenceWriteResult =
        mutex.withLock {
            when (write(profile, choice)) {
                is Either.Right -> TimelineGridPreferenceWriteResult.SAVED
                is Either.Left -> TimelineGridPreferenceWriteResult.FAILED
            }
        }
}
