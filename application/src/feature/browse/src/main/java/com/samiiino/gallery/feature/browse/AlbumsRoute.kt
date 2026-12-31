package com.samiiino.gallery.feature.browse

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.samiiino.gallery.design.MessageLength
import com.samiiino.gallery.design.GalleryRootLayoutRegion
import com.samiiino.gallery.design.GallerySnackbarHost
import com.samiiino.gallery.design.show
import com.samiiino.gallery.domain.media.AlbumId
import com.samiiino.gallery.library.MediaAccessKind
import com.samiiino.gallery.library.permissionsForMediaAccessRequest
import com.samiiino.gallery.media.PreviewRenderer
import com.samiiino.gallery.media.PreviewRequest
import com.samiiino.gallery.preferences.AppPreferences
import com.samiiino.gallery.preferences.CollectionLayout
import com.samiiino.gallery.preferences.MediaGridSurface
import com.samiiino.gallery.preferences.PreferenceLoadState
import com.samiiino.gallery.preferences.PreferenceStore
import arrow.core.Either
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.launch

@Composable
fun AlbumsRoute(
    hiltViewModelFactory: ViewModelProvider.Factory,
    initialPreferences: AppPreferences,
    preferenceStore: PreferenceStore,
    previewRenderer: PreviewRenderer,
    previewPrefetchLifecycle: com.samiiino.gallery.media.PreviewPrefetchLifecycle,
    onOpenAlbum: (AlbumId) -> Unit,
    onOpenSettings: () -> Unit,
    layoutRegions: List<GalleryRootLayoutRegion>,
    onHideAlbum: AlbumHideAction? = null,
    onLock: MediaLockAction? = null,
    onOpenSearch: (() -> Unit)? = null,
    pick: MediaPick? = null,
) {
    val model: AlbumsViewModel = viewModel(factory = hiltViewModelFactory)
    val covers: CollectionCoverViewModel = viewModel(factory = hiltViewModelFactory)
    val details: AlbumDetailsViewModel = viewModel(factory = hiltViewModelFactory)
    val albumPins: AlbumPinViewModel = viewModel(factory = hiltViewModelFactory)
    val coverPreview = rememberCollectionCoverPreview(covers, previewRenderer)
    val presentation by model.presentation.collectAsStateWithLifecycle()
    val state = presentation.state
    val paging = PagingCollection(
        identity = (state as? AlbumsScreenState.Content)?.identity,
        pages = presentation.pages,
    ).collectAsPresentedPagingCollection()
    val accessLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { model.permissionResult() }
    val requestAccess = {
        val permissions = permissionsForMediaAccessRequest(
            android.os.Build.VERSION.SDK_INT,
            setOf(MediaAccessKind.IMAGE, MediaAccessKind.VIDEO),
        )
        if (permissions.isNotEmpty()) accessLauncher.launch(permissions)
    }
    val preview = remember(previewRenderer) {
        TimelinePreview { tile, description, failure, edge, modifier ->
            previewRenderer(
                PreviewRequest(tile.toPreviewSource(edge), description, failure),
                modifier,
            )
        }
    }
    val loadedPreferences by preferenceStore.state.collectAsStateWithLifecycle(
        PreferenceLoadState.Ready(initialPreferences),
    )
    val preferences = (loadedPreferences as? PreferenceLoadState.Ready)?.preferences ?: initialPreferences
    val snackbar = remember { SnackbarHostState() }
    AlbumViews.load(androidx.compose.ui.platform.LocalContext.current)
    val preferenceWriteMutex = remember { Mutex() }
    val scope = rememberCoroutineScope()
    val writeFailed = stringResource(R.string.browse_preference_update_failed)
    var hideRequest by rememberAlbumChangeRequest()
    PinWriteFeedback(albumPins.writeFailed, snackbar)
    CompositionLocalProvider(LocalPinnedMarker provides preferences.pinnedMarker) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val profile = resolveTimelineGridProfile(maxWidth.value)
            AlbumsScreen(
                state = state,
                items = paging.items,
                pagingIdentity = paging.identity,
                preview = preview,
                coverPreview = coverPreview,
                prefetch = previewPrefetchLifecycle,
                onWarmupAlbumPage = { album, revision ->
                    val own = AlbumViews.sort(album)
                    model.warmupPage(album, revision, own?.second ?: preferences.albumContentSortDirection,
                        own?.first ?: preferences.albumContentSortField)
                },
                onAlbumDetails = details::show,
                onHideAlbum = onHideAlbum?.let { { album, name, count -> hideRequest = AlbumChangeRequest(album, name, count) } },
                onTogglePin = if (pick == null) albumPins::setPinned else null,
                onLockAlbum = onLock?.let { lock -> { album -> lock(album.lock()) } },
                onOpenAlbum = onOpenAlbum,
                onOpenSettings = onOpenSettings,
                onOpenSearch = onOpenSearch,
                pick = pick,
                onRequestAccess = requestAccess,
                onRetry = model::retry,
                onAnchorChanged = model::updateAnchor,
                layoutRegions = layoutRegions,
                layout = preferences.albumsLayout,
                gridConfiguration = preferences.collectionGridConfiguration(MediaGridSurface.ALBUMS, maxWidth.value),
                onGridDensityChanged = { density ->
                    preferenceWriteMutex.withLock {
                        when (preferenceStore.updateMediaGridDensity(MediaGridSurface.ALBUMS, profile, density)) {
                            is Either.Right -> TimelineGridPreferenceWriteResult.SAVED
                            is Either.Left -> {
                                scope.launch { snackbar.show(writeFailed, MessageLength.MEDIUM) }
                                TimelineGridPreferenceWriteResult.FAILED
                            }
                        }
                    }
                },
                onLayoutChanged = {
                    scope.launch {
                        preferenceWriteMutex.withLock {
                            val next = when (preferences.albumsLayout) {
                                CollectionLayout.GRID -> CollectionLayout.LIST
                                CollectionLayout.LIST -> CollectionLayout.GRID
                            }
                            if (preferenceStore.updateAlbumsLayout(next) is Either.Left) {
                                snackbar.show(writeFailed, MessageLength.MEDIUM)
                            }
                        }
                    }
                },
            )
            GallerySnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
        }
    }
    AlbumDetailsSheet(details)
    val hiding = hideRequest
    if (hiding != null && onHideAlbum != null) HideAlbumWithPins(hiding, hiltViewModelFactory, onDismiss = { hideRequest = null }) { removal ->
        hideRequest = null
        onHideAlbum(hiding.album, removal)
    }
}
