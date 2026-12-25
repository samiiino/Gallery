package com.samiiino.gallery.feature.browse

import com.samiiino.gallery.domain.media.TimelineDayIndex
import com.samiiino.gallery.domain.media.TimelineDirection
import com.samiiino.gallery.domain.media.TimelineQuery
import com.samiiino.gallery.media.PreviewPrefetchLifecycle

internal val EMPTY_PREVIEW_PREFETCH = PreviewPrefetchLifecycle { _, _ -> }

internal fun timelineTestNavigation(
    epochDays: Iterable<Long>,
    direction: TimelineDirection = TimelineDirection.NEWEST_FIRST,
): TimelineNavigation {
    val index = TimelineDayIndex.Builder(7, "UTC").apply {
        epochDays.distinct().sorted().forEach { append(it, 12) }
    }.build()
    return TimelineNavigation(index, direction, 3, 115f, 360f, 4f, 4f, 40f, 4f)
}

internal fun timelineTestRequest(position: TimelineNavigationPosition, contentFraction: Float, handleFraction: Float?, id: Long = 1) =
    TimelineNavigationRequest(id, TimelineGenerationIdentity(1, TimelineQuery(TimelineDirection.NEWEST_FIRST, "UTC")),
        7, position, contentFraction = contentFraction, handleFraction = handleFraction)
