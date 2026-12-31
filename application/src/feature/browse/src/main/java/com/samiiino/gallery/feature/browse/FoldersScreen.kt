package com.samiiino.gallery.feature.browse

import android.text.BidiFormatter
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import com.samiiino.gallery.design.GalleryAnchoredMenu
import com.samiiino.gallery.design.GalleryEmptyState
import com.samiiino.gallery.design.GalleryErrorState
import com.samiiino.gallery.design.GalleryIcon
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
import com.samiiino.gallery.domain.media.FolderId
import com.samiiino.gallery.domain.media.MediaTile
import com.samiiino.gallery.domain.media.MediaKey
import com.samiiino.gallery.library.FolderEntry
import com.samiiino.gallery.library.FolderTarget
import com.samiiino.gallery.preferences.MediaGridDensity
import java.text.NumberFormat
import com.samiiino.gallery.domain.media.sectionDay
import java.time.ZoneId
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import com.samiiino.gallery.design.rememberGalleryHeaderScroll
import com.samiiino.gallery.design.galleryLargeHeaderHeight
import com.samiiino.gallery.design.GalleryLargeHeader
import com.samiiino.gallery.design.GalleryHeaderScroll
import com.samiiino.gallery.design.GalleryCorners
import com.samiiino.gallery.design.galleryUnderHeader
import com.samiiino.gallery.design.GalleryHeaderSettle
import com.samiiino.gallery.design.GalleryScrollingHeader

@Composable
internal fun FoldersScreen(
    folder: FolderId?,
    state: FoldersState,
    items: LazyPagingItems<FolderPagingItem>,
    pagingIdentity: FolderIdentity?,
    preview: TimelinePreview,
    onOpenFolder: (FolderId) -> Unit,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onRequestAccess: () -> Unit,
    onRetry: () -> Unit,
    onAnchorChanged: (FolderIdentity, FolderViewport) -> Unit,
    layoutRegions: List<GalleryRootLayoutRegion>,
    mediaGridConfiguration: MediaGridConfiguration = MediaGridConfiguration(MediaGridDensity.AUTOMATIC),
    onMediaGridDensityChanged:
        suspend (MediaGridDensity) -> TimelineGridPreferenceWriteResult =
        { TimelineGridPreferenceWriteResult.SAVED },
    onPlacement: (FolderIdentity, com.samiiino.gallery.domain.media.MediaKey?) -> Unit = { _, _ -> },
    coverPreview: CollectionCoverPreview? = null,
    prefetch: com.samiiino.gallery.media.PreviewPrefetchLifecycle? = null,
    returning: Boolean = false,
    returnedKey: MediaKey? = null,
    selectionBar: (@Composable () -> Unit)? = null,
    additionalActions: @Composable () -> Unit = {},
    sort: MediaSortControl? = null,
    onOpenSearch: (() -> Unit)? = null,
    onLock: (() -> Unit)? = null,
    folderMenu: (@Composable (FolderId) -> List<GalleryOverflowItem>)? = null,
    folderActions: List<GalleryOverflowItem> = emptyList(),
    headerBlock: (@Composable () -> Unit)? = null,
    pinnedReturnTarget: PinnedReturnTarget? = null,
    onPinnedReturnPlaced: () -> Unit = {},
) {
    val content = state as? FoldersState.Content
    val pageRefreshFailed = content != null && !content.outdated && pagingIdentity == content.identity &&
        items.loadState.refresh is LoadState.Error
    val retry = if (pageRefreshFailed) items::retry else onRetry
    val bidi = BidiFormatter.getInstance(LocalConfiguration.current.locales[0])
    val scrollingHeader = rememberGalleryHeaderScroll()
    val headerScroll = scrollingHeader.takeIf { folder == null || headerBlock != null }
    val headerHeight = if (folder == null) galleryLargeHeaderHeight() else 0.dp
    val rootTitle = stringResource(R.string.browse_title_folders)
    LaunchedEffect(pinnedReturnTarget, state) {
        val target = pinnedReturnTarget ?: return@LaunchedEffect
        if (state is FoldersState.Empty) {
            headerScroll?.onPostScroll(androidx.compose.ui.geometry.Offset.Zero,
                androidx.compose.ui.geometry.Offset(0f, Float.MAX_VALUE), androidx.compose.ui.input.nestedscroll.NestedScrollSource.UserInput)
            placePinnedFolderTarget(target, headerScroll)
            onPinnedReturnPlaced()
        }
    }
    GalleryRegionAwareRootLayout(layoutRegions, ready = false, header = {
        if (selectionBar != null) selectionBar() else Column {
            GalleryTopAppBar(title = folder?.let { bidi.unicodeWrap(it.name) } ?: rootTitle,
                collapsed = headerScroll?.takeIf { folder == null }?.let { it::collapsed }, navigation = {
                if (folder != null) GalleryTopAppBarIconButton(GalleryIconGlyph.BACK,
                    stringResource(R.string.browse_folder_back), onBack)
            }, actions = {
                if (folder == null) onOpenSearch?.let { SearchOpenButton(it) }
                additionalActions()
                if (content?.scope?.isPartial == true || state is FoldersState.Empty && state.scope.isPartial) {
                    GalleryTopAppBarIconButton(GalleryIconGlyph.MANAGE_ACCESS, stringResource(R.string.browse_albums_change_access), onRequestAccess)
                }
                if (content?.refreshFailed == true || pageRefreshFailed) GalleryTopAppBarIconButton(GalleryIconGlyph.REFRESH,
                    stringResource(R.string.browse_folder_retry), retry)
                sort?.let { MediaSortMenu(it) }
                if (folder == null) CleanerButton()
                if (folder == null) GalleryTopAppBarIconButton(GalleryIconGlyph.SETTINGS,
                    stringResource(com.samiiino.gallery.design.R.string.design_settings), onOpenSettings)
                GalleryOverflowMenu(folderActions + listOfNotNull(onLock?.let { lockItem(R.string.browse_lock, it) }),
                    inTopAppBar = true)
            })
            if (folder != null) Text(folderContext(folder), style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), maxLines = 2,
                overflow = TextOverflow.Ellipsis)
            if (content?.refreshFailed == true || pageRefreshFailed) {
                val status = stringResource(R.string.browse_folder_stale_refresh_failed)
                Text(status, style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
                        .semantics { stateDescription = status })
            }
        }
    }) { _, _, bottom, regionModifier ->
        val returnBody = rememberPinnedReturnAnchor(pinnedReturnTarget) { target, placed -> target.body = placed }
        BrowseRefreshOverlay(content?.refreshing == true, regionModifier.then(returnBody)) { modifier ->
            if (headerScroll != null) {
                if (headerBlock == null) {
                    SideEffect { headerScroll.resize(0f) }
                    GalleryLargeHeader(rootTitle, stringResource(R.string.browse_folders_supporting), headerScroll)
                } else {
                    val block = headerBlock
                    GalleryScrollingHeader(headerScroll, with(LocalDensity.current) { bottom.dp.toPx() }) {
                        if (folder == null) GalleryLargeHeader(rootTitle,
                            stringResource(R.string.browse_folders_supporting), headerScroll, travels = false)
                        val pinnedColumns = remember(mediaGridConfiguration) {
                            { width: Float -> resolveMediaGridColumnCount(width, mediaGridConfiguration) }
                        }
                        CompositionLocalProvider(LocalPinnedColumns provides pinnedColumns) { block() }
                    }
                }
            }
            val below = modifier.padding(top = headerHeight)
            when (state) {
                FoldersState.Opening -> Box(modifier)
                is FoldersState.Redirect -> GalleryLoadingState(stringResource(R.string.browse_folders_loading), modifier = below)
                FoldersState.Loading -> GalleryLoadingState(stringResource(R.string.browse_folders_loading), modifier = below)
                is FoldersState.PermissionRequired -> GalleryPermissionState(GalleryPermissionScope.IMAGES_AND_VIDEOS, onRequestAccess, below)
                is FoldersState.Empty -> if (headerBlock == null) GalleryEmptyState(stringResource(if (state.scope.isPartial)
                    R.string.browse_empty_selection_title else R.string.browse_folders_empty),
                    stringResource(R.string.browse_folders_empty_message), below) else Unit
                FoldersState.Unavailable -> GalleryErrorState(stringResource(R.string.browse_folders_unavailable), onRetry, below)
                is FoldersState.Content -> key(state.identity.query) {
                    FolderGrid(state, items, pagingIdentity, preview, onOpenFolder, onAnchorChanged,
                        bottom, pageRefreshFailed, modifier, mediaGridConfiguration,
                        onMediaGridDensityChanged, onPlacement, coverPreview, prefetch, returning, returnedKey,
                        headerScroll, folderMenu, pinnedReturnTarget, onPinnedReturnPlaced)
                }
            }
        }
    }
}

private fun List<FolderSlot>.isDirectory(index: Int): Boolean =
    getOrNull(index)?.let { !it.dayHeader && it.value.item.entry is FolderEntry.Directory } == true

private data class FolderSlot(val value: FolderPagingItem, val pageIndex: Int, val dayHeader: Boolean = false, val lead: Int = 0) {
    val key get() = if (dayHeader) {
        val media = value.item.entry as FolderEntry.Media
        folderDayKey(media.item.media.key.volumeName, media.item.epochDay)
    } else value.item.entry.stableKey
}

@Composable
private fun FolderLeadCell(pad: Int, content: @Composable () -> Unit) {
    if (pad == 0) return content()
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopEnd) {
        Box(Modifier.width((maxWidth - LocalGridStyle.current.gapDp.dp * pad) / (pad + 1))) { content() }
    }
}

private fun folderDayKey(volume: String, epochDay: Long) = "day:${volume.length}:$volume:$epochDay"

@Composable
private fun FolderGrid(
    content: FoldersState.Content,
    items: LazyPagingItems<FolderPagingItem>,
    pagingIdentity: FolderIdentity?,
    preview: TimelinePreview,
    onOpenFolder: (FolderId) -> Unit,
    onAnchorChanged: (FolderIdentity, FolderViewport) -> Unit,
    bottom: Float,
    pageRefreshFailed: Boolean,
    modifier: Modifier,
    mediaGridConfiguration: MediaGridConfiguration,
    onMediaGridDensityChanged: suspend (MediaGridDensity) -> TimelineGridPreferenceWriteResult,
    onPlacement: (FolderIdentity, com.samiiino.gallery.domain.media.MediaKey?) -> Unit,
    coverPreview: CollectionCoverPreview?,
    prefetch: com.samiiino.gallery.media.PreviewPrefetchLifecycle?,
    returning: Boolean,
    returnedKey: MediaKey?,
    headerScroll: GalleryHeaderScroll?,
    folderMenu: (@Composable (FolderId) -> List<GalleryOverflowItem>)?,
    pinnedReturnTarget: PinnedReturnTarget?,
    onPinnedReturnPlaced: () -> Unit,
) {
    val lastViewed = LocalLastViewedMedia.current.value
    val usingSeed = pagingIdentity != content.identity || items.itemSnapshotList.items.isEmpty()
    val values = if (usingSeed) content.initialItems else items.itemSnapshotList.items
    val computedSlots = remember(values, content.identity) {
        buildList {
            values.forEachIndexed { index, value ->
                if (value.identity != content.identity) return@forEachIndexed
                val media = value.item.entry as? FolderEntry.Media
                if (media?.item?.startsEpochDay == true) add(FolderSlot(value, index, true))
                add(FolderSlot(value, index, lead = media?.takeIf { index == 0 && !it.item.startsEpochDay }?.dayPosition ?: 0))
            }
        }
    }
    val slots = computedSlots
    val mediaTarget = content.anchor.target as? FolderTarget.Media
    val headerPosition = mediaTarget?.position?.takeIf { content.anchor.dayHeader }
    val targetKey = if (headerPosition != null) folderDayKey(headerPosition.key.volumeName,
        content.identity.query.field.sectionDay(headerPosition, ZoneId.of(content.identity.query.timeZoneId)))
        else content.anchor.target.stableKey
    val origin = content.previousViewport?.let { saved ->
        slots.indexOfFirst { !it.dayHeader && it.key == saved.target.stableKey }
            .takeIf { it >= 0 }?.let { it to saved.pixelOffset }
    }
    val initial = origin ?: (slots.indexOfFirst { it.key == targetKey }.coerceAtLeast(0) to content.anchor.pixelOffset)
    val grid = rememberLazyGridState(initial.first, initial.second.folderScrollOffset())
    GalleryHeaderSettle(headerScroll, grid)
    fun headerOffsetPx(): Int = headerScroll?.let { (it.heightPx - it.collapsedPx).roundToInt() } ?: 0
    var placed by remember(content.identity) { mutableStateOf(false) }
    LaunchedEffect(pinnedReturnTarget, placed) {
        if (pinnedReturnTarget != null && placed) {
            grid.scrollToItem(0)
            headerScroll?.onPostScroll(androidx.compose.ui.geometry.Offset.Zero,
                androidx.compose.ui.geometry.Offset(0f, Float.MAX_VALUE), androidx.compose.ui.input.nestedscroll.NestedScrollSource.UserInput)
            placePinnedFolderTarget(pinnedReturnTarget, headerScroll)
            onPinnedReturnPlaced()
        }
    }
    LaunchedEffect(content.identity, pagingIdentity, slots) {
        if (placed) return@LaunchedEffect
        val index = slots.indexOfFirst { it.key == targetKey }
            .takeIf { it >= 0 } ?: slots.indexOfFirst { it.value.item.entry.stableKey == content.anchor.target.stableKey }
        if (index < 0) return@LaunchedEffect
        val key = slots[index].key
        val beforePlacement = grid.layoutInfo
        val layout = grid.layoutInfo
        val row = layout.visibleItemsInfo.firstOrNull { it.key == key }
        val centered = if (returning) viewerReturnScrollOffset(row?.offset?.y, row?.let { it.offset.y + it.size.height },
            layout.viewportStartOffset, layout.viewportEndOffset, row?.size?.height ?: layout.visibleItemsInfo
                .firstOrNull { slots.getOrNull(it.index)?.value?.item?.entry is FolderEntry.Media &&
                    slots.getOrNull(it.index)?.dayHeader == false }?.size?.height ?: 0, headerOffsetPx()) else null
        if (!returning || centered != null) {
            grid.requestScrollToItem(index, centered ?: content.anchor.pixelOffset.folderScrollOffset())
            snapshotFlow { grid.layoutInfo !== beforePlacement && grid.layoutInfo.visibleItemsInfo.any { it.key == key } }.first { it }
        }
        if (returning) snapshotFlow {
            val updated = grid.layoutInfo
            val end = updated.viewportEndOffset - headerOffsetPx()
            updated.visibleItemsInfo.firstOrNull { it.key == key }?.let {
                it.offset.y >= updated.viewportStartOffset &&
                    (it.offset.y + it.size.height <= end ||
                        it.size.height > end - updated.viewportStartOffset)
            } == true
        }.first { it }
        placed = true
        onPlacement(content.identity, mediaTarget?.position?.key)
        if (returning) grid.layoutInfo.visibleItemsInfo.firstOrNull()?.let { visible ->
            slots.getOrNull(visible.index)?.let { slot ->
                onAnchorChanged(content.identity, FolderViewport(slot.value.item.target(), visible.offset.y, slot.dayHeader))
            }
        }
    }
    LaunchedEffect(grid, content.identity, placed, slots) {
        snapshotFlow {
            if (!placed || grid.isScrollInProgress) return@snapshotFlow null
            val visible = grid.layoutInfo.visibleItemsInfo.firstOrNull() ?: return@snapshotFlow null
            val slot = slots.firstOrNull { it.key == visible.key } ?: return@snapshotFlow null
            FolderViewport(slot.value.item.target(), visible.offset.y, slot.dayHeader)
        }.filterNotNull().distinctUntilChanged().collect { onAnchorChanged(content.identity, it) }
    }
    BoxWithConstraints(modifier.fillMaxSize()) {
        val locale = LocalConfiguration.current.locales[0]
        val density = LocalDensity.current
        val densityLayout = rememberMediaGridDensityLayout(
            configuration = mediaGridConfiguration,
            contentGeneration = content.identity,
            availableWidthDp = maxWidth.value,
            anchorAt = { centroid ->
                grid.layoutInfo.visibleItemsInfo.mapNotNull { info ->
                    val slot = slots.getOrNull(info.index)
                    slot?.takeIf {
                        !it.dayHeader && it.value.item.entry is FolderEntry.Media && it.key == info.key
                    }?.let {
                        val dx = info.offset.x + info.size.width / 2f - centroid.x
                        val dy = info.offset.y + info.size.height / 2f - centroid.y
                        GridDensityAnchor(it.key, info.index, info.offset.y) to (dx * dx + dy * dy)
                    }
                }.minByOrNull { it.second }?.first
            },
            gestureAllowed = { placed && pagingIdentity == content.identity },
            onReflow = { anchor ->
                if (slots.getOrNull(anchor.index)?.key == anchor.key) {
                    grid.requestScrollToItem(anchor.index, anchor.pixelOffset.folderScrollOffset())
                }
            },
            onPersist = onMediaGridDensityChanged,
        )
        val mediaColumns = densityLayout.columns
        val edge = resolveTimelineTileEdgePx(constraints.maxWidth, mediaColumns, with(density) { 8.dp.roundToPx() },
            with(density) { LocalGridStyle.current.gapDp.dp.roundToPx() })
        CollectionViewportDemandEffect(grid, slots.map { slot ->
            val entry = slot.value.item.entry
            PreviewCell(slot.key, when {
                slot.dayHeader -> null
                entry is FolderEntry.Directory -> (coverPreview?.cachedSource(com.samiiino.gallery.library.CoverCollection.Folder(entry.id), entry.cover)
                    ?: entry.cover).toPreviewSource(folderCoverEdgePx(density.density), cover = true)
                entry is FolderEntry.Media -> entry.item.media.toPreviewSource(edge)
                else -> null
            }, slot.dayHeader || entry !is FolderEntry.Media)
        }, content.identity.sequence, "folder:${content.identity.query.folder}", mediaColumns,
            placed && !content.outdated && !densityLayout.interacting, prefetch)
        VisiblePagingHints(items, grid, !usingSeed && !content.outdated && !pageRefreshFailed) { slots.getOrNull(it)?.pageIndex }
        DragSelectArea(grid) {
            LazyVerticalGrid(columns = GridCells.Fixed(mediaColumns), state = grid,
                modifier = Modifier.fillMaxSize().galleryUnderHeader(headerScroll).then(densityLayout.inputModifier)
                    .testTag("folders-list"),
                contentPadding = PaddingValues(start = 4.dp, top = 4.dp, end = 4.dp, bottom = maxOf(4f, bottom).dp),
                horizontalArrangement = Arrangement.spacedBy(LocalGridStyle.current.gapDp.dp),
                verticalArrangement = Arrangement.spacedBy(LocalGridStyle.current.gapDp.dp)) {
                items(slots.size, key = { slots[it].key }, span = {
                    val slot = slots[it]
                    GridItemSpan(when {
                        slot.lead % mediaColumns > 0 -> slot.lead % mediaColumns + 1
                        slot.dayHeader || slot.value.item.entry is FolderEntry.Volume -> maxLineSpan
                        slot.value.item.entry is FolderEntry.Directory -> maxLineSpan
                        else -> 1
                    })
                }) { index ->
                    val slot = slots[index]
                    val value = if (usingSeed || content.outdated || pageRefreshFailed) slot.value
                        else items.peekOr(slot.pageIndex, slot.value) { it.item.entry.stableKey == slot.value.item.entry.stableKey } ?: slot.value
                    if (value.identity == content.identity) when (val entry = value.item.entry) {
                        is FolderEntry.Volume -> Text(volumeLabel(entry.volumeName), style = MaterialTheme.typography.titleSmallEmphasized,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 4.dp)
                                .semantics { heading() })
                        is FolderEntry.Directory -> FolderRow(entry, groupPosition(slots.isDirectory(index - 1), slots.isDirectory(index + 1)),
                            TimelinePreview { tile, label, failure, size, modifier ->
                            if (coverPreview == null) preview(tile, label, failure, size, modifier)
                            else coverPreview(com.samiiino.gallery.library.CoverCollection.Folder(entry.id), content.identity.revision, content.visibility,
                                entry.itemCount, tile, label, failure, size, modifier)
                        }, onOpenFolder, folderMenu)
                        is FolderEntry.Media -> if (slot.dayHeader) TimelineDayHeader(entry.item.epochDay, locale)
                            else FolderLeadCell(slot.lead % mediaColumns) {
                                TimelineTile(entry.item, entry.directItemCount, preview, edge, false,
                                    glowing = entry.item.media.key == returnedKey, lastViewed = entry.item.media.key == lastViewed)
                            }
                    }
                }
                if (pageRefreshFailed) {
                    item(key = "folder-refresh-error", span = { GridItemSpan(maxLineSpan) }) {
                        Button(onClick = items::retry, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.browse_folder_retry_refresh))
                        }
                    }
                }
                if (!content.outdated && !pageRefreshFailed && items.loadState.append is LoadState.Error) {
                    item(key = "folder-append-error", span = { GridItemSpan(maxLineSpan) }) {
                        Button(onClick = items::retry, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.browse_timeline_retry_more))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FolderRow(
    entry: FolderEntry.Directory,
    position: GroupPosition,
    preview: TimelinePreview,
    onOpen: (FolderId) -> Unit,
    menu: (@Composable (FolderId) -> List<GalleryOverflowItem>)?,
) {
    val locale = LocalConfiguration.current.locales[0]
    val name = BidiFormatter.getInstance(locale).unicodeWrap(entry.id.name)
    val count = pluralStringResource(R.plurals.browse_album_item_count, entry.itemCount,
        NumberFormat.getIntegerInstance(locale).format(entry.itemCount))
    val description = stringResource(R.string.browse_folder_description, name, count, folderContext(entry.id))
    val optionsLabel = stringResource(R.string.browse_folder_options)
    var options by remember { mutableStateOf(false) }
    val showOptions = { options = true }
    val menuItems = if (options && menu != null) menu(entry.id) else emptyList()
    GalleryAnchoredMenu(options && menuItems.isNotEmpty(), { options = false }, menuItems) {
        CollectionRow(name, count, description, entry.cover, preview, onOpen = { onOpen(entry.id) }, folderBadge = true,
            position = position, inset = 12.dp, onLongClick = menu?.let { { showOptions() } },
            onLongClickLabel = optionsLabel)
    }
}

@Composable
internal fun CollectionRow(
    name: String,
    count: String,
    description: String,
    cover: MediaTile,
    preview: TimelinePreview,
    onOpen: () -> Unit,
    path: String? = null,
    folderBadge: Boolean = false,
    position: GroupPosition = GroupPosition.SINGLE,
    inset: Dp = 0.dp,
    onLongClick: (() -> Unit)? = null,
    onLongClickLabel: String? = null,
    marked: Boolean = false,
) {
    val edge = folderCoverEdgePx(LocalDensity.current.density)
    Row(Modifier.fillMaxWidth().padding(horizontal = inset).clip(position.shape())
        .background(MaterialTheme.colorScheme.surfaceContainer)
        .combinedClickable(role = Role.Button, onLongClickLabel = onLongClickLabel, onLongClick = onLongClick, onClick = onOpen)
        .semantics(mergeDescendants = true) { contentDescription = description }
        .heightIn(min = 72.dp).padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.size(56.dp).pinnedMarker(marked, CollectionRowCoverShape).clip(CollectionRowCoverShape)) {
            preview(cover, description, stringResource(R.string.browse_preview_unavailable), edge, Modifier.fillMaxSize())
            if (folderBadge) GalleryIcon(
                glyph = GalleryIconGlyph.FOLDER,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp)
                    .background(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.shapes.extraSmall)
                    .padding(3.dp).size(14.dp),
            )
        }
        Column(Modifier.weight(1f).clearAndSetSemantics {}, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            PinnedName(marked, MaterialTheme.typography.titleMediumEmphasized.fontSize, MaterialTheme.colorScheme.primary) {
                Text(name, it, style = MaterialTheme.typography.titleMediumEmphasized, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Text(count, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (path != null) Text(path, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        GalleryIcon(GalleryIconGlyph.CHEVRON_FORWARD, MaterialTheme.colorScheme.onSurfaceVariant, Modifier.size(20.dp))
    }
}

private val CollectionRowCoverShape = RoundedCornerShape(GalleryCorners.thumbnail)

@Composable
internal fun volumeLabel(volume: String): String = if (volume == "external_primary")
    stringResource(R.string.browse_album_volume_internal) else stringResource(R.string.browse_folder_external_volume,
        BidiFormatter.getInstance(LocalConfiguration.current.locales[0]).unicodeWrap(volume))

@Composable
internal fun folderContext(folder: FolderId): String {
    val bidi = BidiFormatter.getInstance(LocalConfiguration.current.locales[0])
    val path = folder.relativePath.split('/').joinToString("/") { bidi.unicodeWrap(it) }
    return stringResource(R.string.browse_folder_context, volumeLabel(folder.volumeName), path)
}

private fun Int.folderScrollOffset() = if (this == Int.MIN_VALUE) Int.MAX_VALUE else -this

private suspend fun placePinnedFolderTarget(target: PinnedReturnTarget, header: GalleryHeaderScroll?) {
    val (body, tile) = snapshotFlow {
        val body = target.body?.takeIf { it.isAttached }
        val tile = target.tile?.takeIf { it.isAttached }
        if (body == null || tile == null) null else body to tile
    }.filterNotNull().first()
    androidx.compose.runtime.withFrameNanos { }
    val below = body.localBoundingBoxOf(tile, clipBounds = false).bottom - body.size.height
    if (below > 0f && header != null) {
        header.onPreScroll(androidx.compose.ui.geometry.Offset(0f, -below),
            androidx.compose.ui.input.nestedscroll.NestedScrollSource.UserInput)
    }
    target.place()
}
