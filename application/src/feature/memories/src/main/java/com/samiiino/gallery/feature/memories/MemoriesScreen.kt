package com.samiiino.gallery.feature.memories

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import com.samiiino.gallery.domain.memories.MemoryMilestoneUnit
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.samiiino.gallery.design.GalleryEmptyState
import com.samiiino.gallery.design.GalleryErrorState
import com.samiiino.gallery.design.GalleryHeaderScroll
import com.samiiino.gallery.design.GalleryHeaderSettle
import com.samiiino.gallery.design.GalleryIconGlyph
import com.samiiino.gallery.design.GalleryLargeHeader
import com.samiiino.gallery.design.GalleryLoadingState
import com.samiiino.gallery.design.GalleryPermissionScope
import com.samiiino.gallery.design.GalleryPermissionState
import com.samiiino.gallery.design.GalleryRegionAwareRootLayout
import com.samiiino.gallery.design.GalleryRootLayoutRegion
import com.samiiino.gallery.design.GalleryTopAppBar
import com.samiiino.gallery.design.GalleryTopAppBarIconButton
import com.samiiino.gallery.design.galleryLargeHeaderHeight
import com.samiiino.gallery.design.galleryUnderHeader
import com.samiiino.gallery.design.rememberGalleryHeaderScroll
import com.samiiino.gallery.library.MemoryCard
import com.samiiino.gallery.media.PreviewRenderer
import java.time.LocalDate

const val MEMORIES_GRID_TEST_TAG = "memories-grid"
private const val FAVORITES_ITEM_KEY = "favorites"
private val HeaderGridGap = 4.dp

@Composable
fun MemoriesScreen(
    state: MemoriesScreenState,
    previewRenderer: PreviewRenderer,
    onOpenMemory: (MemoryCard, LocalDate) -> Unit,
    onRequestAccess: () -> Unit,
    onRetry: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    layoutRegions: List<GalleryRootLayoutRegion> = emptyList(),
    onChooseAlbums: () -> Unit = {},
    favorites: MemoryFavorites? = null,
    onOpenFavorites: () -> Unit = {},
    onPlayFavorites: () -> Unit = {},
) {
    val chooseAlbums = stringResource(R.string.memories_choose_albums)
    val title = stringResource(R.string.memories_title)
    val headerScroll = key(state is MemoriesScreenState.Ready) { rememberGalleryHeaderScroll() }
    val locale = LocalConfiguration.current.locales[0]
    val formats = remember(locale) { MemoryFormats(locale) }
    val onThisDay = (state as? MemoriesScreenState.Ready)
        ?.let { stringResource(R.string.memories_on_this_day, formats.today(it.day.today)) }
    GalleryRegionAwareRootLayout(
        layoutRegions = layoutRegions,
        ready = state is MemoriesScreenState.Ready,
        modifier = modifier,
        header = {
            GalleryTopAppBar(
                title = title,
                collapsed = headerScroll::collapsed,
                actions = {
                    MemoryToolButtons()
                    GalleryTopAppBarIconButton(
                        glyph = GalleryIconGlyph.SETTINGS,
                        contentDescription = stringResource(com.samiiino.gallery.design.R.string.design_settings),
                        onClick = onOpenSettings,
                    )
                    GalleryTopAppBarIconButton(GalleryIconGlyph.ALBUMS, chooseAlbums, onChooseAlbums)
                },
            )
        },
    ) { regionIndex, regionCount, bottomOverlayClearanceDp, regionModifier ->
        val leading = regionIndex == 0
        Box(regionModifier) {
            val below = Modifier.fillMaxSize().padding(top = if (leading) galleryLargeHeaderHeight() else 0.dp)
            when (state) {
                MemoriesScreenState.Opening -> Unit
                MemoriesScreenState.Loading -> GalleryLoadingState(stringResource(R.string.memories_loading), below)
                MemoriesScreenState.PermissionRequired ->
                    GalleryPermissionState(GalleryPermissionScope.IMAGES_AND_VIDEOS, onRequestAccess, below)
                MemoriesScreenState.Empty -> {
                    val shown = favorites?.takeIf { leading }
                    if (shown == null) MemoriesEmpty(below, chooseAlbums, onChooseAlbums) else BoxWithConstraints(below) {
                        val height = favoritesCardHeight(maxWidth.value).coerceAtMost(maxHeight / 2)
                        Column {
                            MemoryFavoritesCard(
                                favorites = shown,
                                height = height,
                                formats = formats,
                                renderer = previewRenderer,
                                onOpen = onOpenFavorites,
                                onPlay = onPlayFavorites,
                                modifier = Modifier.padding(
                                    start = MEMORY_GRID_SIDE_PADDING_DP.dp,
                                    top = HeaderGridGap,
                                    end = MEMORY_GRID_SIDE_PADDING_DP.dp,
                                ),
                            )
                            MemoriesEmpty(Modifier.fillMaxWidth().weight(1f), chooseAlbums, onChooseAlbums)
                        }
                    }
                }
                MemoriesScreenState.Unavailable ->
                    GalleryErrorState(stringResource(R.string.memories_unavailable), onRetry, below)
                is MemoriesScreenState.Ready -> MemoryCardGrid(
                    state = state,
                    formats = formats,
                    regionIndex = regionIndex,
                    regionCount = regionCount,
                    bottomOverlayClearanceDp = bottomOverlayClearanceDp,
                    renderer = previewRenderer,
                    onOpenMemory = onOpenMemory,
                    headerScroll = headerScroll.takeIf { leading },
                    favorites = favorites?.takeIf { leading },
                    onOpenFavorites = onOpenFavorites,
                    onPlayFavorites = onPlayFavorites,
                )
            }
            if (leading) MemoriesHeader(title, onThisDay, headerScroll)
        }
    }
}

private enum class MemorySection(val title: Int) {
    ON_THIS_DAY(R.string.memories_section_today),
    RECENT(R.string.memories_section_recent),
    MONTHS(R.string.memories_section_months),
    BIG_DAYS(R.string.memories_section_big_days),
    YEARS(R.string.memories_section_years),
}

private fun MemoryCard.section(): MemorySection = when (cohort.milestone.unit) {
    MemoryMilestoneUnit.RECENT -> MemorySection.RECENT
    MemoryMilestoneUnit.MONTH_RECAP -> MemorySection.MONTHS
    MemoryMilestoneUnit.BIG_DAY -> MemorySection.BIG_DAYS
    MemoryMilestoneUnit.YEAR_RECAP -> MemorySection.YEARS
    MemoryMilestoneUnit.MONTHS, MemoryMilestoneUnit.YEARS, MemoryMilestoneUnit.HALF_YEARS -> MemorySection.ON_THIS_DAY
}

@Composable
private fun MemoryCardGrid(
    state: MemoriesScreenState.Ready,
    formats: MemoryFormats,
    regionIndex: Int,
    regionCount: Int,
    bottomOverlayClearanceDp: Float,
    renderer: PreviewRenderer,
    onOpenMemory: (MemoryCard, LocalDate) -> Unit,
    headerScroll: GalleryHeaderScroll?,
    favorites: MemoryFavorites?,
    onOpenFavorites: () -> Unit,
    onPlayFavorites: () -> Unit,
) {
    val cards = remember(state.cards, regionIndex, regionCount) {
        state.cards.filterIndexed { index, _ -> index % regionCount == regionIndex }
    }
    val grid = rememberLazyGridState()
    RevealAddedFavorites(favorites != null, grid)
    GalleryHeaderSettle(headerScroll, grid)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val spec = remember(maxWidth) { memoryGridSpec(maxWidth.value) }
        LazyVerticalGrid(
            columns = GridCells.Fixed(spec.columns),
            state = grid,
            modifier = Modifier.fillMaxSize().galleryUnderHeader(headerScroll).testTag(MEMORIES_GRID_TEST_TAG),
            contentPadding = PaddingValues(
                start = MEMORY_GRID_SIDE_PADDING_DP.dp,
                top = if (headerScroll != null) HeaderGridGap else MEMORY_GRID_GAP_DP.dp,
                end = MEMORY_GRID_SIDE_PADDING_DP.dp,
                bottom = bottomOverlayClearanceDp.coerceAtLeast(MEMORY_GRID_GAP_DP).dp,
            ),
            horizontalArrangement = Arrangement.spacedBy(MEMORY_GRID_GAP_DP.dp),
            verticalArrangement = Arrangement.spacedBy(MEMORY_GRID_GAP_DP.dp),
        ) {
            if (favorites != null) {
                item(key = FAVORITES_ITEM_KEY, span = { GridItemSpan(maxLineSpan) }, contentType = FAVORITES_ITEM_KEY) {
                    MemoryFavoritesCard(
                        favorites = favorites,
                        height = (spec.cardHeightDp * MEMORY_FAVORITES_HEIGHT_SHARE).dp,
                        formats = formats,
                        renderer = renderer,
                        onOpen = onOpenFavorites,
                        onPlay = onPlayFavorites,
                    )
                }
            }
            MemorySection.entries.forEach { section ->
                val inSection = cards.filter { it.section() == section }
                if (inSection.isEmpty()) return@forEach
                item(key = section.name, span = { GridItemSpan(maxLineSpan) }, contentType = "section") {
                    Text(stringResource(section.title), Modifier.padding(top = 8.dp).semantics { heading() },
                        style = MaterialTheme.typography.titleMedium)
                }
                items(count = inSection.size, key = { inSection[it].cohort.id }, contentType = { "card" },
                    // The first of each section leads it across the whole width.
                    span = { GridItemSpan(if (it == 0) maxLineSpan else 1) }) { index ->
                    val card = inSection[index]
                    MemoryCardView(
                        card = card,
                        labels = memoryCardLabels(card, formats),
                        height = spec.cardHeightDp.dp,
                        renderer = renderer,
                        onOpen = { onOpenMemory(card, state.day.today) },
                    )
                }
            }
        }
    }
}

@Composable
private fun MemoriesEmpty(modifier: Modifier, chooseAlbums: String, onChooseAlbums: () -> Unit) = GalleryEmptyState(
    title = stringResource(R.string.memories_empty_title),
    message = stringResource(R.string.memories_empty_message),
    modifier = modifier,
    actionLabel = chooseAlbums,
    onAction = onChooseAlbums,
)

@Composable
private fun RevealAddedFavorites(shown: Boolean, grid: LazyGridState) {
    val last = remember { booleanArrayOf(shown) }
    if (last[0] == shown) return
    last[0] = shown
    val atTop = Snapshot.withoutReadObservation { grid.firstVisibleItemIndex == 0 && grid.firstVisibleItemScrollOffset == 0 }
    if (shown && atTop) grid.requestScrollToItem(0)
}

private fun favoritesCardHeight(regionWidthDp: Float) =
    (memoryGridSpec(regionWidthDp).cardHeightDp * MEMORY_FAVORITES_HEIGHT_SHARE).dp

@Composable
private fun MemoriesHeader(title: String, onThisDay: String?, scroll: GalleryHeaderScroll) {
    if (onThisDay == null) {
        GalleryLargeHeader(title, null, scroll)
        return
    }
    Box(Modifier.graphicsLayer { translationY = -scroll.collapsedPx }) {
        GalleryLargeHeader(title, onThisDay, scroll, travels = false, supportingIsHeading = true)
    }
}
