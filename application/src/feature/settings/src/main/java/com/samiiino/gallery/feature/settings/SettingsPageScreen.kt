package com.samiiino.gallery.feature.settings

import androidx.compose.ui.platform.LocalConfiguration
import com.samiiino.gallery.domain.navigation.SettingsPage
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.samiiino.gallery.design.GalleryGroupPosition
import com.samiiino.gallery.design.GalleryGroupRowGap
import com.samiiino.gallery.design.GalleryLoadingState
import com.samiiino.gallery.design.GallerySpacing
import com.samiiino.gallery.design.galleryGroupPosition
import com.samiiino.gallery.domain.navigation.SettingTarget
import com.samiiino.gallery.preferences.AppChoice
import com.samiiino.gallery.preferences.AppLocale
import com.samiiino.gallery.preferences.AppList
import com.samiiino.gallery.preferences.AppPalette
import com.samiiino.gallery.preferences.AppTheme
import com.samiiino.gallery.preferences.AppToggle
import com.samiiino.gallery.preferences.CollectionLayout
import com.samiiino.gallery.preferences.DoubleTapZoom
import com.samiiino.gallery.preferences.GridSetting
import com.samiiino.gallery.preferences.MediaGridSurface
import com.samiiino.gallery.preferences.PinnedMarker

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SettingsPageScreen(
    state: SettingsPageState,
    callbacks: SettingsPageCallbacks,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val section = SettingsCatalog.page(state.page)
    val items = section.items
    val focusRequesters = remember {
        SettingTarget.entries.associateWith { FocusRequester() }
    }
    val placementEpochs = remember { mutableStateMapOf<SettingTarget, Int>() }
    val windowInfo = LocalWindowInfo.current
    var deepLinkFocusPending by rememberSaveable {
        mutableStateOf(state.target != null)
    }
    val target = state.target?.row
    LaunchedEffect(target, deepLinkFocusPending) {
        if (target == null || !deepLinkFocusPending) return@LaunchedEffect
        val targetIndex = items.indexOfFirst { it.target == target }
        if (targetIndex < 0) return@LaunchedEffect
        listState.scrollToItem(targetIndex + if (state.failureMessage != null) 1 else 0)
        snapshotFlow {
            Triple(
                placementEpochs[target] ?: 0,
                windowInfo.isWindowFocused,
                deepLinkFocusPending,
            )
        }.collect { (placementEpoch, windowFocused, pending) ->
            if (pending && placementEpoch > 0 && windowFocused) {
                focusRequesters.getValue(target).requestFocus()
            }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        SettingsHeader(
            title = stringResource(section.titleResource),
            onBack = callbacks.onBack,
        )
        if (state.loading) {
            GalleryLoadingState(
                status = stringResource(R.string.settings_loading_preferences),
                modifier = Modifier.fillMaxSize(),
                title = null,
            )
            return@Column
        }
        // Pinned above the list so the effect of an option can be seen while changing it.
        if ((state.page == SettingsPage.APPEARANCE || state.page == SettingsPage.BROWSING) &&
            LocalConfiguration.current.screenHeightDp >= PREVIEW_MIN_SCREEN_HEIGHT_DP) {
            LookPreview(state, Modifier.padding(horizontal = GallerySpacing.md, vertical = GallerySpacing.xs))
        }
        Box(modifier = Modifier.weight(1f)) {
            LazyColumn(
                state = listState,
                contentPadding = SettingsPagePadding,
                modifier = Modifier.fillMaxSize(),
            ) {
                state.failureMessage?.let { message ->
                    item(key = "update-failure") {
                        SettingsPanel(
                            modifier = Modifier.padding(bottom = GallerySpacing.md),
                            container = MaterialTheme.colorScheme.errorContainer,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(GallerySpacing.sm),
                            ) {
                                Text(
                                    text = message,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(
                                    onClick = callbacks.onRetry,
                                    shapes = ButtonDefaults.shapes(),
                                    colors = ButtonDefaults.textButtonColors(
                                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                    ),
                                ) {
                                    Text(stringResource(R.string.settings_try_again))
                                }
                            }
                        }
                    }
                }
                itemsIndexed(
                    items = items,
                    key = { _, item -> item.target.name },
                ) { index, item ->
                    val targetModifier = Modifier
                        .testTag("setting-${item.target.name}")
                        .onGloballyPositioned {
                            placementEpochs[item.target] =
                                (placementEpochs[item.target] ?: 0) + 1
                        }
                        .onFocusChanged { focusState ->
                            if (
                                focusState.isFocused &&
                                state.target?.row == item.target &&
                                deepLinkFocusPending
                            ) {
                                deepLinkFocusPending = false
                            }
                        }
                        .focusRequester(focusRequesters.getValue(item.target))
                        .focusable()
                    val title = settingGroupTitle(item.target)
                    val startsGroup = index == 0 || title != null
                    val endsGroup = index == items.lastIndex || settingGroupTitle(items[index + 1].target) != null
                    Column(modifier = Modifier.padding(top = if (startsGroup) 0.dp else GalleryGroupRowGap)) {
                        title?.let { SettingsSectionTitle(stringResource(it), compact = index == 0) }
                        SettingItem(
                            item = item,
                            state = state,
                            callbacks = callbacks,
                            position = galleryGroupPosition(joinsPrevious = !startsGroup, joinsNext = !endsGroup),
                            targetModifier = targetModifier,
                        )
                    }
                }
            }
            if (state.updateInProgress) {
                LinearWavyProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = GallerySpacing.md)
                        .align(Alignment.TopCenter),
                )
            }
        }
    }
}

private fun settingGroupTitle(target: SettingTarget): Int? = when (target) {
    SettingTarget.START_PAGE -> R.string.settings_section_navigation
    SettingTarget.COMPACT_GRID -> R.string.settings_section_grids
    SettingTarget.PINNED_MARKER -> R.string.settings_section_collections
    SettingTarget.MEDIA_BADGES -> R.string.settings_section_thumbnails
    SettingTarget.GRID_SPACING -> R.string.settings_section_grid_style
    SettingTarget.COLOR_STYLE -> R.string.settings_section_look
    SettingTarget.DESIGN_BACKUP -> R.string.settings_section_backup
    SettingTarget.VIDEO_START -> R.string.settings_section_videos
    SettingTarget.DOUBLE_TAP_ZOOM -> R.string.settings_section_photos
    SettingTarget.MEMORY_PHOTO_TIME -> R.string.settings_section_memories
    else -> null
}

@Composable
private fun SettingItem(
    item: SettingCatalogItem,
    state: SettingsPageState,
    callbacks: SettingsPageCallbacks,
    position: GalleryGroupPosition,
    targetModifier: Modifier,
) {
    val enabled = !state.updateInProgress
    when (item.target) {
        SettingTarget.APP_LANGUAGE -> DialogChoiceSection(
            title = stringResource(item.titleResource),
            choices = AppLocale.entries,
            selected = state.locale,
            enabled = enabled,
            itemKey = AppLocale::name,
            label = {
                when (it) {
                    AppLocale.SYSTEM -> stringResource(R.string.settings_system)
                    AppLocale.ENGLISH -> stringResource(R.string.settings_english)
                    AppLocale.ARABIC -> stringResource(R.string.settings_arabic)
                }
            },
            onSelect = callbacks.onSelectLocale,
            position = position,
            modifier = targetModifier,
        )
        SettingTarget.THEME -> ConnectedChoiceSection(
            title = stringResource(item.titleResource),
            summary = stringResource(item.summaryResource),
            choices = AppTheme.entries,
            selected = state.theme,
            enabled = enabled,
            label = {
                when (it) {
                    AppTheme.SYSTEM -> stringResource(R.string.settings_system)
                    AppTheme.LIGHT -> stringResource(R.string.settings_light)
                    AppTheme.DARK -> stringResource(R.string.settings_dark)
                }
            },
            onSelect = callbacks.onSelectTheme,
            position = position,
            modifier = targetModifier,
        )
        SettingTarget.COLOR_PALETTE -> PaletteChoiceSection(
            title = stringResource(item.titleResource),
            choices = AppPalette.entries,
            selected = state.palette.takeIf { state.accent == 0 },
            enabled = enabled,
            label = { paletteLabel(it) },
            onSelect = callbacks.onSelectPalette,
            position = position,
            modifier = targetModifier,
        )
        SettingTarget.ACCENT_COLOR -> AccentColorSection(
            title = stringResource(item.titleResource),
            summary = stringResource(item.summaryResource),
            selected = state.accent,
            enabled = enabled,
            onSelect = callbacks.onSelectAccent,
            position = position,
            modifier = targetModifier,
        )
        SettingTarget.TAB_ORDER -> OrderedListSection(
            title = stringResource(item.titleResource),
            summary = stringResource(item.summaryResource),
            options = TAB_OPTIONS,
            defaults = TAB_OPTIONS.map { it.first },
            saved = state.tabOrder,
            fixed = "TIMELINE",
            maximum = TAB_OPTIONS.size,
            enabled = enabled,
            onSave = { callbacks.onSetList(AppList.TABS, it) },
            position = position,
            modifier = targetModifier,
        )
        SettingTarget.SELECTION_BUTTONS -> OrderedListSection(
            title = stringResource(item.titleResource),
            summary = stringResource(item.summaryResource),
            options = SELECTION_OPTIONS,
            defaults = listOf("TRASH", "SHARE"),
            saved = state.selectionButtons,
            fixed = null,
            maximum = 4,
            enabled = enabled,
            onSave = { callbacks.onSetList(AppList.SELECTION_BUTTONS, it) },
            position = position,
            modifier = targetModifier,
        )
        SettingTarget.VIEWER_MENU -> OrderedListSection(
            title = stringResource(item.titleResource),
            summary = stringResource(item.summaryResource),
            options = VIEWER_MENU_OPTIONS,
            defaults = VIEWER_MENU_OPTIONS.map { it.first },
            saved = state.viewerMenu,
            fixed = null,
            maximum = VIEWER_MENU_OPTIONS.size,
            enabled = enabled,
            onSave = { callbacks.onSetList(AppList.VIEWER_MENU, it) },
            position = position,
            modifier = targetModifier,
        )
        SettingTarget.PRIVACY_EXTRAS -> CleanerSection(
            title = stringResource(item.titleResource),
            summary = stringResource(item.summaryResource),
            position = position,
            modifier = targetModifier,
            screen = "com.samiiino.gallery.PrivacyActivity",
            action = R.string.settings_privacy_open,
        )
        SettingTarget.SLIDESHOW_MUSIC -> CleanerSection(
            title = stringResource(item.titleResource),
            summary = stringResource(item.summaryResource),
            position = position,
            modifier = targetModifier,
            screen = "com.samiiino.gallery.MusicActivity",
            action = R.string.settings_privacy_open,
        )
        SettingTarget.STORAGE_CLEANER -> CleanerSection(
            title = stringResource(item.titleResource),
            summary = stringResource(item.summaryResource),
            position = position,
            modifier = targetModifier,
        )
        SettingTarget.APP_ICON -> AppIconSection(
            title = stringResource(item.titleResource),
            summary = stringResource(item.summaryResource),
            enabled = enabled,
            position = position,
            modifier = targetModifier,
        )
        SettingTarget.NAVIGATION_ANIMATIONS -> SwitchSection(
            title = stringResource(item.titleResource),
            summary = stringResource(item.summaryResource),
            checked = state.navigationAnimations,
            enabled = enabled,
            onCheckedChange = callbacks.onSetNavigationAnimations,
            position = position,
            modifier = targetModifier,
        )
        SettingTarget.CONFIRM_TRASH -> SwitchSection(
            title = stringResource(item.titleResource),
            summary = stringResource(item.summaryResource),
            checked = state.confirmTrash,
            enabled = enabled,
            onCheckedChange = callbacks.onSetConfirmTrash,
            position = position,
            modifier = targetModifier,
        )
        SettingTarget.ASK_HOW_TO_SHARE -> SwitchSection(
            title = stringResource(item.titleResource),
            summary = stringResource(item.summaryResource),
            checked = state.askHowToShare,
            enabled = enabled && !state.askHowToShare,
            onCheckedChange = callbacks.onSetAskHowToShare,
            position = position,
            modifier = targetModifier,
        )
        SettingTarget.CLEAN_SHARED_VIDEOS -> SwitchSection(
            title = stringResource(item.titleResource),
            summary = stringResource(item.summaryResource),
            checked = state.cleanSharedVideos,
            enabled = enabled,
            onCheckedChange = callbacks.onSetCleanSharedVideos,
            position = position,
            modifier = targetModifier,
        )
        SettingTarget.DESIGN_BACKUP -> DesignBackupSection(
            title = stringResource(item.titleResource),
            summary = stringResource(item.summaryResource),
            enabled = enabled,
            onExport = callbacks.onExportDesign,
            onImport = callbacks.onImportDesign,
            position = position,
            modifier = targetModifier,
        )
        SettingTarget.SAVED_THEMES -> SavedThemesSection(
            title = stringResource(item.titleResource),
            summary = stringResource(item.summaryResource),
            enabled = enabled,
            currentDesign = callbacks.onDesignText,
            onApply = callbacks.onApplyDesign,
            position = position,
            modifier = targetModifier,
        )
        SettingTarget.DELETE_WAIT,
        SettingTarget.ROOT_SWIPE,
        SettingTarget.MEDIA_BADGES,
        SettingTarget.TILE_BORDER,
        SettingTarget.NAV_LABELS,
        SettingTarget.FILE_NAMES,
        SettingTarget.SELECTION_HAPTICS,
        SettingTarget.DAY_GROUP_CORNERS,
        SettingTarget.DRAG_SELECT,
        SettingTarget.LAST_VIEWED_LABEL,
        SettingTarget.ALBUM_JUMP_BACK,
        SettingTarget.VIDEO_KEEP_SCREEN_ON,
        SettingTarget.ANIMATED_AUTOPLAY,
        SettingTarget.VIEWER_SYSTEM_BARS,
        SettingTarget.MEMORY_VIDEOS_MUTED,
        SettingTarget.LOCK_HIDE_PREVIEW,
        SettingTarget.BLOCK_SCREENSHOTS,
        SettingTarget.PURE_BLACK,
        SettingTarget.HIGH_REFRESH,
        SettingTarget.VIEWER_MAX_BRIGHTNESS,
        SettingTarget.VIEWER_KEEP_AWAKE,
        SettingTarget.VIDEO_GESTURE_BRIGHTNESS,
        SettingTarget.VIDEO_GESTURE_VOLUME,
        SettingTarget.VIDEO_DOUBLE_TAP_SEEK,
        SettingTarget.VIDEO_SWIPE_SEEK,
        SettingTarget.VIDEO_HOLD_SPEED,
        SettingTarget.VIDEO_LOOP,
        SettingTarget.VIDEO_SKIP_BUTTONS,
        SettingTarget.VIDEO_REMAINING_TIME,
        SettingTarget.VIDEO_AUTO_ROTATE,
        -> {
            val toggle = requireNotNull(item.target.toggle)
            SwitchSection(
                title = stringResource(item.titleResource),
                summary = stringResource(item.summaryResource),
                checked = state.toggles[toggle] ?: toggle.default,
                enabled = enabled,
                onCheckedChange = { callbacks.onSetToggle(toggle, it) },
                position = position,
                modifier = targetModifier,
            )
        }
        SettingTarget.START_PAGE,
        SettingTarget.VIDEO_START,
        SettingTarget.VIDEO_RESUME,
        SettingTarget.SEEK_STEP,
        SettingTarget.MEMORY_PHOTO_TIME,
        SettingTarget.APP_LOCK,
        SettingTarget.TRANSITION_STYLE,
        SettingTarget.ANIMATION_SPEED,
        SettingTarget.DELETE_MODE,
        SettingTarget.PERFORMANCE_MODE,
        SettingTarget.VIDEO_SPEED,
        SettingTarget.VIDEO_HOLD_RATE,
        SettingTarget.VIDEO_PICTURE,
        SettingTarget.VIDEO_CONTROLS_TIMEOUT,
        SettingTarget.VIDEO_GESTURE_SENSITIVITY,
        SettingTarget.GRID_SPACING,
        SettingTarget.TILE_CORNERS,
        SettingTarget.SELECTION_STYLE,
        SettingTarget.DATE_ALIGNMENT,
        SettingTarget.CHECK_POSITION,
        SettingTarget.DAY_GROUP_RADIUS,
        SettingTarget.TAB_SHAPE,
        SettingTarget.APP_FONT,
        SettingTarget.TEXT_SIZE,
        SettingTarget.APP_CORNERS,
        SettingTarget.COLOR_STYLE,
        SettingTarget.DAY_HEADER_SIZE,
        SettingTarget.DRAG_SCROLL_SPEED,
        SettingTarget.PHOTO_DOUBLE_TAP,
        SettingTarget.PHOTO_SWIPE_UP,
        SettingTarget.PHOTO_SWIPE_DOWN,
        SettingTarget.SLIDESHOW_TIME,
        SettingTarget.SLIDESHOW_TRANSITION,
        SettingTarget.DAY_STYLE,
        SettingTarget.VIBRATION_STRENGTH,
        SettingTarget.VIDEO_LEFT_SWIPE,
        SettingTarget.VIDEO_RIGHT_SWIPE,
        SettingTarget.VIDEO_LEFT_TAP,
        SettingTarget.VIDEO_MIDDLE_TAP,
        SettingTarget.VIDEO_RIGHT_TAP,
        -> {
            val choice = requireNotNull(item.target.choice)
            DialogChoiceSection(
                title = stringResource(item.titleResource),
                choices = choice.options,
                selected = state.choices[choice] ?: choice.default,
                enabled = enabled,
                itemKey = { it.name },
                label = { choiceLabelText(it) },
                onSelect = { callbacks.onSelectChoice(choice, it) },
                position = position,
                modifier = targetModifier,
            )
        }
        SettingTarget.PINNED_MARKER -> PinnedMarkerSection(
            title = stringResource(item.titleResource),
            marker = (state.choices[AppChoice.PINNED_MARKER] ?: AppChoice.PINNED_MARKER.default) as PinnedMarker,
            enabled = enabled,
            onSelect = { callbacks.onSelectChoice(AppChoice.PINNED_MARKER, it) },
            position = position,
            modifier = targetModifier,
        )
        SettingTarget.DOUBLE_TAP_ZOOM -> DoubleTapZoomSection(
            title = stringResource(item.titleResource),
            steps = state.toggles[AppToggle.DOUBLE_TAP_STEPS] ?: AppToggle.DOUBLE_TAP_STEPS.default,
            zoom = (state.choices[AppChoice.DOUBLE_TAP_ZOOM] ?: AppChoice.DOUBLE_TAP_ZOOM.default) as DoubleTapZoom,
            enabled = enabled,
            onChange = callbacks.onSetDoubleTap,
            position = position,
            modifier = targetModifier,
        )
        SettingTarget.COMPACT_GRID -> GridSizeSection(
            stringResource(item.titleResource),
            GridSetting(null, state.compactTimelineGridColumns.columns, state.expandedTimelineGridColumns.columns),
            enabled, callbacks.onSetGrid, position, targetModifier,
        )
        SettingTarget.ALBUMS_GRID -> GridSizeSection(
            stringResource(item.titleResource),
            GridSetting(MediaGridSurface.ALBUMS, state.albumsGridDensity.columns, state.expandedAlbumsGridDensity.columns,
                state.albumsLayout),
            enabled, callbacks.onSetGrid, position, targetModifier,
        )
        SettingTarget.ALBUM_CONTENT_GRID -> GridSizeSection(
            stringResource(item.titleResource),
            GridSetting(MediaGridSurface.ALBUM_CONTENT, state.albumContentGridDensity.columns,
                state.expandedAlbumContentGridDensity.columns),
            enabled, callbacks.onSetGrid, position, targetModifier,
        )
        SettingTarget.FOLDER_MEDIA_GRID -> GridSizeSection(
            stringResource(item.titleResource),
            GridSetting(MediaGridSurface.FOLDER_MEDIA, state.folderMediaGridDensity.columns,
                state.expandedFolderMediaGridDensity.columns),
            enabled, callbacks.onSetGrid, position, targetModifier,
        )
        SettingTarget.EXPANDED_GRID, SettingTarget.ALBUMS_LAYOUT -> Unit
    }
}

@Composable
private fun paletteLabel(palette: AppPalette): String = stringResource(
    when (palette) {
        AppPalette.DYNAMIC -> R.string.settings_dynamic
        AppPalette.VIOLET -> R.string.settings_palette_violet
        AppPalette.INDIGO -> R.string.settings_palette_indigo
        AppPalette.BLUE -> R.string.settings_palette_blue
        AppPalette.OCEAN -> R.string.settings_palette_ocean
        AppPalette.TEAL -> R.string.settings_palette_teal
        AppPalette.FOREST -> R.string.settings_palette_forest
        AppPalette.LIME -> R.string.settings_palette_lime
        AppPalette.AMBER -> R.string.settings_palette_amber
        AppPalette.ORANGE -> R.string.settings_palette_orange
        AppPalette.RED -> R.string.settings_palette_red
        AppPalette.ROSE -> R.string.settings_palette_rose
    },
)

private const val PREVIEW_MIN_SCREEN_HEIGHT_DP = 560
