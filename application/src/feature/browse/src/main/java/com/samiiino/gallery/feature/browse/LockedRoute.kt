package com.samiiino.gallery.feature.browse

import android.text.BidiFormatter
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.samiiino.gallery.design.GalleryEmptyState
import com.samiiino.gallery.design.GalleryErrorState
import com.samiiino.gallery.design.GalleryIconGlyph
import com.samiiino.gallery.design.GalleryLoadingState
import com.samiiino.gallery.design.GalleryOverflowItem
import com.samiiino.gallery.design.GalleryRegionAwareRootLayout
import com.samiiino.gallery.design.GalleryTopAppBar
import com.samiiino.gallery.design.GalleryTopAppBarIconButton
import com.samiiino.gallery.domain.media.AlbumId
import com.samiiino.gallery.domain.media.FolderId
import com.samiiino.gallery.domain.media.MediaCollection
import com.samiiino.gallery.domain.media.MediaCollectionMembership
import com.samiiino.gallery.domain.media.MediaTile
import com.samiiino.gallery.domain.media.MediaViewingRequest
import com.samiiino.gallery.domain.media.ShareLock
import com.samiiino.gallery.domain.media.ViewerReturnReceipt
import com.samiiino.gallery.domain.media.ViewerReturnRequest
import com.samiiino.gallery.media.PreviewRenderer
import com.samiiino.gallery.media.PreviewRequest
import com.samiiino.gallery.preferences.MediaGridSurface
import com.samiiino.gallery.preferences.PreferenceLoadState
import com.samiiino.gallery.preferences.PreferenceStore
import com.samiiino.gallery.preferences.TimelineGridColumnChoice
import com.samiiino.gallery.preferences.TimelineGridProfile

typealias MediaLockAction = (ShareLock) -> Unit

@Composable
fun LockedRoute(
    hiltViewModelFactory: ViewModelProvider.Factory,
    previewRenderer: PreviewRenderer,
    onUnlock: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenMedia: ((MediaViewingRequest) -> Unit)? = null,
    viewerReturn: ViewerReturnRequest? = null,
    onViewerReturnPlaced: (ViewerReturnReceipt) -> Unit = {},
    preferenceStore: PreferenceStore? = null,
) {
    val model: LockedViewModel = viewModel(factory = hiltViewModelFactory)
    val state by model.state.collectAsStateWithLifecycle()
    val receipt by model.receipt.collectAsStateWithLifecycle()
    LaunchedEffect(receipt) { receipt?.let(onViewerReturnPlaced) }
    val preview = rememberOpenMediaPreview(previewRenderer) { tile ->
        onOpenMedia?.invoke(MediaViewingRequest(MediaCollection(MediaCollectionMembership.Locked), tile))
    }
    val preferences = preferenceStore?.state?.collectAsStateWithLifecycle(null)?.value as? PreferenceLoadState.Ready
    val columns: (TimelineGridProfile) -> TimelineGridColumnChoice = { profile ->
        preferences?.preferences?.mediaGridDensity(MediaGridSurface.ALBUM_CONTENT, profile)
            ?.let { TimelineGridColumnChoice.valueOf(it.name) } ?: TimelineGridColumnChoice.AUTOMATIC
    }
    val title = when (val lock = (state as? LockedState.Ready)?.lock) {
        is ShareLock.Album -> lock.album.isolatedDisplayName()
        is ShareLock.Folder -> BidiFormatter.getInstance().unicodeWrap(lock.folder.name)
        is ShareLock.Items, null -> stringResource(R.string.browse_title_locked)
    }
    GalleryRegionAwareRootLayout(layoutRegions = emptyList(), ready = false,
        modifier = modifier.fillMaxSize().semantics { testTagsAsResourceId = true },
        header = {
            GalleryTopAppBar(title, actions = {
                GalleryTopAppBarIconButton(GalleryIconGlyph.UNLOCK, stringResource(R.string.browse_locked_unlock), onUnlock,
                    Modifier.testTag("locked-unlock"))
            })
        }) { _, _, _, regionModifier ->
        Column(regionModifier) {
            val body = Modifier.weight(1f)
            when (val current = state) {
                LockedState.Loading -> GalleryLoadingState(stringResource(R.string.browse_locked_loading), body)
                LockedState.Failed -> GalleryErrorState(stringResource(R.string.browse_locked_unavailable), model::retry, body)
                is LockedState.Ready -> if (current.items.isEmpty()) {
                    LaunchedEffect(viewerReturn) { viewerReturn?.let { model.placed(it, false) } }
                    GalleryEmptyState(stringResource(R.string.browse_locked_empty_title),
                        stringResource(R.string.browse_locked_empty_message), body)
                } else HiddenAlbumGrid(current.items, preview, columns, viewerReturn, model::placed, body)
            }
        }
    }
}

@Composable
private fun rememberOpenMediaPreview(renderer: PreviewRenderer, onOpen: (MediaTile) -> Unit): TimelinePreview {
    val open by rememberUpdatedState(onOpen)
    return remember(renderer) {
        object : TimelinePreview {
            override val ownsSemantics = true
            @Composable
            override fun invoke(
                tile: MediaTile,
                contentDescription: String,
                failureDescription: String,
                settledTileEdgePx: Int,
                modifier: Modifier,
            ) {
                Box(modifier.clickable(role = Role.Button, onClickLabel = stringResource(R.string.browse_open_item)) { open(tile) }
                    .semantics { this.contentDescription = contentDescription }
                    .testTag("locked-media:${tile.key.volumeName}:${tile.key.kind}:${tile.key.mediaStoreId}")) {
                    renderer(PreviewRequest(tile.toPreviewSource(settledTileEdgePx), contentDescription, failureDescription),
                        Modifier.fillMaxSize().clearAndSetSemantics {})
                }
            }
        }
    }
}

@Composable
internal fun lockItem(label: Int, onLock: () -> Unit) =
    GalleryOverflowItem(stringResource(label), icon = Icons.Rounded.Lock, onClick = onLock)

internal fun AlbumId.lock() = ShareLock.Album(this)

internal fun FolderId.lock() = ShareLock.Folder(this)
