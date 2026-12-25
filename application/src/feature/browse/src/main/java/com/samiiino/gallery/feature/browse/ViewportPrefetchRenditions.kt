package com.samiiino.gallery.feature.browse

import com.samiiino.gallery.media.PreviewSource
import com.samiiino.gallery.domain.media.MediaTile
import com.samiiino.gallery.domain.media.TimelinePosition
import com.samiiino.gallery.library.PreviewNeighborSide
import com.samiiino.gallery.media.PreviewViewportDirection
import com.samiiino.gallery.media.PREVIEW_VIEWPORT_MAX_CANDIDATES
import kotlin.math.ceil

typealias PreviewNeighborLookup = suspend (TimelinePosition, PreviewViewportDirection, Int) -> List<MediaTile>

internal fun PreviewViewportDirection.neighborSide(): PreviewNeighborSide = when (this) {
    PreviewViewportDirection.FORWARD -> PreviewNeighborSide.NEXT
    PreviewViewportDirection.BACKWARD -> PreviewNeighborSide.PREVIOUS
}

internal fun pagePrefetchUnits(viewportHeightPx: Float, tileEdgePx: Float, gapPx: Float, columns: Int): Int {
    require(viewportHeightPx >= 0f && tileEdgePx > 0f && gapPx >= 0f && columns > 0)
    return ceil((viewportHeightPx + gapPx) / (tileEdgePx + gapPx)).toInt().coerceAtLeast(1) * columns
}

internal data class ViewportPrefetchCandidate(val source: PreviewSource?, val units: Int = 1) {
    init { require(units > 0) }
}

internal fun selectViewportPrefetchSources(
    candidates: List<ViewportPrefetchCandidate>,
    nearUnits: Int,
): List<PreviewSource> {
    require(nearUnits >= 0)
    var usedUnits = 0
    return buildList {
        for (candidate in candidates) {
            usedUnits += candidate.units
            val source = candidate.source ?: continue
            if (size == PREVIEW_VIEWPORT_MAX_CANDIDATES) break
            add(if (usedUnits <= nearUnits || source.cover || source.actualEdgePx <= FAR_PREVIEW_EDGE_PX) source
                else source.copy(actualEdgePx = FAR_PREVIEW_EDGE_PX))
        }
    }
}

internal const val FAR_PREVIEW_EDGE_PX = 128
