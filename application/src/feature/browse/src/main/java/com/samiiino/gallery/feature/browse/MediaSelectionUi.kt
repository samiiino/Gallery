package com.samiiino.gallery.feature.browse

import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Gif
import androidx.compose.material.icons.rounded.Sell
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewStream
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.Draw
import com.samiiino.gallery.domain.media.MediaKind
import androidx.compose.ui.graphics.vector.ImageVector
import com.samiiino.gallery.design.GalleryTopAppBarVectorButton
import com.samiiino.gallery.design.GalleryDisplayOptions
import com.samiiino.gallery.preferences.CheckPosition
import com.samiiino.gallery.design.GalleryMediaOverlay
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.Text
import com.samiiino.gallery.preferences.SelectionStyle
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.foundation.border
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Share
import com.samiiino.gallery.domain.media.ShareLock
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.Icons
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.platform.LocalConfiguration
import java.text.NumberFormat
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.samiiino.gallery.design.GalleryIconGlyph
import com.samiiino.gallery.design.GalleryOverflowItem
import com.samiiino.gallery.design.GalleryOverflowMenu
import com.samiiino.gallery.design.GalleryTopAppBar
import com.samiiino.gallery.design.GalleryTopAppBarIconButton
import com.samiiino.gallery.domain.media.MediaTile
import com.samiiino.gallery.library.MediaSelectionScope
import com.samiiino.gallery.media.PreviewRenderer
import com.samiiino.gallery.media.PreviewRequest
import com.samiiino.gallery.library.TransferKind
import com.samiiino.gallery.design.GallerySelectionBadge
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.core.animateFloatAsState

typealias MediaTransferAction = (TransferKind, List<MediaTile>, () -> Unit) -> Unit
typealias MediaHideAction = (List<MediaTile>, () -> Unit) -> Unit

@Composable
internal fun rememberMediaSelection(
    factory: ViewModelProvider.Factory,
    visible: Boolean,
    onSelectionChanged: (Boolean) -> Unit,
): MediaSelectionViewModel {
    val model: MediaSelectionViewModel = viewModel(factory = factory)
    val state by model.state.collectAsStateWithLifecycle()
    val notify by rememberUpdatedState(onSelectionChanged)
    LaunchedEffect(visible) { if (!visible) model.clear() }
    SideEffect { notify(visible && state.active) }
    DisposableEffect(model) { onDispose { notify(false) } }
    BackHandler(enabled = visible && state.active, onBack = model::clear)
    return model
}

@Composable
internal fun MediaSelectionBar(state: MediaSelectionState, onClear: () -> Unit, onRetry: () -> Unit, onShare: (List<MediaTile>) -> Unit, onTrash: (List<MediaTile>) -> Unit = {}, onTransfer: MediaTransferAction? = null, onHide: MediaHideAction? = null, onDetails: ((MediaTile) -> Unit)? = null, onLock: MediaLockAction? = null, pin: SelectionPin? = null, favorite: SelectionFavorite? = null, unfavoriteFirst: Boolean = false) {
    val count = NumberFormat.getIntegerInstance(LocalConfiguration.current.locales[0]).format(state.items.size)
    val title = pluralStringResource(R.plurals.browse_selection_count, state.items.size, count)
    GalleryTopAppBar(
        title = title,
        titleContentDescription = title,
        compactTitle = count,
        modifier = Modifier.testTag("media-selection-bar").semantics { liveRegion = LiveRegionMode.Polite },
        navigation = { GalleryTopAppBarIconButton(GalleryIconGlyph.CLEAR, stringResource(R.string.browse_selection_clear), onClear) },
        actions = {
            if (GalleryDisplayOptions.selectionButtons.isNotEmpty()) {
                CustomSelectionActions(GalleryDisplayOptions.selectionButtons, state, onClear, onRetry, onShare, onTrash,
                    onTransfer, onHide, onDetails, onLock, pin, favorite)
                return@GalleryTopAppBar
            }
            val unfavorite = favorite?.takeIf { unfavoriteFirst }
            if (unfavorite != null) GalleryTopAppBarIconButton(GalleryIconGlyph.FAVORITE, stringResource(R.string.browse_favorite_remove),
                unfavorite.remove, Modifier.testTag("selection-unfavorite"), enabled = state.active && state.verified, selected = true)
            else GalleryTopAppBarIconButton(GalleryIconGlyph.TRASH, stringResource(R.string.browse_trash),
                { onTrash(state.items.values.toList()) }, enabled = state.active && state.verified)
            if (state.failed) GalleryTopAppBarIconButton(GalleryIconGlyph.REFRESH, stringResource(R.string.browse_timeline_retry), onRetry)
            GalleryTopAppBarIconButton(GalleryIconGlyph.SHARE, stringResource(R.string.browse_share),
                { onShare(state.items.values.toList()) }, enabled = state.active && state.verified)
            val enabled = state.active && state.verified
            val chosen = state.items.values.toList()
            val share = GalleryOverflowItem(stringResource(R.string.browse_share), enabled, Icons.Rounded.Share) { onShare(chosen) }
            val heart = if (unfavorite != null) {
                GalleryOverflowItem(stringResource(R.string.browse_favorite_remove), enabled, Icons.Rounded.Favorite, onClick = unfavorite.remove)
            } else when (favorite?.lookup?.adds()) {
                true -> GalleryOverflowItem(stringResource(R.string.browse_favorite_add), enabled, Icons.Rounded.FavoriteBorder) { favorite.toggle() }
                false -> GalleryOverflowItem(stringResource(R.string.browse_favorite_remove), enabled, Icons.Rounded.Favorite) { favorite.toggle() }
                null -> null
            }
            val details = onDetails?.takeIf { chosen.size == 1 }?.let { open ->
                val target = state.detailsTarget()
                GalleryOverflowItem(stringResource(R.string.browse_details), target != null, Icons.Rounded.Info) { target?.let(open) }
            }
            val transfers = onTransfer?.let { transfer ->
                listOf(
                    GalleryOverflowItem(stringResource(R.string.browse_transfer_copy), enabled, Icons.Rounded.ContentCopy) {
                        transfer(TransferKind.COPY, chosen, onClear)
                    },
                    GalleryOverflowItem(stringResource(R.string.browse_transfer_move), enabled, Icons.AutoMirrored.Rounded.DriveFileMove) {
                        transfer(TransferKind.MOVE, chosen, onClear)
                    },
                )
            }.orEmpty()
            val tools = toolItems(chosen, enabled)
            val first = listOfNotNull(share, heart ?: details)
            val second = listOfNotNull(details.takeIf { heart != null }) + transfers
            val overflow = buildList {
                listOf(first, second).filter { it.isNotEmpty() }.forEach { add(it.first().copy(alongside = it.drop(1))) }
                if (pin != null) {
                    when (pin.lookup) {
                        SelectionPinLookup.AllPinned ->
                            add(GalleryOverflowItem(stringResource(pin.place.unpinLabel()), enabled, Icons.Outlined.PushPin) { pin.toggle() })
                        SelectionPinLookup.Mixed ->
                            add(GalleryOverflowItem(stringResource(pin.place.pinLabel()), enabled, Icons.Rounded.PushPin) { pin.toggle() })
                        else -> Unit
                    }
                }
                if (onHide != null) add(GalleryOverflowItem(stringResource(R.string.browse_hide), enabled, Icons.Rounded.VisibilityOff) {
                    onHide(chosen, onClear)
                })
                if (onLock != null) add(GalleryOverflowItem(stringResource(R.string.browse_lock), enabled, Icons.Rounded.Lock) {
                    onLock(ShareLock.Items(state.items.keys.toList()))
                })
                add(GalleryOverflowItem(stringResource(R.string.browse_confirm_trash_action), enabled, Icons.Rounded.DeleteOutline) { onTrash(chosen) })
                addAll(tools)
            }
            if (overflow.isNotEmpty()) GalleryOverflowMenu(overflow, inTopAppBar = true)
        },
    )
}

private class SelectionAction(val name: String, val label: String, val icon: ImageVector, val enabled: Boolean,
    val run: () -> Unit)

/** The bar with the user's own buttons, in their order; everything else goes to the menu. */
@Composable
private fun CustomSelectionActions(buttons: List<String>, state: MediaSelectionState, onClear: () -> Unit,
    onRetry: () -> Unit, onShare: (List<MediaTile>) -> Unit, onTrash: (List<MediaTile>) -> Unit,
    onTransfer: MediaTransferAction?, onHide: MediaHideAction?, onDetails: ((MediaTile) -> Unit)?,
    onLock: MediaLockAction?, pin: SelectionPin?, favorite: SelectionFavorite?) {
    val enabled = state.active && state.verified
    val chosen = state.items.values.toList()
    val all = mutableListOf<SelectionAction>()
    all += SelectionAction("TRASH", stringResource(R.string.browse_trash), Icons.Rounded.DeleteOutline, enabled) { onTrash(chosen) }
    all += SelectionAction("SHARE", stringResource(R.string.browse_share), Icons.Rounded.Share, enabled) { onShare(chosen) }
    when (favorite?.lookup?.adds()) {
        true -> all += SelectionAction("FAVORITE", stringResource(R.string.browse_favorite_add),
            Icons.Rounded.FavoriteBorder, enabled) { favorite.toggle() }
        false -> all += SelectionAction("FAVORITE", stringResource(R.string.browse_favorite_remove),
            Icons.Rounded.Favorite, enabled) { favorite.toggle() }
        null -> Unit
    }
    if (onDetails != null && chosen.size == 1) {
        val target = state.detailsTarget()
        all += SelectionAction("DETAILS", stringResource(R.string.browse_details), Icons.Rounded.Info, target != null) {
            target?.let(onDetails)
        }
    }
    if (onTransfer != null) {
        all += SelectionAction("COPY", stringResource(R.string.browse_transfer_copy), Icons.Rounded.ContentCopy, enabled) {
            onTransfer(TransferKind.COPY, chosen, onClear)
        }
        all += SelectionAction("MOVE", stringResource(R.string.browse_transfer_move),
            Icons.AutoMirrored.Rounded.DriveFileMove, enabled) { onTransfer(TransferKind.MOVE, chosen, onClear) }
    }
    if (onHide != null) all += SelectionAction("HIDE", stringResource(R.string.browse_hide), Icons.Rounded.VisibilityOff,
        enabled) { onHide(chosen, onClear) }
    if (onLock != null) all += SelectionAction("LOCK", stringResource(R.string.browse_lock), Icons.Rounded.Lock, enabled) {
        onLock(ShareLock.Items(state.items.keys.toList()))
    }
    if (state.failed) GalleryTopAppBarIconButton(GalleryIconGlyph.REFRESH, stringResource(R.string.browse_timeline_retry), onRetry)
    val shown = buttons.mapNotNull { name -> all.firstOrNull { it.name == name } }
    shown.forEach { GalleryTopAppBarVectorButton(it.icon, it.label, it.run, enabled = it.enabled) }
    val overflow = (all - shown.toSet()).map { GalleryOverflowItem(it.label, it.enabled, it.icon, onClick = it.run) } +
        listOfNotNull(when (pin?.lookup) {
            SelectionPinLookup.AllPinned ->
                GalleryOverflowItem(stringResource(pin.place.unpinLabel()), enabled, Icons.Outlined.PushPin) { pin.toggle() }
            SelectionPinLookup.Mixed ->
                GalleryOverflowItem(stringResource(pin.place.pinLabel()), enabled, Icons.Rounded.PushPin) { pin.toggle() }
            else -> null
        }) + toolItems(chosen, enabled)
    if (overflow.isNotEmpty()) GalleryOverflowMenu(overflow, inTopAppBar = true)
}

/** The picture and video tools that fit what is selected. The screens live in the app module. */
@Composable
private fun toolItems(chosen: List<MediaTile>, enabled: Boolean): List<GalleryOverflowItem> {
    val context = androidx.compose.ui.platform.LocalContext.current
    if (chosen.isEmpty()) return emptyList()
    val images = chosen.all { it.key.kind == MediaKind.IMAGE }
    val videos = chosen.all { it.key.kind == MediaKind.VIDEO }
    @Composable
    fun tool(label: Int, icon: ImageVector, screen: String) = GalleryOverflowItem(stringResource(label), enabled, icon) {
        val uris = ArrayList(chosen.map {
            android.content.ContentUris.withAppendedId(
                if (it.key.kind == MediaKind.VIDEO) android.provider.MediaStore.Video.Media.getContentUri(it.key.volumeName)
                else android.provider.MediaStore.Images.Media.getContentUri(it.key.volumeName),
                it.key.mediaStoreId)
        })
        context.startActivity(android.content.Intent()
            .setClassName(context.packageName, "com.samiiino.gallery.$screen")
            .putParcelableArrayListExtra("uris", uris))
    }
    return buildList {
        if (images && chosen.size in 2..6) add(tool(R.string.browse_collage, Icons.Rounded.Dashboard, "CollageActivity"))
        if (images && chosen.size == 1) add(tool(R.string.browse_markup, Icons.Rounded.Draw, "MarkupActivity"))
        if (images && chosen.size == 2) add(tool(R.string.browse_compare, Icons.Rounded.Compare, "CompareActivity"))
        if (images && chosen.size in 2..10) add(tool(R.string.browse_stitch, Icons.Rounded.ViewStream, "StitchActivity"))
        if (images && chosen.size in 2..100) add(tool(R.string.browse_batch_edit, Icons.Rounded.Tune, "BatchEditActivity"))
        if (images && chosen.size <= 50) add(tool(R.string.browse_send_small, Icons.Rounded.Compress, "ShareSmallActivity"))
        if (images && chosen.size <= 100) add(tool(R.string.browse_pdf, Icons.Rounded.PictureAsPdf, "PdfActivity"))
        if (videos && chosen.size == 1) add(tool(R.string.browse_gif, Icons.Rounded.Gif, "GifActivity"))
        if (chosen.size <= 500) add(tool(R.string.browse_tags, Icons.Rounded.Sell, "TagsActivity"))
        if (videos && chosen.size in 1..20) add(tool(R.string.browse_video_tools, Icons.Rounded.Movie, "VideoToolsActivity"))
    }
}

private fun SelectionPinPlace.pinLabel(): Int = when (this) {
    SelectionPinPlace.TIMELINE -> R.string.browse_pin_timeline
    SelectionPinPlace.ALBUM -> R.string.browse_pin_in_album
    SelectionPinPlace.FOLDER -> R.string.browse_pin_in_folder
}

private fun SelectionPinPlace.unpinLabel(): Int = when (this) {
    SelectionPinPlace.TIMELINE -> R.string.browse_unpin_timeline
    SelectionPinPlace.ALBUM -> R.string.browse_unpin_from_album
    SelectionPinPlace.FOLDER -> R.string.browse_unpin_from_folder
}

internal fun MediaSelectionState.detailsTarget(): MediaTile? = items.values.singleOrNull()?.takeIf { verified }

@Composable
internal fun rememberSelectableMediaPreview(
    renderer: PreviewRenderer,
    model: MediaSelectionViewModel,
    scope: MediaSelectionScope,
    onOpen: ((MediaTile) -> Unit)?,
): TimelinePreview {
    val state by model.state.collectAsStateWithLifecycle()
    val selection by rememberUpdatedState(state)
    val open by rememberUpdatedState(onOpen)
    return remember(renderer, model, scope) {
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
                var failed by remember(tile.key) { mutableStateOf(false) }
                var retryToken by remember(tile.key) { mutableLongStateOf(0L) }
                val retryLabel = stringResource(com.samiiino.gallery.media.R.string.media_retry_preview)
                val retryAction = if (failed) CustomAccessibilityAction(retryLabel) {
                    retryToken++
                    true
                } else null
                val selected = tile.key in selection.items
                val active = selection.active
                val selectLabel = stringResource(R.string.browse_select_item)
                val toggleLabel = stringResource(if (selected) R.string.browse_deselect_item else R.string.browse_select_item)
                val style = LocalGridStyle.current
                val area = LocalDragSelect.current
                val dragTile = remember { DragSelectTile() }
                SideEffect {
                    dragTile.tile = tile
                    dragTile.model = model
                    dragTile.scope = scope
                }
                DisposableEffect(area) {
                    area?.tiles?.add(dragTile)
                    onDispose { area?.tiles?.remove(dragTile) }
                }
                Box(modifier.onGloballyPositioned { dragTile.coordinates = it }.combinedClickable(
                    role = if (active) Role.Checkbox else Role.Button,
                    onClickLabel = if (active) toggleLabel else stringResource(R.string.browse_open_item),
                    onLongClickLabel = selectLabel,
                    onLongClick = { if (!selected && area?.dragging != true) model.select(listOf(tile), scope) },
                    onClick = { if (model.state.value.active) model.toggle(tile, scope) else open?.invoke(tile) },
                ).semantics {
                    this.contentDescription = contentDescription
                    if (retryAction != null) customActions = listOf(retryAction)
                    if (active) {
                        this.selected = selected
                        toggleableState = if (selected) ToggleableState.On else ToggleableState.Off
                    }
                }.testTag("selectable-media:${tile.key.volumeName}:${tile.key.kind}:${tile.key.mediaStoreId}")) {
                    val amount = if (active) animateFloatAsState(if (selected) 1f else 0f,
                        MaterialTheme.motionScheme.fastSpatialSpec(), label = "selected").value else 0f
                    val shrink = style.selection == SelectionStyle.SHRINK
                    if (active && shrink) Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.primaryContainer))
                    renderer(PreviewRequest(tile.toPreviewSource(settledTileEdgePx), contentDescription, failureDescription,
                        retryToken = retryToken, onFailureChange = { failed = it }),
                        Modifier.fillMaxSize().then(if (!active || !shrink) Modifier else Modifier.graphicsLayer {
                            val scale = 1f - SELECTED_INSET * amount
                            scaleX = scale
                            scaleY = scale
                            shape = SelectedShape
                            clip = amount > 0f
                        }).clearAndSetSemantics {})
                    if (selected && style.selection == SelectionStyle.OUTLINE) {
                        Box(Modifier.fillMaxSize().border(3.dp, MaterialTheme.colorScheme.primary, style.tileShape))
                    }
                    if (selected && style.selection == SelectionStyle.TINT) {
                        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)))
                    }
                    if (style.tileBorder) {
                        Box(Modifier.fillMaxSize().border(1.dp, MaterialTheme.colorScheme.outline, style.tileShape))
                    }
                    if (style.fileNames) {
                        Text(tile.displayName, color = GalleryMediaOverlay.content, style = MaterialTheme.typography.labelSmall,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth()
                                .background(GalleryMediaOverlay.container).padding(horizontal = 4.dp, vertical = 1.dp)
                                .clearAndSetSemantics {})
                    }
                    if (active) GallerySelectionBadge(selected, Modifier.align(
                        if (style.checkPosition == CheckPosition.TOP_START) Alignment.TopStart else Alignment.TopEnd).padding(6.dp))
                }
            }
        }
    }
}

private const val SELECTED_INSET = 0.16f
private val SelectedShape = RoundedCornerShape(14.dp)
