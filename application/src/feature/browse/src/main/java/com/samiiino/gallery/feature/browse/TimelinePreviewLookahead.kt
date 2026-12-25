package com.samiiino.gallery.feature.browse

import com.samiiino.gallery.domain.media.MediaTile
import com.samiiino.gallery.domain.media.TimelinePosition
import com.samiiino.gallery.domain.media.TimelineQuery
import com.samiiino.gallery.library.PreviewNeighborSide

internal suspend fun TimelineViewModel.warmupNeighbors(
    query: TimelineQuery,
    revision: Long,
    anchor: TimelinePosition,
    side: PreviewNeighborSide,
    limit: Int,
): List<MediaTile> = warmupReader?.neighbors(query, revision, anchor, side, limit)?.getOrNull().orEmpty()
