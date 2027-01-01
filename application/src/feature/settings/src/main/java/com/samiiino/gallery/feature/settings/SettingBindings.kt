package com.samiiino.gallery.feature.settings

import com.samiiino.gallery.preferences.TabShape
import com.samiiino.gallery.preferences.DayRadius
import com.samiiino.gallery.preferences.CheckPosition
import com.samiiino.gallery.preferences.DateAlignment
import com.samiiino.gallery.preferences.DragScrollSpeed
import com.samiiino.gallery.preferences.DayHeaderSize
import com.samiiino.gallery.preferences.ColorStyle
import com.samiiino.gallery.preferences.CornerStyle
import com.samiiino.gallery.preferences.TextSize
import com.samiiino.gallery.preferences.AppFont
import com.samiiino.gallery.preferences.SelectionStyle
import com.samiiino.gallery.preferences.TileCorners
import com.samiiino.gallery.preferences.GridSpacing
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.samiiino.gallery.domain.navigation.SettingTarget
import com.samiiino.gallery.preferences.AnimationSpeed
import com.samiiino.gallery.preferences.AppChoice
import com.samiiino.gallery.preferences.AppLockTimeout
import com.samiiino.gallery.preferences.PerformanceMode
import com.samiiino.gallery.preferences.TransitionStyle
import com.samiiino.gallery.preferences.AppToggle
import com.samiiino.gallery.preferences.DayStyle
import com.samiiino.gallery.preferences.HapticStrength
import com.samiiino.gallery.preferences.PhotoTap
import com.samiiino.gallery.preferences.VideoSide
import com.samiiino.gallery.preferences.VideoTapAction
import com.samiiino.gallery.preferences.PhotoSwipe
import com.samiiino.gallery.preferences.SlideTime
import com.samiiino.gallery.preferences.SlideTransition
import com.samiiino.gallery.preferences.DeleteMode
import com.samiiino.gallery.preferences.DoubleTapZoom
import com.samiiino.gallery.preferences.MemoryPhotoTime
import com.samiiino.gallery.preferences.PinnedMarker
import com.samiiino.gallery.preferences.SeekStep
import com.samiiino.gallery.preferences.GestureSensitivity
import com.samiiino.gallery.preferences.ControlsTimeout
import com.samiiino.gallery.preferences.VideoPicture
import com.samiiino.gallery.preferences.HoldRate
import com.samiiino.gallery.preferences.PlaybackRate
import com.samiiino.gallery.preferences.StartPage
import com.samiiino.gallery.preferences.VideoResume
import com.samiiino.gallery.preferences.VideoStart

internal val SettingTarget.toggle: AppToggle?
    get() = when (this) {
        SettingTarget.DELETE_WAIT -> AppToggle.DELETE_WAIT
        SettingTarget.ROOT_SWIPE -> AppToggle.ROOT_SWIPE
        SettingTarget.MEDIA_BADGES -> AppToggle.MEDIA_BADGES
        SettingTarget.TILE_BORDER -> AppToggle.TILE_BORDER
        SettingTarget.NAV_LABELS -> AppToggle.NAV_LABELS
        SettingTarget.FILE_NAMES -> AppToggle.FILE_NAMES
        SettingTarget.SELECTION_HAPTICS -> AppToggle.SELECTION_HAPTICS
        SettingTarget.DAY_GROUP_CORNERS -> AppToggle.DAY_GROUP_CORNERS
        SettingTarget.DRAG_SELECT -> AppToggle.DRAG_SELECT
        SettingTarget.LAST_VIEWED_LABEL -> AppToggle.LAST_VIEWED_LABEL
        SettingTarget.ALBUM_JUMP_BACK -> AppToggle.ALBUM_JUMP_BACK
        SettingTarget.VIDEO_KEEP_SCREEN_ON -> AppToggle.VIDEO_KEEP_SCREEN_ON
        SettingTarget.ANIMATED_AUTOPLAY -> AppToggle.ANIMATED_AUTOPLAY
        SettingTarget.VIEWER_SYSTEM_BARS -> AppToggle.VIEWER_SYSTEM_BARS
        SettingTarget.MEMORY_VIDEOS_MUTED -> AppToggle.MEMORY_VIDEOS_MUTED
        SettingTarget.DOUBLE_TAP_ZOOM -> AppToggle.DOUBLE_TAP_STEPS
        SettingTarget.LOCK_HIDE_PREVIEW -> AppToggle.LOCK_HIDE_PREVIEW
        SettingTarget.BLOCK_SCREENSHOTS -> AppToggle.BLOCK_SCREENSHOTS
        SettingTarget.PURE_BLACK -> AppToggle.PURE_BLACK
        SettingTarget.HIGH_REFRESH -> AppToggle.HIGH_REFRESH
        SettingTarget.VIEWER_MAX_BRIGHTNESS -> AppToggle.VIEWER_MAX_BRIGHTNESS
        SettingTarget.VIEWER_KEEP_AWAKE -> AppToggle.VIEWER_KEEP_AWAKE
        SettingTarget.VIDEO_GESTURE_BRIGHTNESS -> AppToggle.VIDEO_GESTURE_BRIGHTNESS
        SettingTarget.VIDEO_GESTURE_VOLUME -> AppToggle.VIDEO_GESTURE_VOLUME
        SettingTarget.VIDEO_DOUBLE_TAP_SEEK -> AppToggle.VIDEO_DOUBLE_TAP_SEEK
        SettingTarget.VIDEO_SWIPE_SEEK -> AppToggle.VIDEO_SWIPE_SEEK
        SettingTarget.VIDEO_HOLD_SPEED -> AppToggle.VIDEO_HOLD_SPEED
        SettingTarget.VIDEO_LOOP -> AppToggle.VIDEO_LOOP
        SettingTarget.VIDEO_SKIP_BUTTONS -> AppToggle.VIDEO_SKIP_BUTTONS
        SettingTarget.VIDEO_REMAINING_TIME -> AppToggle.VIDEO_REMAINING_TIME
        SettingTarget.VIDEO_AUTO_ROTATE -> AppToggle.VIDEO_AUTO_ROTATE
        else -> null
    }

internal val SettingTarget.choice: AppChoice?
    get() = when (this) {
        SettingTarget.DELETE_MODE -> AppChoice.DELETE_MODE
        SettingTarget.START_PAGE -> AppChoice.START_PAGE
        SettingTarget.VIDEO_START -> AppChoice.VIDEO_START
        SettingTarget.VIDEO_RESUME -> AppChoice.VIDEO_RESUME
        SettingTarget.SEEK_STEP -> AppChoice.SEEK_STEP
        SettingTarget.DOUBLE_TAP_ZOOM -> AppChoice.DOUBLE_TAP_ZOOM
        SettingTarget.MEMORY_PHOTO_TIME -> AppChoice.MEMORY_PHOTO_TIME
        SettingTarget.PINNED_MARKER -> AppChoice.PINNED_MARKER
        SettingTarget.APP_LOCK -> AppChoice.APP_LOCK
        SettingTarget.TRANSITION_STYLE -> AppChoice.TRANSITION_STYLE
        SettingTarget.ANIMATION_SPEED -> AppChoice.ANIMATION_SPEED
        SettingTarget.PERFORMANCE_MODE -> AppChoice.PERFORMANCE_MODE
        SettingTarget.VIDEO_SPEED -> AppChoice.VIDEO_SPEED
        SettingTarget.VIDEO_HOLD_RATE -> AppChoice.VIDEO_HOLD_RATE
        SettingTarget.VIDEO_PICTURE -> AppChoice.VIDEO_PICTURE
        SettingTarget.VIDEO_CONTROLS_TIMEOUT -> AppChoice.VIDEO_CONTROLS_TIMEOUT
        SettingTarget.VIDEO_GESTURE_SENSITIVITY -> AppChoice.VIDEO_GESTURE_SENSITIVITY
        SettingTarget.GRID_SPACING -> AppChoice.GRID_SPACING
        SettingTarget.TILE_CORNERS -> AppChoice.TILE_CORNERS
        SettingTarget.SELECTION_STYLE -> AppChoice.SELECTION_STYLE
        SettingTarget.DATE_ALIGNMENT -> AppChoice.DATE_ALIGNMENT
        SettingTarget.CHECK_POSITION -> AppChoice.CHECK_POSITION
        SettingTarget.DAY_GROUP_RADIUS -> AppChoice.DAY_GROUP_RADIUS
        SettingTarget.TAB_SHAPE -> AppChoice.TAB_SHAPE
        SettingTarget.APP_FONT -> AppChoice.APP_FONT
        SettingTarget.TEXT_SIZE -> AppChoice.TEXT_SIZE
        SettingTarget.APP_CORNERS -> AppChoice.APP_CORNERS
        SettingTarget.COLOR_STYLE -> AppChoice.COLOR_STYLE
        SettingTarget.DAY_HEADER_SIZE -> AppChoice.DAY_HEADER_SIZE
        SettingTarget.DRAG_SCROLL_SPEED -> AppChoice.DRAG_SCROLL_SPEED
        SettingTarget.PHOTO_DOUBLE_TAP -> AppChoice.PHOTO_DOUBLE_TAP
        SettingTarget.PHOTO_SWIPE_UP -> AppChoice.PHOTO_SWIPE_UP
        SettingTarget.PHOTO_SWIPE_DOWN -> AppChoice.PHOTO_SWIPE_DOWN
        SettingTarget.SLIDESHOW_TIME -> AppChoice.SLIDESHOW_TIME
        SettingTarget.SLIDESHOW_TRANSITION -> AppChoice.SLIDESHOW_TRANSITION
        SettingTarget.DAY_STYLE -> AppChoice.DAY_STYLE
        SettingTarget.VIBRATION_STRENGTH -> AppChoice.VIBRATION_STRENGTH
        SettingTarget.VIDEO_LEFT_SWIPE -> AppChoice.VIDEO_LEFT_SWIPE
        SettingTarget.VIDEO_RIGHT_SWIPE -> AppChoice.VIDEO_RIGHT_SWIPE
        SettingTarget.VIDEO_LEFT_TAP -> AppChoice.VIDEO_LEFT_TAP
        SettingTarget.VIDEO_MIDDLE_TAP -> AppChoice.VIDEO_MIDDLE_TAP
        SettingTarget.VIDEO_RIGHT_TAP -> AppChoice.VIDEO_RIGHT_TAP
        else -> null
    }

@StringRes
internal fun choiceLabel(value: Enum<*>): Int = when (value) {
    TransitionStyle.SLIDE -> R.string.settings_transition_slide
    HapticStrength.SYSTEM -> R.string.settings_haptic_system
    HapticStrength.OFF -> R.string.settings_haptic_off
    HapticStrength.LIGHT -> R.string.settings_haptic_light
    HapticStrength.MEDIUM -> R.string.settings_haptic_medium
    HapticStrength.STRONG -> R.string.settings_haptic_strong
    DayStyle.SMART -> R.string.settings_day_smart
    DayStyle.DATE -> R.string.settings_day_date
    DayStyle.WEEKDAY -> R.string.settings_day_weekday
    VideoSide.BRIGHTNESS -> R.string.settings_side_brightness
    VideoSide.VOLUME -> R.string.settings_side_volume
    VideoSide.NOTHING -> R.string.settings_action_nothing
    VideoTapAction.REWIND -> R.string.settings_tap_rewind
    VideoTapAction.FORWARD -> R.string.settings_tap_forward
    VideoTapAction.PLAY_PAUSE -> R.string.settings_tap_play
    VideoTapAction.MUTE -> R.string.settings_tap_mute
    VideoTapAction.NOTHING -> R.string.settings_action_nothing
    PhotoTap.ZOOM -> R.string.settings_action_zoom
    PhotoTap.FAVORITE -> R.string.settings_action_favorite
    PhotoTap.DETAILS -> R.string.settings_action_details
    PhotoTap.CLOSE -> R.string.settings_action_close
    PhotoTap.NOTHING -> R.string.settings_action_nothing
    PhotoSwipe.NOTHING -> R.string.settings_action_nothing
    PhotoSwipe.CLOSE -> R.string.settings_action_close
    PhotoSwipe.DETAILS -> R.string.settings_action_details
    PhotoSwipe.SHARE -> R.string.settings_action_share
    PhotoSwipe.EDIT -> R.string.settings_action_edit
    PhotoSwipe.FAVORITE -> R.string.settings_action_favorite
    PhotoSwipe.TRASH -> R.string.settings_action_trash
    SlideTime.S2 -> R.string.settings_action_2s
    SlideTime.S4 -> R.string.settings_action_4s
    SlideTime.S6 -> R.string.settings_action_6s
    SlideTime.S10 -> R.string.settings_action_10s
    SlideTransition.SLIDE -> R.string.settings_action_slide
    SlideTransition.FADE -> R.string.settings_action_fade
    SlideTransition.ZOOM -> R.string.settings_action_slowzoom
    DeleteMode.TRASH -> R.string.settings_delete_mode_trash
    DeleteMode.ASK -> R.string.settings_delete_mode_ask
    DeleteMode.PERMANENT -> R.string.settings_delete_mode_permanent
    VideoStart.TAP -> R.string.settings_video_start_tap
    VideoStart.AUTOPLAY_MUTED -> R.string.settings_video_start_muted
    VideoStart.AUTOPLAY_SOUND -> R.string.settings_video_start_sound
    VideoResume.UNTIL_EXIT -> R.string.settings_video_resume_until_exit
    VideoResume.RESTART -> R.string.settings_video_resume_restart
    VideoResume.REMEMBER -> R.string.settings_video_resume_remember
    DoubleTapZoom.FILL -> R.string.settings_zoom_fill
    DoubleTapZoom.X2 -> R.string.settings_zoom_2
    DoubleTapZoom.X3 -> R.string.settings_zoom_3
    DoubleTapZoom.X4 -> R.string.settings_zoom_4
    SeekStep.S5 -> R.string.settings_seconds_5
    SeekStep.S10 -> R.string.settings_seconds_10
    SeekStep.S15 -> R.string.settings_seconds_15
    SeekStep.S30 -> R.string.settings_seconds_30
    ControlsTimeout.NEVER -> R.string.settings_timeout_never
    ControlsTimeout.S2 -> R.string.settings_timeout_2
    ControlsTimeout.S4 -> R.string.settings_timeout_4
    ControlsTimeout.S8 -> R.string.settings_timeout_8
    GridSpacing.NONE -> R.string.settings_spacing_none
    GridSpacing.THIN -> R.string.settings_spacing_thin
    GridSpacing.MEDIUM -> R.string.settings_spacing_medium
    GridSpacing.WIDE -> R.string.settings_spacing_wide
    TileCorners.SQUARE -> R.string.settings_corners_square
    TileCorners.SOFT -> R.string.settings_corners_soft
    TileCorners.ROUNDED -> R.string.settings_corners_rounded
    TileCorners.EXTRA_ROUNDED -> R.string.settings_corners_extra
    SelectionStyle.SHRINK -> R.string.settings_selection_shrink
    SelectionStyle.OUTLINE -> R.string.settings_selection_outline
    SelectionStyle.TINT -> R.string.settings_selection_tint
    AppFont.RUBIK -> R.string.settings_font_rubik
    AppFont.SYSTEM -> R.string.settings_font_system
    AppFont.SERIF -> R.string.settings_font_serif
    AppFont.MONOSPACE -> R.string.settings_font_mono
    TextSize.SMALL -> R.string.settings_text_small
    TextSize.DEFAULT -> R.string.settings_text_default
    TextSize.LARGE -> R.string.settings_text_large
    TextSize.EXTRA_LARGE -> R.string.settings_text_extra
    CornerStyle.SHARP -> R.string.settings_style_sharp
    CornerStyle.SUBTLE -> R.string.settings_style_subtle
    CornerStyle.ROUND -> R.string.settings_style_round
    ColorStyle.MONOCHROME -> R.string.settings_color_mono
    ColorStyle.MUTED -> R.string.settings_color_muted
    ColorStyle.NORMAL -> R.string.settings_color_normal
    ColorStyle.VIVID -> R.string.settings_color_vivid
    DayHeaderSize.SMALL -> R.string.settings_header_small
    DayHeaderSize.NORMAL -> R.string.settings_header_normal
    DayHeaderSize.LARGE -> R.string.settings_header_large
    DragScrollSpeed.SLOW -> R.string.settings_scroll_slow
    DragScrollSpeed.NORMAL -> R.string.settings_scroll_normal
    DragScrollSpeed.FAST -> R.string.settings_scroll_fast
    DateAlignment.START -> R.string.settings_align_start
    DateAlignment.CENTER -> R.string.settings_align_center
    CheckPosition.TOP_END -> R.string.settings_check_end
    CheckPosition.TOP_START -> R.string.settings_check_start
    DayRadius.SMALL -> R.string.settings_radius_small
    DayRadius.MEDIUM -> R.string.settings_radius_medium
    DayRadius.LARGE -> R.string.settings_radius_large
    TabShape.PILL -> R.string.settings_tab_pill
    TabShape.ROUNDED -> R.string.settings_tab_rounded
    TabShape.SQUARE -> R.string.settings_tab_square
    GestureSensitivity.LOW -> R.string.settings_sensitivity_low
    GestureSensitivity.NORMAL -> R.string.settings_sensitivity_normal
    GestureSensitivity.HIGH -> R.string.settings_sensitivity_high
    MemoryPhotoTime.S3 -> R.string.settings_seconds_3
    MemoryPhotoTime.S5 -> R.string.settings_seconds_5
    MemoryPhotoTime.S8 -> R.string.settings_seconds_8
    StartPage.LAST_USED -> R.string.settings_start_last_used
    StartPage.TIMELINE -> R.string.settings_start_timeline
    StartPage.ALBUMS -> R.string.settings_start_albums
    StartPage.FOLDERS -> R.string.settings_start_folders
    StartPage.MEMORIES -> R.string.settings_start_memories
    PinnedMarker.PIN -> R.string.settings_pinned_marker_pin
    PinnedMarker.GLOW -> R.string.settings_pinned_marker_glow
    AppLockTimeout.OFF -> R.string.settings_lock_off
    AppLockTimeout.IMMEDIATELY -> R.string.settings_lock_immediately
    AppLockTimeout.SECONDS_30 -> R.string.settings_lock_30s
    AppLockTimeout.MINUTE_1 -> R.string.settings_lock_1m
    AppLockTimeout.MINUTES_2 -> R.string.settings_lock_2m
    AppLockTimeout.MINUTES_5 -> R.string.settings_lock_5m
    AppLockTimeout.MINUTES_10 -> R.string.settings_lock_10m
    AppLockTimeout.MINUTES_30 -> R.string.settings_lock_30m
    TransitionStyle.SMOOTH -> R.string.settings_transition_smooth
    TransitionStyle.SUBTLE -> R.string.settings_transition_subtle
    TransitionStyle.FADE -> R.string.settings_transition_fade
    AnimationSpeed.FAST -> R.string.settings_speed_fast
    AnimationSpeed.NORMAL -> R.string.settings_speed_normal
    AnimationSpeed.RELAXED -> R.string.settings_speed_relaxed
    PerformanceMode.AUTO -> R.string.settings_performance_auto
    PerformanceMode.BATTERY_SAVER -> R.string.settings_performance_saver
    PerformanceMode.FULL_QUALITY -> R.string.settings_performance_full
    PlaybackRate.X050 -> R.string.settings_rate_050
    PlaybackRate.X075 -> R.string.settings_rate_075
    PlaybackRate.X100 -> R.string.settings_rate_100
    PlaybackRate.X125 -> R.string.settings_rate_125
    PlaybackRate.X150 -> R.string.settings_rate_150
    PlaybackRate.X200 -> R.string.settings_rate_200
    HoldRate.X150 -> R.string.settings_rate_150
    HoldRate.X200 -> R.string.settings_rate_200
    HoldRate.X300 -> R.string.settings_rate_300
    VideoPicture.FIT -> R.string.settings_picture_fit
    VideoPicture.FILL -> R.string.settings_picture_fill
    VideoPicture.STRETCH -> R.string.settings_picture_stretch
    else -> error("No label for $value")
}

internal fun choiceLabelArgument(value: Enum<*>): Int? = when (value) {
    is DoubleTapZoom -> value.scale.toInt().takeIf { it > 0 }
    is SeekStep -> value.seconds
    is MemoryPhotoTime -> value.seconds
    else -> null
}

@Composable
internal fun choiceLabelText(value: Enum<*>): String {
    val argument = choiceLabelArgument(value)
    return if (argument == null) stringResource(choiceLabel(value)) else stringResource(choiceLabel(value), argument)
}
