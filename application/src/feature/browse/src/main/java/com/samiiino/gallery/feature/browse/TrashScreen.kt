package com.samiiino.gallery.feature.browse

import androidx.compose.material.icons.rounded.Deselect
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.Icons
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import com.samiiino.gallery.design.GalleryActionBar
import com.samiiino.gallery.design.GalleryBarAction
import com.samiiino.gallery.design.GalleryEmptyState
import com.samiiino.gallery.design.GalleryErrorState
import com.samiiino.gallery.design.GalleryIconGlyph
import com.samiiino.gallery.design.GalleryLoadingState
import com.samiiino.gallery.design.GalleryOverflowItem
import com.samiiino.gallery.design.GalleryOverflowMenu
import com.samiiino.gallery.design.GalleryPermissionScope
import com.samiiino.gallery.design.GalleryPermissionState
import com.samiiino.gallery.design.GalleryRegionAwareRootLayout
import com.samiiino.gallery.design.GalleryRootLayoutRegion
import com.samiiino.gallery.design.GalleryTopAppBar
import com.samiiino.gallery.design.GalleryTopAppBarIconButton
import com.samiiino.gallery.domain.media.MediaTile
import com.samiiino.gallery.domain.media.TimelineDirection
import com.samiiino.gallery.domain.media.TrashPosition
import com.samiiino.gallery.domain.media.TrashSortField
import com.samiiino.gallery.library.MutationAction
import com.samiiino.gallery.library.TrashItem
import com.samiiino.gallery.media.LocalPreviewDemandActive
import java.text.NumberFormat
import kotlinx.coroutines.delay
import com.samiiino.gallery.design.rememberGalleryHeaderScroll
import com.samiiino.gallery.design.galleryLargeHeaderHeight
import com.samiiino.gallery.design.GalleryLargeHeader
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Arrangement

@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun TrashScreen(
    presentation: TrashPresentation,
    items: LazyPagingItems<TrashItem>,
    selection: MediaSelectionState,
    preview: TimelinePreview,
    onSearch: (String) -> Unit,
    onSort: (TrashSortField?, TimelineDirection) -> Unit,
    onRetry: () -> Unit,
    onPlaced: (Long) -> Unit,
    onTerminalPlaced: (Long) -> Unit,
    onAnchor: (TrashPosition, Int) -> Unit,
    onClearSelection: () -> Unit,
    onRetrySelection: () -> Unit,
    onMutation: (MutationAction, List<MediaTile>) -> Unit,
    onOpenSettings: () -> Unit,
    onRequestAccess: () -> Unit,
    permissionRequired: Boolean,
    layoutRegions: List<GalleryRootLayoutRegion>,
    modifier: Modifier,
    onSearchActiveChanged: (Boolean) -> Unit = {},
    visible: Boolean = true,
    onSelectAll: () -> Unit = {},
    onEmptyTrash: () -> Unit = {},
    toggles: TrashDayToggles? = null,
    order: Pair<TrashSortField, TimelineDirection> = presentation.field to presentation.direction,
) {
    val snapshot = presentation.snapshot
    var searchOpen by rememberSaveable { mutableStateOf(presentation.query.isNotEmpty()) }
    val searching = searchOpen || presentation.query.isNotEmpty()
    val focusManager = LocalFocusManager.current
    val notifySearch by rememberUpdatedState(onSearchActiveChanged)
    SideEffect { notifySearch(visible && searching) }
    DisposableEffect(Unit) { onDispose { notifySearch(false) } }
    val closeSearch = {
        searchOpen = false
        focusManager.clearFocus()
        onSearch("")
    }
    BackHandler(enabled = visible && searching && !selection.active, onBack = closeSearch)
    val nowSeconds = rememberTrashClock()
    val populated = !permissionRequired && !presentation.failed && snapshot?.initialized == true && snapshot.count > 0
    val title = stringResource(R.string.browse_title_trash)
    val headerScroll = rememberGalleryHeaderScroll()
    val large = !searching
    var blockPx by remember { mutableIntStateOf(0) }
    val blockHeight = when {
        !large -> 0.dp
        blockPx > 0 -> with(LocalDensity.current) { blockPx.toDp() }
        else -> galleryLargeHeaderHeight() + if (populated) 72.dp else 0.dp
    }
    GalleryRegionAwareRootLayout(layoutRegions = layoutRegions, ready = false,
        modifier = modifier.semantics { testTagsAsResourceId = true },
        header = {
            Column {
                if (selection.active) TrashSelectionBar(selection, populated, onClearSelection, onRetrySelection, onSelectAll)
                else {
                    val overflow = listOf(
                        GalleryOverflowItem(stringResource(R.string.browse_trash_select_all), populated, Icons.Rounded.SelectAll, onClick = onSelectAll),
                        GalleryOverflowItem(stringResource(if (presentation.query.isEmpty()) R.string.browse_trash_empty_trash
                            else R.string.browse_trash_delete_matches), populated, Icons.Rounded.DeleteForever, destructive = true, onClick = onEmptyTrash),
                        GalleryOverflowItem(stringResource(com.samiiino.gallery.design.R.string.design_settings), icon = Icons.Rounded.Settings, onClick = onOpenSettings),
                    )
                    if (searching) TrashSearchBar(presentation, order, overflow, closeSearch, onSearch, onSort)
                    else GalleryTopAppBar(title, collapsed = headerScroll::collapsed, actions = {
                        if (snapshot?.limitedAccess == true) GalleryTopAppBarIconButton(GalleryIconGlyph.MANAGE_ACCESS,
                            stringResource(R.string.browse_albums_change_access), onRequestAccess)
                        GalleryTopAppBarIconButton(GalleryIconGlyph.SEARCH, stringResource(R.string.browse_trash_search),
                            { searchOpen = true }, Modifier.testTag("trash-search-open"))
                        TrashSortMenu(order.first, order.second, onSort)
                        GalleryOverflowMenu(overflow, Modifier.testTag("trash-overflow"), inTopAppBar = true)
                    })
                    if (populated && !large) TrashSummaryStrip(requireNotNull(snapshot), presentation.query.isNotEmpty(),
                        nowSeconds, onEmptyTrash)
                }
                if (snapshot?.limitedAccess == true) Text(stringResource(R.string.browse_trash_access_limited),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp), style = MaterialTheme.typography.labelMedium)
            }
        }) { _, _, clearance, regionModifier ->
        val bottom = if (selection.active) 4f else clearance
        val terminal = permissionRequired || presentation.failed || snapshot?.initialized == true &&
            (snapshot.count == 0 || items.loadState.refresh is LoadState.Error)
        Column(regionModifier) {
        TrashTerminalLayout(presentation.generation, terminal, onTerminalPlaced, Modifier.weight(1f)) { bodyModifier ->
            val below = bodyModifier.padding(top = blockHeight)
            when {
                permissionRequired -> GalleryPermissionState(GalleryPermissionScope.IMAGES_AND_VIDEOS, onRequestAccess, below)
                presentation.failed -> GalleryErrorState(stringResource(R.string.browse_trash_unavailable), onRetry, below)
                snapshot?.initialized != true -> GalleryLoadingState(stringResource(R.string.browse_trash_loading), below)
                snapshot.count == 0 -> GalleryEmptyState(
                    stringResource(if (presentation.query.isBlank()) R.string.browse_trash_empty else R.string.browse_trash_no_matches),
                    stringResource(if (presentation.query.isBlank()) R.string.browse_trash_empty_message
                        else R.string.browse_trash_no_matches_message), below)
                items.loadState.refresh is LoadState.Error -> GalleryErrorState(stringResource(R.string.browse_trash_unavailable),
                    items::retry, below)
                else -> TrashGrid(presentation, items, preview, bottom, nowSeconds, toggles, onPlaced, onAnchor, bodyModifier,
                    headerScroll.takeIf { large })
            }
            if (large) Column(Modifier.onSizeChanged { blockPx = it.height; headerScroll.resize(it.height.toFloat()) }
                .graphicsLayer { translationY = -headerScroll.collapsedPx }) {
                GalleryLargeHeader(title, null, headerScroll, travels = false)
                if (populated) TrashSummaryStrip(requireNotNull(snapshot), false, nowSeconds, onEmptyTrash)
            }
        }
        if (selection.active) TrashActionBar(selection, onMutation)
        }
    }
}

@Composable
private fun rememberTrashClock(): Long {
    var nowSeconds by remember { mutableLongStateOf(System.currentTimeMillis() / 1_000L) }
    val demandActive = LocalPreviewDemandActive.current
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    LaunchedEffect(demandActive, lifecycleState) {
        if (!demandActive || !lifecycleState.isAtLeast(Lifecycle.State.RESUMED)) return@LaunchedEffect
        nowSeconds = System.currentTimeMillis() / 1_000L
        while (true) { delay(60_000L); nowSeconds = System.currentTimeMillis() / 1_000L }
    }
    return nowSeconds
}

@Composable
private fun TrashSearchBar(presentation: TrashPresentation, order: Pair<TrashSortField, TimelineDirection>, overflow: List<GalleryOverflowItem>, onClose: () -> Unit,
    onSearch: (String) -> Unit, onSort: (TrashSortField?, TimelineDirection) -> Unit) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (presentation.query.isEmpty()) focus.requestFocus() }
    Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        GalleryTopAppBarIconButton(GalleryIconGlyph.BACK, stringResource(R.string.browse_trash_close_search), onClose,
            Modifier.testTag("trash-search-close"))
        TextField(presentation.query, onSearch, placeholder = { Text(stringResource(R.string.browse_trash_search), maxLines = 1) },
            singleLine = true, modifier = Modifier.weight(1f).focusRequester(focus).testTag("trash-search"),
            trailingIcon = if (presentation.query.isEmpty()) null else {
                { GalleryTopAppBarIconButton(GalleryIconGlyph.CLEAR, stringResource(R.string.browse_trash_clear_search), { onSearch("") }) }
            },
            shape = CircleShape,
            colors = TextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
            ))
        TrashSortMenu(order.first, order.second, onSort)
        GalleryOverflowMenu(overflow, Modifier.testTag("trash-overflow"), inTopAppBar = true)
    }
}

@Composable
internal fun TrashTerminalLayout(
    generation: Long,
    terminal: Boolean,
    onPlaced: (Long) -> Unit,
    modifier: Modifier,
    content: @Composable (Modifier) -> Unit,
) {
    var reported by remember(generation, terminal) { mutableStateOf(false) }
    val placed by rememberUpdatedState(onPlaced)
    key(generation, terminal) {
        Box(modifier) { content(Modifier.fillMaxSize()) }
    }
    SideEffect {
        if (terminal && !reported) {
            reported = true
            placed(generation)
        }
    }
}

@Composable
private fun TrashSelectionBar(state: MediaSelectionState, populated: Boolean, onClear: () -> Unit, onRetry: () -> Unit,
    onSelectAll: () -> Unit) {
    val numbers = NumberFormat.getIntegerInstance(LocalConfiguration.current.locales[0])
    val count = numbers.format(state.items.size)
    val title = pluralStringResource(R.plurals.browse_selection_count, state.items.size, count)
    GalleryTopAppBar(title, titleContentDescription = title, compactTitle = count,
        modifier = Modifier.testTag("media-selection-bar").semantics { liveRegion = LiveRegionMode.Polite }, navigation = {
            GalleryTopAppBarIconButton(GalleryIconGlyph.CLEAR, stringResource(R.string.browse_selection_clear), onClear)
        }, actions = {
            if (state.failed) GalleryTopAppBarIconButton(GalleryIconGlyph.REFRESH, stringResource(R.string.browse_timeline_retry), onRetry)
            GalleryOverflowMenu(listOf(
                GalleryOverflowItem(stringResource(R.string.browse_trash_select_all), populated, Icons.Rounded.SelectAll, onClick = onSelectAll,
                    alongside = listOf(GalleryOverflowItem(stringResource(R.string.browse_trash_deselect_all), icon = Icons.Rounded.Deselect, onClick = onClear))),
            ), Modifier.testTag("trash-selection-overflow"), inTopAppBar = true)
        })
}

@Composable
private fun TrashActionBar(state: MediaSelectionState, onMutation: (MutationAction, List<MediaTile>) -> Unit) {
    GalleryActionBar(listOf(
        GalleryBarAction(GalleryIconGlyph.RESTORE, stringResource(R.string.browse_restore), enabled = state.verified,
            testTag = "trash-restore") { onMutation(MutationAction.RESTORE, state.items.values.toList()) },
        GalleryBarAction(GalleryIconGlyph.DELETE_FOREVER, stringResource(R.string.browse_permanent_delete), enabled = state.verified,
            destructive = true, testTag = "trash-delete-forever") {
            onMutation(MutationAction.PERMANENT_DELETE, state.items.values.toList())
        },
    ), Modifier.testTag("media-selection-actions"))
}
