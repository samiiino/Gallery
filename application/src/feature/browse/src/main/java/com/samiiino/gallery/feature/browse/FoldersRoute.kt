package com.samiiino.gallery.feature.browse

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import com.samiiino.gallery.design.MessageLength
import com.samiiino.gallery.design.GalleryOverflowItem
import com.samiiino.gallery.design.GallerySnackbarHost
import com.samiiino.gallery.design.show
import com.samiiino.gallery.domain.media.MediaViewingRequest
import com.samiiino.gallery.domain.media.MediaCollection
import com.samiiino.gallery.domain.media.MediaCollectionMembership
import com.samiiino.gallery.domain.media.MediaTile
import com.samiiino.gallery.domain.media.PinOrigin
import com.samiiino.gallery.domain.media.PinScope
import com.samiiino.gallery.domain.media.ViewerReturnRequest
import com.samiiino.gallery.domain.media.ViewerReturnReceipt
import androidx.paging.LoadState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.samiiino.gallery.design.GalleryRootLayoutRegion
import com.samiiino.gallery.domain.media.FolderId
import com.samiiino.gallery.library.FolderQuery
import com.samiiino.gallery.library.MediaAccessKind
import com.samiiino.gallery.library.permissionsForMediaAccessRequest
import com.samiiino.gallery.media.PreviewPrefetchLifecycle
import com.samiiino.gallery.library.MediaSelectionScope
import com.samiiino.gallery.media.PreviewRenderer
import com.samiiino.gallery.media.PreviewRequest
import com.samiiino.gallery.preferences.AppPreferences
import com.samiiino.gallery.preferences.MediaGridSurface
import com.samiiino.gallery.preferences.MediaSortSurface
import com.samiiino.gallery.preferences.PreferenceLoadState
import com.samiiino.gallery.preferences.PreferenceStore
import arrow.core.Either
import java.time.ZoneId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@Composable
fun FoldersRoute(
    folder: FolderId?,
    hiltViewModelFactory: ViewModelProvider.Factory,
    initialPreferences: AppPreferences,
    preferenceStore: PreferenceStore,
    previewRenderer: PreviewRenderer,
    previewPrefetchLifecycle: PreviewPrefetchLifecycle,
    onOpenFolder: (FolderId) -> Unit,
    onOpenShortcut: (FolderId) -> Unit = onOpenFolder,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onResolveFolder: (FolderId?, (Boolean) -> Unit) -> Unit,
    layoutRegions: List<GalleryRootLayoutRegion> = emptyList(),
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
    additionalActions: @Composable () -> Unit = {},
    retainEmpty: Boolean = false,
    onOpenSearch: (() -> Unit)? = null,
    onLock: MediaLockAction? = null,
    onFavorite: MediaFavoriteAction? = null,
) {
    val model: FoldersViewModel = viewModel(factory = hiltViewModelFactory)
    val covers: CollectionCoverViewModel = viewModel(factory = hiltViewModelFactory)
    val coverPreview = rememberCollectionCoverPreview(covers, previewRenderer)
    LaunchedEffect(viewerReturn) {
        if (viewerReturn == null) model.viewerReturn.cancel()
        viewerReturn?.takeIf {
            val membership = it.collection.membership as? MediaCollectionMembership.Folder
            membership != null && if (folder == null) membership.folder.isRoot else membership.folder == folder
        }
            ?.let(model::returnFromViewer)

    }
    var zone by remember { mutableStateOf(ZoneId.systemDefault().id) }
    TimelineTimeZoneEffect(LocalContext.current, LocalLifecycleOwner.current.lifecycle, onTimeZoneChanged = { zone = it })
    val snackbar = remember { SnackbarHostState() }
    val sort = rememberMediaSortControl(MediaSortSurface.ALBUM_CONTENT, initialPreferences, preferenceStore, snackbar)
    val query = FolderQuery(folder, LocalConfiguration.current.locales[0].toLanguageTag(), zone, retainEmpty, sort.direction, sort.field)
    LifecycleStartEffect(query, model) {
        model.attach(query)
        onStopOrDispose { model.detach() }
    }
    val presentation by model.presentation.collectAsStateWithLifecycle()
    val returnState by model.viewerReturn.state.collectAsStateWithLifecycle()
    val returnedKey = viewerReturnGlowKey(returnState)
    LaunchedEffect(returnState?.receipt) {
        returnState?.receipt?.let(onViewerReturnPlaced)
    }
    val paging = PagingCollection((presentation.state as? FoldersState.Content)?.identity, presentation.pages)
        .collectAsPresentedPagingCollection()
    LaunchedEffect(paging.identity, paging.items.loadState.refresh) {
        if (paging.identity?.sequence == returnState?.generation && paging.items.loadState.refresh is LoadState.Error) {
            model.viewerReturn.fallback()
        }
    }
    val redirect = presentation.state as? FoldersState.Redirect
    LaunchedEffect(redirect) {
        if (redirect != null) onResolveFolder(redirect.folder) { success -> if (!success) model.resolutionFailed() }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { model.permissionResult() }
    val requestAccess = {
        val permissions = permissionsForMediaAccessRequest(android.os.Build.VERSION.SDK_INT,
            setOf(MediaAccessKind.IMAGE, MediaAccessKind.VIDEO))
        if (permissions.isNotEmpty()) permission.launch(permissions)
    }
    val selection = rememberMediaSelection(hiltViewModelFactory, visible, onSelectionChanged)
    val selectionState by selection.state.collectAsStateWithLifecycle()
    val shownQuery = (presentation.state as? FoldersState.Content)?.identity?.query ?: query
    val preview = rememberSelectableMediaPreview(previewRenderer, selection,
        MediaSelectionScope.Folder(folder), onOpenMedia?.let { open ->
            { tile -> open(MediaViewingRequest(MediaCollection(MediaCollectionMembership.Folder(
                FolderId(tile.key.volumeName, folder?.relativePath.orEmpty())), shownQuery.direction, shownQuery.field), tile)) }
        })
    val loadedPreferences by preferenceStore.state.collectAsStateWithLifecycle(
        PreferenceLoadState.Ready(initialPreferences),
    )
    val preferences = (loadedPreferences as? PreferenceLoadState.Ready)?.preferences ?: initialPreferences
    val writeMutex = remember { Mutex() }
    val scope = rememberCoroutineScope()
    val writeFailed = stringResource(R.string.browse_preference_update_failed)
    val folderPins: FolderPinViewModel = viewModel(factory = hiltViewModelFactory)
    val pinnedFolders by remember(folderPins, folder) { folderPins.pinnedFolders(folder) }
        .collectAsStateWithLifecycle(emptyList())
    val shortcuts by remember(folderPins, folder) {
        if (folder == null) folderPins.shortcuts() else flowOf(emptyList())
    }.collectAsStateWithLifecycle(emptyList())
    val stripScope = folder?.let { PinScope.Directory(it.volumeName, it.relativePath) }
    val strip: PinnedStripViewModel? = stripScope?.let { viewModel(key = "gallery.pinned.strip", factory = hiltViewModelFactory) }
    LaunchedEffect(strip, stripScope) { if (strip != null && stripScope != null) strip.bind(stripScope) }
    val stripState by (strip?.state ?: remember { MutableStateFlow(PinnedStripState()) }).collectAsStateWithLifecycle()
    val pinnedItems = stripState.items.takeIf { stripState.scope == stripScope }.orEmpty()
    val stripReturnKey = pinnedReturnKey(viewerReturn, stripScope)
    val pendingStripKey = viewerReturn?.takeIf {
        stripScope != null && (it.collection.membership as? MediaCollectionMembership.Pinned)?.scope == stripScope
    }?.position?.key
    LaunchedEffect(viewerReturn, stripState) {
        val request = viewerReturn ?: return@LaunchedEffect
        if (stripState.lacks(stripScope, pendingStripKey)) model.returnFromViewer(request)
    }
    val pinnedTarget = remember(viewerReturn?.id, pendingStripKey) {
        pendingStripKey?.let { PinnedReturnTarget(requireNotNull(viewerReturn).id, it) }
    }
    val stripPreview = rememberSelectableMediaPreview(previewRenderer, selection,
        MediaSelectionScope.Folder(folder), onOpenMedia?.let { open ->
            { tile -> stripScope?.let { open(MediaViewingRequest(MediaCollection(MediaCollectionMembership.Pinned(it, PinOrigin.FOLDER)), tile)) } }
        })
    val selectionPins: SelectionPinViewModel = viewModel(factory = hiltViewModelFactory)
    PinWriteFeedback(folderPins.writeFailed, snackbar)
    PinWriteFeedback(selectionPins.writeFailed, snackbar)
    val selectedKeys = selectionState.items.keys
    val pinLookup by remember(stripScope, selectedKeys) {
        if (stripScope == null || selectedKeys.isEmpty()) flowOf(SelectionPinLookup.Pending)
        else selectionPins.lookup(stripScope, selectedKeys.toSet())
    }.collectAsStateWithLifecycle(SelectionPinLookup.Pending)
    val selectionPin = stripScope?.takeIf { selectedKeys.isNotEmpty() }?.let { scope ->
        SelectionPin(pinLookup, SelectionPinPlace.FOLDER) { selectionPins.setPinned(scope, selectedKeys.toList(), pinLookup == SelectionPinLookup.Mixed); selection.clear() }
    }
    val selectionFavorite = rememberSelectionFavorite(hiltViewModelFactory, selectionState, onFavorite, selection::clear)
    val identityParents = remember(folder, shortcuts) {
        (listOf(folder, folder?.parent) + shortcuts.map { it.id.parent }).distinct()
    }
    val folderIdentities by remember(folderPins, identityParents) {
        combine(identityParents.map { folderPins.identities(it) }) { lists -> lists.flatMap { it }.toSet() }
    }.collectAsStateWithLifecycle(initialValue = null)
    val shortcutIdentities by remember(folderPins) { folderPins.shortcutIdentities() }
        .collectAsStateWithLifecycle(initialValue = null)
    val folderMenu: @Composable (FolderId) -> List<GalleryOverflowItem> = { id ->
        val identities = folderIdentities
        val shortcutIds = shortcutIdentities
        if (identities == null || shortcutIds == null) emptyList()
        else folderPinMenu(id, folderPins, id in identities, id in shortcutIds)
    }
    val waitingForStrip = stripScope != null && (stripState.scope != stripScope || !stripState.loaded)
    val folderContent = presentation.state as? FoldersState.Content
    val headerBlock: (@Composable () -> Unit)? =
        if (waitingForStrip || shortcuts.isEmpty() && pinnedFolders.isEmpty() && pinnedItems.isEmpty()) null else {
            {
                Column {
                    if (folder == null && shortcuts.isNotEmpty()) ShortcutsSection(shortcuts, preview, onOpenShortcut, folderMenu,
                        coverPreview = coverPreview, revision = folderContent?.identity?.revision ?: 0L,
                        authority = folderContent?.visibility)
                    if (pinnedFolders.isNotEmpty()) PinnedFoldersSection(pinnedFolders, preview, onOpenFolder, folderMenu,
                        if (folder == null || pinnedItems.isEmpty()) stringResource(R.string.browse_pinned) else null,
                        coverPreview = coverPreview, revision = folderContent?.identity?.revision ?: 0L,
                        authority = folderContent?.visibility)
                    if (pinnedItems.isNotEmpty()) PinnedStrip(pinnedItems, stripPreview, pendingStripKey ?: stripReturnKey ?: returnedKey, returnTarget = pinnedTarget)
                }
            }
        }
    val folderActions: List<GalleryOverflowItem> = folder?.let { folderMenu(it) } ?: emptyList()
    CompositionLocalProvider(LocalPinnedMarker provides preferences.pinnedMarker) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val profile = resolveTimelineGridProfile(maxWidth.value)
            FoldersScreen(
                folder = folder,
                state = if (waitingForStrip &&
                    (presentation.state is FoldersState.Content || presentation.state is FoldersState.Empty)) FoldersState.Loading
                    else presentation.state,
                items = paging.items,
                pagingIdentity = paging.identity,
                preview = preview,
                additionalActions = additionalActions,
                selectionBar = if (selectionState.active) { { MediaSelectionBar(selectionState, selection::clear, selection::retry, onShare, onTrash, onTransfer, onHide, onDetails, onLock, pin = selectionPin, favorite = selectionFavorite) } } else null,
                coverPreview = coverPreview,
                prefetch = previewPrefetchLifecycle,
                onOpenFolder = onOpenFolder,
                onBack = onBack,
                onOpenSettings = onOpenSettings,
                onRequestAccess = requestAccess,
                onRetry = model::retry,
                onAnchorChanged = model::updateAnchor,
                layoutRegions = layoutRegions,
                mediaGridConfiguration = preferences.collectionGridConfiguration(MediaGridSurface.FOLDER_MEDIA, maxWidth.value),
                onMediaGridDensityChanged = { density ->
                    writeMutex.withLock {
                        when (preferenceStore.updateMediaGridDensity(MediaGridSurface.FOLDER_MEDIA, profile, density)) {
                            is Either.Right -> TimelineGridPreferenceWriteResult.SAVED
                            is Either.Left -> {
                                scope.launch { snackbar.show(writeFailed, MessageLength.MEDIUM) }
                                TimelineGridPreferenceWriteResult.FAILED
                            }
                        }
                    }
                },
                onPlacement = { identity, key ->
                    viewerReturn?.let { model.viewerReturn.placed(it.id, identity.sequence, key) }
                },
                returning = viewerReturn != null && returnState?.generation ==
                    (presentation.state as? FoldersState.Content)?.identity?.sequence,
                returnedKey = returnedKey,
                sort = sort,
                onOpenSearch = onOpenSearch,
                onLock = if (folder != null && onLock != null) { { onLock(folder.lock()) } } else null,
                folderMenu = folderMenu,
                folderActions = folderActions,
                headerBlock = headerBlock,
                pinnedReturnTarget = pinnedTarget?.takeIf { target -> pinnedItems.any { it.key == target.key } },
                onPinnedReturnPlaced = {
                    viewerReturn?.let { request ->
                        if (model.viewerReturn.begin(request)) {
                            model.viewerReturn.resolved(0L, request.position.key)
                            model.viewerReturn.placed(request.id, 0L, request.position.key)
                        }
                    }
                },
            )
            GallerySnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
        }
    }
}
