package com.samiiino.gallery.feature.browse

import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import com.samiiino.gallery.domain.media.AlbumId
import com.samiiino.gallery.domain.media.MediaTile
import com.samiiino.gallery.media.LocalPreviewDemandActive
import com.samiiino.gallery.media.PreviewPrefetchLifecycle
import com.samiiino.gallery.media.PreviewViewportDemand
import com.samiiino.gallery.media.PreviewViewportDirection
import kotlinx.coroutines.flow.distinctUntilChanged

@Composable
internal fun AlbumEntryWarmupEffect(
    grid: LazyGridState,
    values: List<AlbumCatalogPagingItem>,
    identity: AlbumCatalogIdentity,
    eligible: Boolean,
    prefetch: PreviewPrefetchLifecycle,
    firstPage: suspend (AlbumId, Long) -> List<MediaTile>,
) {
    val active = LocalPreviewDemandActive.current
    var visible by remember(identity) { mutableStateOf(emptyList<AlbumId>()) }
    LaunchedEffect(grid, values, identity, eligible, active) {
        if (!eligible || !active) { visible = emptyList(); return@LaunchedEffect }
        snapshotFlow {
            grid.layoutInfo.visibleItemsInfo.mapNotNull { info ->
                values.getOrNull(info.index)?.takeIf { value ->
                    value.identity == identity && value.item.summary.id.stableKey() == info.key
                }?.item?.summary?.id
            }.distinct().take(8)
        }.distinctUntilChanged().collect { visible = it }
    }
    visible.forEach { album -> key(album) {
        val media by produceState(emptyList<MediaTile>(), album, identity, eligible, active) {
            if (eligible && active) value = firstPage(album, identity.presentationRevision).take(60)
        }
        val demand = media.takeIf { it.isNotEmpty() }?.let { page ->
            PreviewViewportDemand(identity.generationId, "album-entry:${album.stableKey()}",
                PreviewViewportDirection.FORWARD, emptyList(),
                page.map { it.toPreviewSource(FAR_PREVIEW_EDGE_PX) })
        }
        prefetch(demand, eligible && active)
    } }
}
