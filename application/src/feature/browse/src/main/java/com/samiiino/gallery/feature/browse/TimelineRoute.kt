package com.samiiino.gallery.feature.browse

import com.samiiino.gallery.domain.media.MediaTile

import com.samiiino.gallery.domain.media.PinScope

import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.Icons
import android.os.Bundle
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.LaunchedEffect
import com.samiiino.gallery.design.MessageLength
import com.samiiino.gallery.design.GallerySnackbarHost
import com.samiiino.gallery.design.show
import com.samiiino.gallery.domain.media.AlbumId
import com.samiiino.gallery.preferences.MediaGridSurface
import com.samiiino.gallery.preferences.MediaSortSurface
import com.samiiino.gallery.preferences.TimelineGridColumnChoice
import com.samiiino.gallery.domain.media.MediaViewingRequest
import com.samiiino.gallery.domain.media.TimelinePosition
import com.samiiino.gallery.domain.media.ViewerReturnRequest
import com.samiiino.gallery.domain.media.ViewerReturnReceipt
import com.samiiino.gallery.domain.media.MediaCollection
import com.samiiino.gallery.domain.media.MediaCollectionMembership
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.DEFAULT_ARGS_KEY
import androidx.lifecycle.HasDefaultViewModelProviderFactory
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.MutableCreationExtras
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.paging.PagingData
import androidx.paging.LoadState
import com.samiiino.gallery.design.GalleryOverflowItem
import com.samiiino.gallery.design.GalleryRootLayoutRegion
import com.samiiino.gallery.library.permissionsForMediaAccessRequest
import com.samiiino.gallery.library.MediaSelectionScope
import com.samiiino.gallery.media.PreviewPrefetchLifecycle
import com.samiiino.gallery.media.PreviewRenderer
import com.samiiino.gallery.media.PreviewRequest
import com.samiiino.gallery.media.PreviewSource
import com.samiiino.gallery.preferences.AppPreferences
import com.samiiino.gallery.preferences.AppToggle
import com.samiiino.gallery.preferences.PreferenceLoadState
import com.samiiino.gallery.preferences.PreferenceStore
import com.samiiino.gallery.preferences.TimelineGridProfile
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.MutableStateFlow

internal const val LEGACY_TIMELINE_ACTIVITY_VIEW_MODEL_KEY =
    "androidx.lifecycle.ViewModelProvider.DefaultKey:com.samiiino.gallery.integration.TimelineViewModel"
internal const val TIMELINE_ROOT_VIEW_MODEL_KEY = "gallery.timeline.root.TimelineViewModel"
internal const val TIMELINE_ALBUM_VIEW_MODEL_KEY = "gallery.timeline.album.TimelineViewModel"

internal fun Long?.matchesTimelineRoute(currentAttachmentId: Long?): Boolean =
    this == null || currentAttachmentId == this

@Composable
fun TimelineRoute(
    hiltViewModelFactory: ViewModelProvider.Factory,
    legacyViewModelStoreOwner: ViewModelStoreOwner?,
    initialPreferences: AppPreferences,
    preferenceStore: PreferenceStore,
    previewRenderer: PreviewRenderer,
    previewPrefetchLifecycle: PreviewPrefetchLifecycle,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    layoutRegions: List<GalleryRootLayoutRegion> = emptyList(),
    renderIdentityMarkers: Boolean = false,
    onOpenMedia: ((MediaViewingRequest) -> Unit)? = null,
    viewerReturn: ViewerReturnRequest? = null,
    onViewerReturnPlaced: (ViewerReturnReceipt) -> Unit = {},
    visible: Boolean = true,
    onSelectionChanged: (Boolean) -> Unit = {},
    onShare: (List<MediaTile>) -> Unit = {},
    onTrash: (List<MediaTile>) -> Unit = {},
    onTransfer: MediaTransferAction? = null,
    onDetails: ((MediaTile) -> Unit)? = null,
    onHide: MediaHideAction? = null,
    album: AlbumId? = null,
    onBack: (() -> Unit)? = null,
    onHideAlbum: AlbumHideAction? = null,
    onOpenSearch: (() -> Unit)? = null,
    pick: MediaPick? = null,
    onLock: MediaLockAction? = null,
    onFavorite: MediaFavoriteAction? = null,
    focus: TimelinePosition? = null,
) {
    val legacyState: LegacyTimelineSavedState? = legacyViewModelStoreOwner?.let { owner ->
        viewModel(viewModelStoreOwner = owner, key = LEGACY_TIMELINE_ACTIVITY_VIEW_MODEL_KEY) {
            LegacyTimelineSavedState(createSavedStateHandle())
        }
    }
    val rootOwner = checkNotNull(LocalViewModelStoreOwner.current) {
        "TimelineRoute requires a retained root ViewModelStoreOwner"
    }
    val extrasOwner = rootOwner as? HasDefaultViewModelProviderFactory
        ?: error("Timeline root owner must supply ViewModel CreationExtras")
    val snackbar = remember { SnackbarHostState() }
    val shared = rememberMediaSortControl(
        if (album == null) MediaSortSurface.TIMELINE else MediaSortSurface.ALBUM_CONTENT,
        initialPreferences, preferenceStore, snackbar,
    )
    AlbumViews.load(androidx.compose.ui.platform.LocalContext.current)
    val own = album?.let(AlbumViews::sort)
    val sort = if (album == null) shared else {
        val field = own?.first ?: shared.field
        val direction = own?.second ?: shared.direction
        MediaSortControl(field, direction, shared.fields) { chosen, order -> AlbumViews.setSort(album, chosen ?: field, order) }
    }
    val creationExtras = remember(extrasOwner, legacyState, album) {
        MutableCreationExtras(extrasOwner.defaultViewModelCreationExtras).apply {
            this[DEFAULT_ARGS_KEY] = timelineSortArguments(
                album?.let(::timelineAlbumArguments) ?: legacyState?.defaultArguments ?: this[DEFAULT_ARGS_KEY],
                sort.field, sort.direction,
            )
        }
    }
    val model: TimelineViewModel = viewModel(
        key = if (album == null) TIMELINE_ROOT_VIEW_MODEL_KEY else TIMELINE_ALBUM_VIEW_MODEL_KEY,
        factory = hiltViewModelFactory,
        extras = creationExtras,
    )
    SideEffect { legacyState?.clearAfterHandoff() }
    LaunchedEffect(model, sort.field, sort.direction) { model.updateSort(sort.field, sort.direction) }
    val presentation by model.presentation.collectAsStateWithLifecycle()
    val loadedPreferences by preferenceStore.state.collectAsStateWithLifecycle(
        PreferenceLoadState.Ready(initialPreferences),
    )
    val preferences = (loadedPreferences as? PreferenceLoadState.Ready)?.preferences ?: initialPreferences
    var attachment by remember(model) { mutableStateOf<TimelineRouteAttachment?>(null) }
    DisposableEffect(model) {
        val receipt = model.routeAttached()
        attachment = receipt
        onDispose { model.routeDetached(receipt.attachmentId) }
    }
    val content = presentation.state as? TimelineScreenState.Content
    val emptied = album != null && presentation.state is TimelineScreenState.Empty
    LaunchedEffect(emptied) { if (emptied) onBack?.invoke() }
    val returnState by model.viewerReturn.collectAsStateWithLifecycle()
    val returnedKey = viewerReturnGlowKey(returnState)
    LaunchedEffect(viewerReturn, returnState?.receipt) {
        returnState?.receipt?.takeIf { it.requestId == viewerReturn?.id }?.let(onViewerReturnPlaced)
    }
    val stripScope = if (pick == null) album?.let { PinScope.Directory(it.volumeName, it.relativePath) } ?: PinScope.Timeline else null
    LaunchedEffect(viewerReturn) {
        if (viewerReturn == null) model.cancelViewerReturn()
        viewerReturn?.takeUnless { it.pinnedIn(stripScope) }?.let(model::returnFromViewer)
    }
    val focusQuery = content?.generationIdentity?.query
    var focusDone by rememberSaveable { mutableStateOf(false) }
    val focusRequest = remember(album, focus, focusQuery) {
        if (album == null || focus == null || focusQuery == null) null else albumJumpBackRequest(album, focusQuery, focus)
    }
    LaunchedEffect(focusRequest) { if (!focusDone) focusRequest?.let(model::returnFromViewer) }
    LaunchedEffect(focusRequest, returnState?.receipt) {
        if (focusRequest != null && returnState?.receipt?.requestId == focusRequest.id) focusDone = true
    }
    val collectionIdentity = attachment?.let { receipt ->
        content?.generationIdentity?.let {
            TimelineCollectionIdentity(receipt.attachmentId, it)
        }
    }
    val attachmentCanCollect = attachment?.waitForGenerationAfter?.let {
        presentation.generationId > it
    } ?: (attachment != null)
    val paging = PagingCollection(
        identity = collectionIdentity?.takeIf { attachmentCanCollect },
        pages = if (attachmentCanCollect) presentation.pages else EMPTY_TIMELINE_PAGES,
    ).collectAsPresentedPagingCollection()
    LaunchedEffect(paging.identity, paging.items.loadState.refresh, content?.settledPlacement) {
        if (paging.identity == collectionIdentity && paging.items.loadState.refresh is LoadState.Error) {
            content?.settledPlacement?.let { placement ->
                attachment?.attachmentId?.let { model.rejectPlacementFromRoute(it, placement.placementId) }
            }
        }
    }
    val displayedState = timelineRouteDisplayedState(
        presentation.state,
        attachmentCanCollect,
    )
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val scope = rememberCoroutineScope()
    val preferenceUpdateFailed = stringResource(R.string.browse_preference_update_failed)

    TimelineTimeZoneEffect(context, lifecycle, model::updateTimeZone)
    val visibleMedia = remember { TimelineVisibleMedia() }
    val accessLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { model.permissionResult() }
    val callbacks = TimelineCallbacks(
        onRequestAccess = {
            val permissions = permissionsForMediaAccessRequest(
                Build.VERSION.SDK_INT,
                model.requestAccessKinds(),
            )
            if (permissions.isNotEmpty()) accessLauncher.launch(permissions)
        },
        onChangeAccess = {
            val permissions = permissionsForMediaAccessRequest(
                Build.VERSION.SDK_INT,
                model.changeAccessKinds(),
            )
            if (permissions.isNotEmpty()) accessLauncher.launch(permissions)
        },
        onRetry = model::retry,
        onOpenSettings = onOpenSettings,
        onGridColumnsChanged = { profile, choice ->
            model.updateGridColumns(profile, choice).also { result ->
                if (result == TimelineGridPreferenceWriteResult.FAILED) {
                    scope.launch {
                        snackbar.show(preferenceUpdateFailed, MessageLength.MEDIUM)
                    }
                }
            }
        },
        onReflowRequested = { target ->
            attachment?.attachmentId?.let { model.requestReflowFromRoute(it, target) } == true
        },
        onViewportAnchorChanged = { anchor ->
            if (viewerReturn == null) attachment?.attachmentId?.let { model.updateViewportAnchorFromRoute(it, anchor) }
        },
        onPlacementAcknowledged = { placementId, measuredAnchor ->
            attachment?.attachmentId?.let {
                model.acknowledgePlacementFromRoute(it, placementId, measuredAnchor)
            }
        },
        onViewerReturnViewportPlaced = { viewport ->
            attachment?.attachmentId?.let { model.updateViewportAnchorFromRoute(it, viewport) }
        },
        onPlacementRejected = { placementId ->
            attachment?.attachmentId?.let { model.rejectPlacementFromRoute(it, placementId) }
        },
        onNavigationRequested = { request ->
            attachment?.attachmentId?.let { model.navigateFromRoute(it, request) }
        },
        onLocalNavigationPlaced = { requestId, measuredAnchor ->
            attachment?.attachmentId?.let {
                model.acknowledgeLocalNavigationFromRoute(it, requestId, measuredAnchor)
            }
        },
        onViewportDemand = { ordinal, identity, revision, loaded ->
            attachment?.attachmentId?.let { model.demandMedia(it, ordinal, identity, revision, loaded) }
        },
        onScrollStarted = { attachment?.attachmentId?.let(model::beginDirectScroll) },
        visibleMedia = visibleMedia.takeIf { album != null },
    )
    val albumDetails: AlbumDetailsViewModel? = album?.let { viewModel(key = "gallery.album.details", factory = hiltViewModelFactory) }
    val albumPins: AlbumPinViewModel? = album?.let { viewModel(key = "gallery.album.pins", factory = hiltViewModelFactory) }
    val albumPinned by remember(album, albumPins) {
        albumPins?.let { model -> album?.let(model::pinned) } ?: flowOf(null)
    }.collectAsState(null)
    var hideRequest by rememberAlbumChangeRequest()
    val selection = rememberMediaSelection(hiltViewModelFactory, visible, onSelectionChanged)
    val selectionState by selection.state.collectAsStateWithLifecycle()
    val selectionScope = album?.let(MediaSelectionScope::Album) ?: MediaSelectionScope.Timeline
    val preview = if (pick != null) rememberPickMediaPreview(previewRenderer, pick)
        else rememberSelectableMediaPreview(previewRenderer, selection, selectionScope, onOpenMedia?.let { open ->
        { tile ->
            content?.generationIdentity?.query?.let { query ->
                open(MediaViewingRequest(MediaCollection(album?.let(MediaCollectionMembership::Album)
                    ?: MediaCollectionMembership.Timeline, query.direction, query.field), tile))
            }
        }
    })

    val strip: PinnedStripViewModel? = stripScope?.let { viewModel(key = "gallery.pinned.strip", factory = hiltViewModelFactory) }
    LaunchedEffect(strip, stripScope) { if (strip != null && stripScope != null) strip.bind(stripScope) }
    val stripState by (strip?.state ?: remember { MutableStateFlow(PinnedStripState()) })
        .collectAsStateWithLifecycle()
    val pinnedItems = stripState.items.takeIf { stripState.scope == stripScope }.orEmpty()
    val gridMembership = album?.let(MediaCollectionMembership::Album) ?: MediaCollectionMembership.Timeline
    val pinnedReturn = rememberPinnedReturn(viewerReturn, stripScope, stripState,
        terminal = displayedState is TimelineScreenState.Empty || displayedState is TimelineScreenState.Unavailable ||
            displayedState is TimelineScreenState.PermissionRequired,
        gridCollection = content?.generationIdentity?.query?.let { MediaCollection(gridMembership, it.direction, it.field) }
            ?: MediaCollection(gridMembership, sort.direction, sort.field),
        onGridReturn = model::returnFromViewer, onPlaced = onViewerReturnPlaced)
    val stripExpanded = rememberSaveable(stripScope) { mutableStateOf(false) }
    val stripPreview = rememberSelectableMediaPreview(previewRenderer, selection, selectionScope, onOpenMedia?.let { open ->
        { tile -> stripScope?.let { open(MediaViewingRequest(MediaCollection(MediaCollectionMembership.Pinned(it)), tile)) } }
    })
    val selectionPins: SelectionPinViewModel = viewModel(factory = hiltViewModelFactory)
    PinWriteFeedback(albumPins?.writeFailed, snackbar)
    PinWriteFeedback(selectionPins.writeFailed, snackbar)
    val selectedKeys = selectionState.items.keys
    val pinLookup by remember(stripScope, selectedKeys) {
        if (stripScope == null || selectedKeys.isEmpty()) flowOf(SelectionPinLookup.Pending)
        else selectionPins.lookup(stripScope, selectedKeys.toSet())
    }.collectAsStateWithLifecycle(SelectionPinLookup.Pending)
    val selectionPin = stripScope?.takeIf { selectedKeys.isNotEmpty() }?.let { scope ->
        SelectionPin(pinLookup, if (album != null) SelectionPinPlace.ALBUM else SelectionPinPlace.TIMELINE) { selectionPins.setPinned(scope, selectedKeys.toList(), pinLookup == SelectionPinLookup.Mixed); selection.clear() }
    }
    val selectionFavorite = rememberSelectionFavorite(hiltViewModelFactory, selectionState, onFavorite, selection::clear)
    val pinnedStrip: (@Composable () -> Unit)? = if (pinnedItems.isEmpty()) null else {
        { PinnedStrip(pinnedItems, stripPreview, pinnedReturn.glowKey, expanded = stripExpanded, returnTarget = pinnedReturn.target) }
    }

    BoxWithConstraints(modifier.fillMaxSize()) {
        val profile = resolveTimelineGridProfile(maxWidth.value)
        TimelineScreen(
            state = if (stripScope != null && (stripState.scope != stripScope || !stripState.loaded) &&
                displayedState is TimelineScreenState.Content) TimelineScreenState.Bootstrapping else displayedState,
            items = paging.items,
            pagingGenerationIdentity = paging.identity?.generationIdentity,
            gridConfiguration = TimelineGridConfiguration(
                profile,
                if (album == null) preferences.timelineGridColumns(profile)
                else AlbumViews.grid(album, profile)
                    ?: TimelineGridColumnChoice.valueOf(preferences.mediaGridDensity(MediaGridSurface.ALBUM_CONTENT, profile).name),
            ),
            callbacks = callbacks,
            preview = preview,
            selectionBar = if (selectionState.active) { { MediaSelectionBar(selectionState, selection::clear, selection::retry, onShare, onTrash, onTransfer, onHide, onDetails, onLock, pin = selectionPin, favorite = selectionFavorite) } } else null,
            previewPrefetchLifecycle = previewPrefetchLifecycle,
            neighborLookup = content?.let { displayed ->
                { anchor, direction, limit -> model.warmupNeighbors(displayed.generationIdentity.query,
                    displayed.presentationRevision, anchor, direction.neighborSide(), limit) }
            },
            renderIdentityMarkers = renderIdentityMarkers,
            returnedKey = returnedKey,
            pinnedStrip = pinnedStrip,
            pinnedReturn = pinnedReturn.target,
            modifier = Modifier.fillMaxSize(),
            layoutRegions = layoutRegions,
            chrome = album?.let {
                val title = it.isolatedDisplayName()
                TimelineChrome(title, stringResource(R.string.browse_album_title_description, title, it.displayContext()),
                    onBack, stringResource(R.string.browse_back_to_albums),
                    if (pick != null) emptyList() else listOfNotNull(
                        albumPinned?.let { pinned ->
                            GalleryOverflowItem(
                                stringResource(if (pinned) R.string.browse_unpin else R.string.browse_pin),
                                icon = if (pinned) Icons.Outlined.PushPin else Icons.Rounded.PushPin,
                            ) { albumPins?.setPinned(it, !pinned) }
                        },
                        GalleryOverflowItem(stringResource(R.string.browse_details), icon = Icons.Rounded.Info) { albumDetails?.show(it, title) },
                        onHideAlbum?.let { _ ->
                            GalleryOverflowItem(stringResource(R.string.browse_hide), icon = Icons.Rounded.VisibilityOff) {
                                hideRequest = AlbumChangeRequest(it, title, content?.itemCount ?: 0)
                            }
                        },
                        onLock?.let { lock -> lockItem(R.string.browse_lock) { lock(it.lock()) } },
                    ), sort.takeIf { pick == null })
            } ?: TimelineChrome(title = pick?.title, sort = sort.takeIf { pick == null }, onSearch = onOpenSearch,
                onClose = pick?.onClose),
        )
        Box(Modifier.fillMaxSize()) {
            GallerySnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
        }
    }
    albumDetails?.let { AlbumDetailsSheet(it) }
    album?.takeIf { pick == null }?.let { opened ->
        AlbumJumpBackPrompt(viewModel(key = "gallery.album.jump-back", factory = hiltViewModelFactory), opened, visibleMedia,
            snackbar, viewerReturn, enabled = preferences.isOn(AppToggle.ALBUM_JUMP_BACK) && focus == null && !focusDone) { position ->
            (model.presentation.value.state as? TimelineScreenState.Content)?.generationIdentity?.query?.let {
                model.returnFromViewer(albumJumpBackRequest(opened, it, position))
            }
        }
    }
    val hiding = hideRequest
    if (hiding != null && onHideAlbum != null) HideAlbumWithPins(hiding, hiltViewModelFactory, onDismiss = { hideRequest = null }) { removal ->
        hideRequest = null
        onHideAlbum(hiding.album, removal)
    }
}

private val EMPTY_TIMELINE_PAGES = flowOf(PagingData.empty<TimelinePagingItem>())

internal fun timelineRouteDisplayedState(
    state: TimelineScreenState,
    attachmentCanCollect: Boolean,
): TimelineScreenState = when {
    attachmentCanCollect || state !is TimelineScreenState.Content -> state
    state.navigationFailed -> TimelineScreenState.Unavailable
    else -> TimelineScreenState.Bootstrapping
}

internal class LegacyTimelineSavedState(
    private val savedStateHandle: SavedStateHandle,
) : ViewModel() {
    val defaultArguments: Bundle? = savedStateHandle.readTimelineAnchor()?.toSavedStateBundle()

    fun clearAfterHandoff() {
        if (defaultArguments == null) return
        savedStateHandle.clearTimelineAnchor()
    }
}

internal fun resolveTimelineGridProfile(widthDp: Float): TimelineGridProfile {
    require(widthDp.isFinite() && widthDp >= 0f)
    return if (widthDp < 600f) TimelineGridProfile.COMPACT else TimelineGridProfile.EXPANDED
}

internal fun MediaTile.toPreviewSource(
    settledTileEdgePx: Int,
    cover: Boolean = false,
) = PreviewSource(
    key = key,
    generationModified = generationModified,
    sourceSize = size,
    actualEdgePx = settledTileEdgePx,
    cover = cover,
    readContext = readContext,
)
