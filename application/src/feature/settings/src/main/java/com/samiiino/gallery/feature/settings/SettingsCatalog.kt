package com.samiiino.gallery.feature.settings

import androidx.annotation.StringRes
import com.samiiino.gallery.domain.media.searchFold
import com.samiiino.gallery.domain.navigation.SettingTarget
import com.samiiino.gallery.domain.navigation.SettingsPage

internal data class SettingsCatalogSection(
    val destination: SettingsHubDestination,
    @param:StringRes val titleResource: Int,
    @param:StringRes val summaryResource: Int,
    @param:StringRes val keywordsResource: Int? = null,
    val items: List<SettingCatalogItem> = emptyList(),
    val onLanding: Boolean = true,
)

internal data class SettingCatalogItem(
    val target: SettingTarget,
    @param:StringRes val titleResource: Int,
    @param:StringRes val summaryResource: Int,
    @param:StringRes val keywordsResource: Int,
)

internal data class SettingsLandingItem(
    val destination: SettingsHubDestination,
    @param:StringRes val titleResource: Int,
    @param:StringRes val summaryResource: Int,
)

internal data class SettingsSearchItem(
    val destination: SettingsHubDestination,
    @param:StringRes val titleResource: Int,
    @param:StringRes val summaryResource: Int,
    @param:StringRes val categoryTitleResource: Int,
    @param:StringRes val keywordsResource: Int,
)

internal data class ResolvedSettingsSearchItem(
    val item: SettingsSearchItem,
    val title: String,
    val summary: String,
    val categoryTitle: String,
    val keywords: String,
)

internal object SettingsCatalog {
    private val settings = listOf(
        SettingCatalogItem(
            target = SettingTarget.APP_LANGUAGE,
            titleResource = R.string.settings_language,
            summaryResource = R.string.settings_language_summary,
            keywordsResource = R.string.settings_keywords_language,
        ),
        SettingCatalogItem(
            target = SettingTarget.CONFIRM_TRASH,
            titleResource = R.string.settings_confirm_trash,
            summaryResource = R.string.settings_confirm_trash_summary,
            keywordsResource = R.string.settings_keywords_confirm_trash,
        ),
        SettingCatalogItem(
            target = SettingTarget.DELETE_MODE,
            titleResource = R.string.settings_delete_mode,
            summaryResource = R.string.settings_delete_mode_summary,
            keywordsResource = R.string.settings_keywords_confirm_trash,
        ),
        SettingCatalogItem(
            target = SettingTarget.DELETE_WAIT,
            titleResource = R.string.settings_delete_wait,
            summaryResource = R.string.settings_delete_wait_summary,
            keywordsResource = R.string.settings_keywords_confirm_trash,
        ),
        SettingCatalogItem(
            target = SettingTarget.DESIGN_BACKUP,
            titleResource = R.string.settings_design_backup,
            summaryResource = R.string.settings_design_backup_summary,
            keywordsResource = R.string.settings_keywords_theme,
        ),
        SettingCatalogItem(
            target = SettingTarget.THEME,
            titleResource = R.string.settings_theme,
            summaryResource = R.string.settings_theme_summary,
            keywordsResource = R.string.settings_keywords_theme,
        ),
        SettingCatalogItem(
            target = SettingTarget.COLOR_PALETTE,
            titleResource = R.string.settings_palette,
            summaryResource = R.string.settings_palette_summary,
            keywordsResource = R.string.settings_keywords_palette,
        ),
        SettingCatalogItem(
            target = SettingTarget.ACCENT_COLOR,
            titleResource = R.string.settings_accent,
            summaryResource = R.string.settings_accent_summary,
            keywordsResource = R.string.settings_keywords_palette,
        ),
        SettingCatalogItem(
            target = SettingTarget.TAB_ORDER,
            titleResource = R.string.settings_tabs,
            summaryResource = R.string.settings_tabs_summary,
            keywordsResource = R.string.settings_keywords_theme,
        ),
        SettingCatalogItem(
            target = SettingTarget.SELECTION_BUTTONS,
            titleResource = R.string.settings_selection_buttons,
            summaryResource = R.string.settings_selection_buttons_summary,
            keywordsResource = R.string.settings_keywords_theme,
        ),
        SettingCatalogItem(
            target = SettingTarget.PHOTO_DOUBLE_TAP,
            titleResource = R.string.settings_photo_double_tap,
            summaryResource = R.string.settings_photo_double_tap_summary,
            keywordsResource = R.string.settings_keywords_theme,
        ),
        SettingCatalogItem(
            target = SettingTarget.PHOTO_SWIPE_UP,
            titleResource = R.string.settings_photo_swipe_up,
            summaryResource = R.string.settings_photo_swipe_up_summary,
            keywordsResource = R.string.settings_keywords_theme,
        ),
        SettingCatalogItem(
            target = SettingTarget.PHOTO_SWIPE_DOWN,
            titleResource = R.string.settings_photo_swipe_down,
            summaryResource = R.string.settings_photo_swipe_down_summary,
            keywordsResource = R.string.settings_keywords_theme,
        ),
        SettingCatalogItem(
            target = SettingTarget.SLIDESHOW_TIME,
            titleResource = R.string.settings_slideshow_time,
            summaryResource = R.string.settings_slideshow_time_summary,
            keywordsResource = R.string.settings_keywords_theme,
        ),
        SettingCatalogItem(
            target = SettingTarget.SLIDESHOW_TRANSITION,
            titleResource = R.string.settings_slideshow_transition,
            summaryResource = R.string.settings_slideshow_transition_summary,
            keywordsResource = R.string.settings_keywords_theme,
        ),
        SettingCatalogItem(
            target = SettingTarget.DAY_STYLE,
            titleResource = R.string.settings_day_style,
            summaryResource = R.string.settings_day_style_summary,
            keywordsResource = R.string.settings_keywords_theme,
        ),
        SettingCatalogItem(
            target = SettingTarget.VIDEO_LEFT_SWIPE,
            titleResource = R.string.settings_video_left_swipe,
            summaryResource = R.string.settings_video_left_swipe_summary,
            keywordsResource = R.string.settings_keywords_theme,
        ),
        SettingCatalogItem(
            target = SettingTarget.VIDEO_RIGHT_SWIPE,
            titleResource = R.string.settings_video_right_swipe,
            summaryResource = R.string.settings_video_right_swipe_summary,
            keywordsResource = R.string.settings_keywords_theme,
        ),
        SettingCatalogItem(
            target = SettingTarget.VIDEO_LEFT_TAP,
            titleResource = R.string.settings_video_left_tap,
            summaryResource = R.string.settings_video_left_tap_summary,
            keywordsResource = R.string.settings_keywords_theme,
        ),
        SettingCatalogItem(
            target = SettingTarget.VIDEO_MIDDLE_TAP,
            titleResource = R.string.settings_video_middle_tap,
            summaryResource = R.string.settings_video_middle_tap_summary,
            keywordsResource = R.string.settings_keywords_theme,
        ),
        SettingCatalogItem(
            target = SettingTarget.VIDEO_RIGHT_TAP,
            titleResource = R.string.settings_video_right_tap,
            summaryResource = R.string.settings_video_right_tap_summary,
            keywordsResource = R.string.settings_keywords_theme,
        ),
        SettingCatalogItem(
            target = SettingTarget.VIEWER_MENU,
            titleResource = R.string.settings_viewer_menu,
            summaryResource = R.string.settings_viewer_menu_summary,
            keywordsResource = R.string.settings_keywords_theme,
        ),
        SettingCatalogItem(
            target = SettingTarget.SAVED_THEMES,
            titleResource = R.string.settings_saved_themes,
            summaryResource = R.string.settings_saved_themes_summary,
            keywordsResource = R.string.settings_keywords_theme,
        ),
        SettingCatalogItem(
            target = SettingTarget.VIBRATION_STRENGTH,
            titleResource = R.string.settings_vibration_strength,
            summaryResource = R.string.settings_vibration_strength_summary,
            keywordsResource = R.string.settings_keywords_theme,
        ),
        SettingCatalogItem(
            target = SettingTarget.PRIVACY_EXTRAS,
            titleResource = R.string.settings_privacy_extras,
            summaryResource = R.string.settings_privacy_extras_summary,
            keywordsResource = R.string.settings_keywords_theme,
        ),
        SettingCatalogItem(
            target = SettingTarget.SLIDESHOW_MUSIC,
            titleResource = R.string.settings_slideshow_music,
            summaryResource = R.string.settings_slideshow_music_summary,
            keywordsResource = R.string.settings_keywords_theme,
        ),
        SettingCatalogItem(
            target = SettingTarget.STORAGE_CLEANER,
            titleResource = R.string.settings_cleaner,
            summaryResource = R.string.settings_cleaner_summary,
            keywordsResource = R.string.settings_keywords_confirm_trash,
        ),
        SettingCatalogItem(
            target = SettingTarget.APP_ICON,
            titleResource = R.string.settings_app_icon,
            summaryResource = R.string.settings_app_icon_summary,
            keywordsResource = R.string.settings_keywords_theme,
        ),
        SettingCatalogItem(
            target = SettingTarget.NAVIGATION_ANIMATIONS,
            titleResource = R.string.settings_navigation_animations,
            summaryResource = R.string.settings_navigation_animations_summary,
            keywordsResource = R.string.settings_keywords_navigation_animations,
        ),
        SettingCatalogItem(
            target = SettingTarget.COMPACT_GRID,
            titleResource = R.string.settings_grid_timeline,
            summaryResource = R.string.settings_grid_summary,
            keywordsResource = R.string.settings_keywords_grid,
        ),
        SettingCatalogItem(
            target = SettingTarget.ALBUM_CONTENT_GRID,
            titleResource = R.string.settings_grid_album_photos,
            summaryResource = R.string.settings_grid_summary,
            keywordsResource = R.string.settings_keywords_grid,
        ),
        SettingCatalogItem(
            target = SettingTarget.FOLDER_MEDIA_GRID,
            titleResource = R.string.settings_grid_folder_photos,
            summaryResource = R.string.settings_grid_summary,
            keywordsResource = R.string.settings_keywords_grid,
        ),
        SettingCatalogItem(
            target = SettingTarget.ASK_HOW_TO_SHARE,
            titleResource = R.string.settings_ask_share,
            summaryResource = R.string.settings_ask_share_summary,
            keywordsResource = R.string.settings_keywords_ask_share,
        ),
        SettingCatalogItem(
            target = SettingTarget.CLEAN_SHARED_VIDEOS,
            titleResource = R.string.settings_clean_videos,
            summaryResource = R.string.settings_clean_videos_summary,
            keywordsResource = R.string.settings_keywords_clean_videos,
        ),
        SettingCatalogItem(
            target = SettingTarget.START_PAGE,
            titleResource = R.string.settings_start_page,
            summaryResource = R.string.settings_start_page_summary,
            keywordsResource = R.string.settings_keywords_browsing_extras,
        ),
        SettingCatalogItem(
            target = SettingTarget.ROOT_SWIPE,
            titleResource = R.string.settings_root_swipe,
            summaryResource = R.string.settings_root_swipe_summary,
            keywordsResource = R.string.settings_keywords_browsing_extras,
        ),
        SettingCatalogItem(
            target = SettingTarget.PINNED_MARKER,
            titleResource = R.string.settings_pinned_marker,
            summaryResource = R.string.settings_pinned_marker_summary,
            keywordsResource = R.string.settings_keywords_pinned_marker,
        ),
        SettingCatalogItem(
            target = SettingTarget.ALBUMS_GRID,
            titleResource = R.string.settings_grid_albums,
            summaryResource = R.string.settings_grid_albums_summary,
            keywordsResource = R.string.settings_keywords_grid,
        ),
        SettingCatalogItem(
            target = SettingTarget.GRID_SPACING,
            titleResource = R.string.settings_grid_spacing,
            summaryResource = R.string.settings_grid_spacing_summary,
            keywordsResource = R.string.settings_keywords_grid,
        ),
        SettingCatalogItem(
            target = SettingTarget.TILE_CORNERS,
            titleResource = R.string.settings_tile_corners,
            summaryResource = R.string.settings_tile_corners_summary,
            keywordsResource = R.string.settings_keywords_grid,
        ),
        SettingCatalogItem(
            target = SettingTarget.DAY_GROUP_CORNERS,
            titleResource = R.string.settings_day_group_corners,
            summaryResource = R.string.settings_day_group_corners_summary,
            keywordsResource = R.string.settings_keywords_grid,
        ),
        SettingCatalogItem(
            target = SettingTarget.DRAG_SELECT,
            titleResource = R.string.settings_drag_select,
            summaryResource = R.string.settings_drag_select_summary,
            keywordsResource = R.string.settings_keywords_grid,
        ),
        SettingCatalogItem(
            target = SettingTarget.SELECTION_STYLE,
            titleResource = R.string.settings_selection_style,
            summaryResource = R.string.settings_selection_style_summary,
            keywordsResource = R.string.settings_keywords_grid,
        ),
        SettingCatalogItem(
            target = SettingTarget.COLOR_STYLE,
            titleResource = R.string.settings_color_style,
            summaryResource = R.string.settings_color_style_summary,
            keywordsResource = R.string.settings_keywords_grid,
        ),
        SettingCatalogItem(
            target = SettingTarget.APP_FONT,
            titleResource = R.string.settings_app_font,
            summaryResource = R.string.settings_app_font_summary,
            keywordsResource = R.string.settings_keywords_grid,
        ),
        SettingCatalogItem(
            target = SettingTarget.TEXT_SIZE,
            titleResource = R.string.settings_text_size,
            summaryResource = R.string.settings_text_size_summary,
            keywordsResource = R.string.settings_keywords_grid,
        ),
        SettingCatalogItem(
            target = SettingTarget.APP_CORNERS,
            titleResource = R.string.settings_app_corners,
            summaryResource = R.string.settings_app_corners_summary,
            keywordsResource = R.string.settings_keywords_grid,
        ),
        SettingCatalogItem(
            target = SettingTarget.NAV_LABELS,
            titleResource = R.string.settings_nav_labels,
            summaryResource = R.string.settings_nav_labels_summary,
            keywordsResource = R.string.settings_keywords_grid,
        ),
        SettingCatalogItem(
            target = SettingTarget.DAY_HEADER_SIZE,
            titleResource = R.string.settings_day_header_size,
            summaryResource = R.string.settings_day_header_size_summary,
            keywordsResource = R.string.settings_keywords_grid,
        ),
        SettingCatalogItem(
            target = SettingTarget.FILE_NAMES,
            titleResource = R.string.settings_file_names,
            summaryResource = R.string.settings_file_names_summary,
            keywordsResource = R.string.settings_keywords_grid,
        ),
        SettingCatalogItem(
            target = SettingTarget.SELECTION_HAPTICS,
            titleResource = R.string.settings_selection_haptics,
            summaryResource = R.string.settings_selection_haptics_summary,
            keywordsResource = R.string.settings_keywords_grid,
        ),
        SettingCatalogItem(
            target = SettingTarget.DRAG_SCROLL_SPEED,
            titleResource = R.string.settings_drag_scroll_speed,
            summaryResource = R.string.settings_drag_scroll_speed_summary,
            keywordsResource = R.string.settings_keywords_grid,
        ),
        SettingCatalogItem(
            target = SettingTarget.DATE_ALIGNMENT,
            titleResource = R.string.settings_date_alignment,
            summaryResource = R.string.settings_date_alignment_summary,
            keywordsResource = R.string.settings_keywords_grid,
        ),
        SettingCatalogItem(
            target = SettingTarget.CHECK_POSITION,
            titleResource = R.string.settings_check_position,
            summaryResource = R.string.settings_check_position_summary,
            keywordsResource = R.string.settings_keywords_grid,
        ),
        SettingCatalogItem(
            target = SettingTarget.DAY_GROUP_RADIUS,
            titleResource = R.string.settings_day_group_radius,
            summaryResource = R.string.settings_day_group_radius_summary,
            keywordsResource = R.string.settings_keywords_grid,
        ),
        SettingCatalogItem(
            target = SettingTarget.TAB_SHAPE,
            titleResource = R.string.settings_tab_shape,
            summaryResource = R.string.settings_tab_shape_summary,
            keywordsResource = R.string.settings_keywords_grid,
        ),
        SettingCatalogItem(
            target = SettingTarget.TILE_BORDER,
            titleResource = R.string.settings_tile_border,
            summaryResource = R.string.settings_tile_border_summary,
            keywordsResource = R.string.settings_keywords_grid,
        ),
        SettingCatalogItem(
            target = SettingTarget.MEDIA_BADGES,
            titleResource = R.string.settings_media_badges,
            summaryResource = R.string.settings_media_badges_summary,
            keywordsResource = R.string.settings_keywords_browsing_extras,
        ),
        SettingCatalogItem(
            target = SettingTarget.LAST_VIEWED_LABEL,
            titleResource = R.string.settings_last_viewed_label,
            summaryResource = R.string.settings_last_viewed_label_summary,
            keywordsResource = R.string.settings_keywords_browsing_extras,
        ),
        SettingCatalogItem(
            target = SettingTarget.ALBUM_JUMP_BACK,
            titleResource = R.string.settings_album_jump_back,
            summaryResource = R.string.settings_album_jump_back_summary,
            keywordsResource = R.string.settings_keywords_browsing_extras,
        ),
        SettingCatalogItem(
            target = SettingTarget.VIDEO_START,
            titleResource = R.string.settings_video_start,
            summaryResource = R.string.settings_video_start_summary,
            keywordsResource = R.string.settings_keywords_video,
        ),
        SettingCatalogItem(
            target = SettingTarget.VIDEO_RESUME,
            titleResource = R.string.settings_video_resume,
            summaryResource = R.string.settings_video_resume_summary,
            keywordsResource = R.string.settings_keywords_video,
        ),
        SettingCatalogItem(
            target = SettingTarget.SEEK_STEP,
            titleResource = R.string.settings_seek_step,
            summaryResource = R.string.settings_seek_step_summary,
            keywordsResource = R.string.settings_keywords_video,
        ),
        SettingCatalogItem(
            target = SettingTarget.VIDEO_KEEP_SCREEN_ON,
            titleResource = R.string.settings_video_keep_screen_on,
            summaryResource = R.string.settings_video_keep_screen_on_summary,
            keywordsResource = R.string.settings_keywords_video,
        ),
        SettingCatalogItem(
            target = SettingTarget.ANIMATED_AUTOPLAY,
            titleResource = R.string.settings_animated_autoplay,
            summaryResource = R.string.settings_animated_autoplay_summary,
            keywordsResource = R.string.settings_keywords_viewer,
        ),
        SettingCatalogItem(
            target = SettingTarget.DOUBLE_TAP_ZOOM,
            titleResource = R.string.settings_double_tap_zoom,
            summaryResource = R.string.settings_double_tap_zoom_summary,
            keywordsResource = R.string.settings_keywords_viewer,
        ),
        SettingCatalogItem(
            target = SettingTarget.VIEWER_SYSTEM_BARS,
            titleResource = R.string.settings_viewer_system_bars,
            summaryResource = R.string.settings_viewer_system_bars_summary,
            keywordsResource = R.string.settings_keywords_viewer,
        ),
        SettingCatalogItem(
            target = SettingTarget.MEMORY_PHOTO_TIME,
            titleResource = R.string.settings_memory_photo_time,
            summaryResource = R.string.settings_memory_photo_time_summary,
            keywordsResource = R.string.settings_keywords_memories,
        ),
        SettingCatalogItem(
            target = SettingTarget.MEMORY_VIDEOS_MUTED,
            titleResource = R.string.settings_memory_videos_muted,
            summaryResource = R.string.settings_memory_videos_muted_summary,
            keywordsResource = R.string.settings_keywords_memories,
        ),
        SettingCatalogItem(
            target = SettingTarget.APP_LOCK,
            titleResource = R.string.settings_app_lock,
            summaryResource = R.string.settings_app_lock_summary,
            keywordsResource = R.string.settings_keywords_security,
        ),
        SettingCatalogItem(
            target = SettingTarget.LOCK_HIDE_PREVIEW,
            titleResource = R.string.settings_lock_hide_preview,
            summaryResource = R.string.settings_lock_hide_preview_summary,
            keywordsResource = R.string.settings_keywords_security,
        ),
        SettingCatalogItem(
            target = SettingTarget.BLOCK_SCREENSHOTS,
            titleResource = R.string.settings_block_screenshots,
            summaryResource = R.string.settings_block_screenshots_summary,
            keywordsResource = R.string.settings_keywords_security,
        ),
        SettingCatalogItem(
            target = SettingTarget.PERFORMANCE_MODE,
            titleResource = R.string.settings_performance_mode,
            summaryResource = R.string.settings_performance_mode_summary,
            keywordsResource = R.string.settings_keywords_performance,
        ),
        SettingCatalogItem(
            target = SettingTarget.TRANSITION_STYLE,
            titleResource = R.string.settings_transition_style,
            summaryResource = R.string.settings_transition_style_summary,
            keywordsResource = R.string.settings_keywords_navigation_animations,
        ),
        SettingCatalogItem(
            target = SettingTarget.ANIMATION_SPEED,
            titleResource = R.string.settings_animation_speed,
            summaryResource = R.string.settings_animation_speed_summary,
            keywordsResource = R.string.settings_keywords_navigation_animations,
        ),
        SettingCatalogItem(
            target = SettingTarget.HIGH_REFRESH,
            titleResource = R.string.settings_high_refresh,
            summaryResource = R.string.settings_high_refresh_summary,
            keywordsResource = R.string.settings_keywords_performance,
        ),
        SettingCatalogItem(
            target = SettingTarget.PURE_BLACK,
            titleResource = R.string.settings_pure_black,
            summaryResource = R.string.settings_pure_black_summary,
            keywordsResource = R.string.settings_keywords_theme,
        ),
        SettingCatalogItem(
            target = SettingTarget.VIEWER_MAX_BRIGHTNESS,
            titleResource = R.string.settings_max_brightness,
            summaryResource = R.string.settings_max_brightness_summary,
            keywordsResource = R.string.settings_keywords_viewer,
        ),
        SettingCatalogItem(
            target = SettingTarget.VIEWER_KEEP_AWAKE,
            titleResource = R.string.settings_keep_awake,
            summaryResource = R.string.settings_keep_awake_summary,
            keywordsResource = R.string.settings_keywords_viewer,
        ),
        SettingCatalogItem(
            target = SettingTarget.VIDEO_GESTURE_BRIGHTNESS,
            titleResource = R.string.settings_video_gesture_brightness,
            summaryResource = R.string.settings_video_gesture_brightness_summary,
            keywordsResource = R.string.settings_keywords_video,
        ),
        SettingCatalogItem(
            target = SettingTarget.VIDEO_GESTURE_VOLUME,
            titleResource = R.string.settings_video_gesture_volume,
            summaryResource = R.string.settings_video_gesture_volume_summary,
            keywordsResource = R.string.settings_keywords_video,
        ),
        SettingCatalogItem(
            target = SettingTarget.VIDEO_DOUBLE_TAP_SEEK,
            titleResource = R.string.settings_video_double_tap_seek,
            summaryResource = R.string.settings_video_double_tap_seek_summary,
            keywordsResource = R.string.settings_keywords_video,
        ),
        SettingCatalogItem(
            target = SettingTarget.VIDEO_SWIPE_SEEK,
            titleResource = R.string.settings_video_swipe_seek,
            summaryResource = R.string.settings_video_swipe_seek_summary,
            keywordsResource = R.string.settings_keywords_video,
        ),
        SettingCatalogItem(
            target = SettingTarget.VIDEO_HOLD_SPEED,
            titleResource = R.string.settings_video_hold_speed,
            summaryResource = R.string.settings_video_hold_speed_summary,
            keywordsResource = R.string.settings_keywords_video,
        ),
        SettingCatalogItem(
            target = SettingTarget.VIDEO_LOOP,
            titleResource = R.string.settings_video_loop,
            summaryResource = R.string.settings_video_loop_summary,
            keywordsResource = R.string.settings_keywords_video,
        ),
        SettingCatalogItem(
            target = SettingTarget.VIDEO_SPEED,
            titleResource = R.string.settings_video_speed,
            summaryResource = R.string.settings_video_speed_summary,
            keywordsResource = R.string.settings_keywords_video,
        ),
        SettingCatalogItem(
            target = SettingTarget.VIDEO_HOLD_RATE,
            titleResource = R.string.settings_video_hold_rate,
            summaryResource = R.string.settings_video_hold_rate_summary,
            keywordsResource = R.string.settings_keywords_video,
        ),
        SettingCatalogItem(
            target = SettingTarget.VIDEO_PICTURE,
            titleResource = R.string.settings_video_picture,
            summaryResource = R.string.settings_video_picture_summary,
            keywordsResource = R.string.settings_keywords_video,
        ),
        SettingCatalogItem(
            target = SettingTarget.VIDEO_CONTROLS_TIMEOUT,
            titleResource = R.string.settings_video_controls_timeout,
            summaryResource = R.string.settings_video_controls_timeout_summary,
            keywordsResource = R.string.settings_keywords_video,
        ),
        SettingCatalogItem(
            target = SettingTarget.VIDEO_GESTURE_SENSITIVITY,
            titleResource = R.string.settings_video_gesture_sensitivity,
            summaryResource = R.string.settings_video_gesture_sensitivity_summary,
            keywordsResource = R.string.settings_keywords_video,
        ),
        SettingCatalogItem(
            target = SettingTarget.VIDEO_SKIP_BUTTONS,
            titleResource = R.string.settings_video_skip_buttons,
            summaryResource = R.string.settings_video_skip_buttons_summary,
            keywordsResource = R.string.settings_keywords_video,
        ),
        SettingCatalogItem(
            target = SettingTarget.VIDEO_REMAINING_TIME,
            titleResource = R.string.settings_video_remaining_time,
            summaryResource = R.string.settings_video_remaining_time_summary,
            keywordsResource = R.string.settings_keywords_video,
        ),
        SettingCatalogItem(
            target = SettingTarget.VIDEO_AUTO_ROTATE,
            titleResource = R.string.settings_video_auto_rotate,
            summaryResource = R.string.settings_video_auto_rotate_summary,
            keywordsResource = R.string.settings_keywords_video,
        ),
    )

    private val pageOrder = mapOf(
        SettingsPage.GENERAL to listOf(
            SettingTarget.STORAGE_CLEANER,SettingTarget.APP_LANGUAGE, SettingTarget.CONFIRM_TRASH, SettingTarget.DELETE_MODE,
            SettingTarget.DELETE_WAIT, SettingTarget.PERFORMANCE_MODE),
        SettingsPage.SECURITY to listOf(
            SettingTarget.APP_LOCK,
            SettingTarget.PRIVACY_EXTRAS,
            SettingTarget.LOCK_HIDE_PREVIEW,
            SettingTarget.BLOCK_SCREENSHOTS,
        ),
        SettingsPage.APPEARANCE to listOf(
            SettingTarget.THEME,
            SettingTarget.COLOR_PALETTE,
            SettingTarget.ACCENT_COLOR,
            SettingTarget.APP_ICON,
            SettingTarget.PURE_BLACK,
            SettingTarget.NAVIGATION_ANIMATIONS,
            SettingTarget.TRANSITION_STYLE,
            SettingTarget.ANIMATION_SPEED,
            SettingTarget.HIGH_REFRESH,
            SettingTarget.COLOR_STYLE,
            SettingTarget.APP_FONT,
            SettingTarget.TEXT_SIZE,
            SettingTarget.APP_CORNERS,
            SettingTarget.NAV_LABELS,
            SettingTarget.TAB_SHAPE,
            SettingTarget.TAB_ORDER,
            SettingTarget.DESIGN_BACKUP,
            SettingTarget.SAVED_THEMES,
            SettingTarget.VIBRATION_STRENGTH,
        ),
        SettingsPage.BROWSING to listOf(
            SettingTarget.START_PAGE,
            SettingTarget.ROOT_SWIPE,
            SettingTarget.COMPACT_GRID,
            SettingTarget.ALBUMS_GRID,
            SettingTarget.ALBUM_CONTENT_GRID,
            SettingTarget.FOLDER_MEDIA_GRID,
            SettingTarget.PINNED_MARKER,
            SettingTarget.ALBUM_JUMP_BACK,
            SettingTarget.MEDIA_BADGES,
            SettingTarget.LAST_VIEWED_LABEL,
            SettingTarget.GRID_SPACING,
            SettingTarget.TILE_CORNERS,
            SettingTarget.DAY_GROUP_CORNERS,
            SettingTarget.DRAG_SELECT,
            SettingTarget.SELECTION_STYLE,
            SettingTarget.SELECTION_BUTTONS,
            SettingTarget.DAY_STYLE,
            SettingTarget.DAY_HEADER_SIZE,
            SettingTarget.FILE_NAMES,
            SettingTarget.SELECTION_HAPTICS,
            SettingTarget.DRAG_SCROLL_SPEED,
            SettingTarget.DATE_ALIGNMENT,
            SettingTarget.CHECK_POSITION,
            SettingTarget.DAY_GROUP_RADIUS,
            SettingTarget.TILE_BORDER,
        ),
        SettingsPage.VIEWER to listOf(
            SettingTarget.VIDEO_START,
            SettingTarget.VIDEO_RESUME,
            SettingTarget.SEEK_STEP,
            SettingTarget.VIDEO_KEEP_SCREEN_ON,
            SettingTarget.DOUBLE_TAP_ZOOM,
            SettingTarget.ANIMATED_AUTOPLAY,
            SettingTarget.VIEWER_SYSTEM_BARS,
            SettingTarget.VIEWER_MAX_BRIGHTNESS,
            SettingTarget.VIEWER_KEEP_AWAKE,
            SettingTarget.VIDEO_GESTURE_BRIGHTNESS,
            SettingTarget.VIDEO_GESTURE_VOLUME,
            SettingTarget.VIDEO_DOUBLE_TAP_SEEK,
            SettingTarget.VIDEO_SWIPE_SEEK,
            SettingTarget.VIDEO_HOLD_SPEED,
            SettingTarget.VIDEO_LOOP,
            SettingTarget.VIDEO_SPEED,
            SettingTarget.VIDEO_HOLD_RATE,
            SettingTarget.VIDEO_PICTURE,
            SettingTarget.VIDEO_CONTROLS_TIMEOUT,
            SettingTarget.VIDEO_GESTURE_SENSITIVITY,
            SettingTarget.VIDEO_SKIP_BUTTONS,
            SettingTarget.VIDEO_REMAINING_TIME,
            SettingTarget.VIDEO_AUTO_ROTATE,
            SettingTarget.VIDEO_LEFT_SWIPE,
            SettingTarget.VIDEO_RIGHT_SWIPE,
            SettingTarget.VIDEO_LEFT_TAP,
            SettingTarget.VIDEO_MIDDLE_TAP,
            SettingTarget.VIDEO_RIGHT_TAP,
            SettingTarget.VIEWER_MENU,
            SettingTarget.SLIDESHOW_MUSIC,
            SettingTarget.PHOTO_DOUBLE_TAP,
            SettingTarget.PHOTO_SWIPE_UP,
            SettingTarget.PHOTO_SWIPE_DOWN,
            SettingTarget.SLIDESHOW_TIME,
            SettingTarget.SLIDESHOW_TRANSITION,
            SettingTarget.MEMORY_PHOTO_TIME,
            SettingTarget.MEMORY_VIDEOS_MUTED,
        ),
        SettingsPage.SHARING to listOf(SettingTarget.ASK_HOW_TO_SHARE, SettingTarget.CLEAN_SHARED_VIDEOS),
    )

    private fun pageSection(
        page: SettingsPage,
        @StringRes titleResource: Int,
        @StringRes summaryResource: Int,
    ) = SettingsCatalogSection(
        destination = SettingsHubDestination.Page(page),
        titleResource = titleResource,
        summaryResource = summaryResource,
        items = pageOrder.getValue(page).map { target -> settings.first { it.target == target } },
    )

    val sections = listOf(
        pageSection(SettingsPage.GENERAL, R.string.settings_general, R.string.settings_general_summary),
        pageSection(SettingsPage.SECURITY, R.string.settings_security, R.string.settings_security_summary),
        pageSection(SettingsPage.APPEARANCE, R.string.settings_appearance, R.string.settings_appearance_summary),
        pageSection(SettingsPage.BROWSING, R.string.settings_browsing, R.string.settings_browsing_summary),
        pageSection(SettingsPage.VIEWER, R.string.settings_viewer, R.string.settings_viewer_summary),
        pageSection(SettingsPage.SHARING, R.string.settings_sharing, R.string.settings_sharing_summary),
        SettingsCatalogSection(
            destination = SettingsHubDestination.About,
            titleResource = R.string.settings_about,
            summaryResource = R.string.settings_about_summary,
            keywordsResource = R.string.settings_keywords_about,
        ),
        SettingsCatalogSection(
            destination = SettingsHubDestination.Diagnostics,
            titleResource = R.string.settings_diagnostics,
            summaryResource = R.string.settings_diagnostics_summary,
            keywordsResource = R.string.settings_keywords_diagnostics,
            onLanding = false,
        ),
    )

    fun page(page: SettingsPage): SettingsCatalogSection =
        sections.first { (it.destination as? SettingsHubDestination.Page)?.page == page }

    val landingItems = sections.filter(SettingsCatalogSection::onLanding).map { section ->
        SettingsLandingItem(
            destination = section.destination,
            titleResource = section.titleResource,
            summaryResource = section.summaryResource,
        )
    }

    val searchItems = sections.flatMap { section ->
        val destination = section.destination
        if (destination is SettingsHubDestination.Page) {
            section.items.map { item ->
                SettingsSearchItem(
                    destination = SettingsHubDestination.Page(destination.page, item.target),
                    titleResource = item.titleResource,
                    summaryResource = item.summaryResource,
                    categoryTitleResource = section.titleResource,
                    keywordsResource = item.keywordsResource,
                )
            }
        } else {
            listOf(
                SettingsSearchItem(
                    destination = destination,
                    titleResource = section.titleResource,
                    summaryResource = section.summaryResource,
                    categoryTitleResource = section.titleResource,
                    keywordsResource = requireNotNull(section.keywordsResource),
                ),
            )
        }
    }
}

internal fun filterSettingsCatalog(
    query: String,
    items: List<ResolvedSettingsSearchItem>,
): List<ResolvedSettingsSearchItem> {
    val terms = searchFold(query.trim())
        .split(Regex("\\s+"))
        .filter(String::isNotEmpty)
    if (terms.isEmpty()) return emptyList()
    return items.filter { item ->
        val searchable = searchFold(
            listOf(
                item.title,
                item.summary,
                item.categoryTitle,
                item.keywords,
            ).joinToString(separator = " "),
        )
        terms.all(searchable::contains)
    }
}

internal val SettingTarget.row: SettingTarget
    get() = when (this) {
        SettingTarget.EXPANDED_GRID -> SettingTarget.COMPACT_GRID
        SettingTarget.ALBUMS_LAYOUT -> SettingTarget.ALBUMS_GRID
        else -> this
    }
