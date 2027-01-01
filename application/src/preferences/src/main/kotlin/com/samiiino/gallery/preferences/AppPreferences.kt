package com.samiiino.gallery.preferences

import arrow.core.Either
import com.samiiino.gallery.domain.diagnostics.DiagnosticId
import com.samiiino.gallery.domain.media.MediaSortField
import com.samiiino.gallery.domain.media.TrashSortField
import com.samiiino.gallery.domain.media.TimelineDirection
import com.samiiino.gallery.domain.navigation.RootDestination
import com.samiiino.gallery.domain.navigation.SecondaryRouteDescriptor
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable

@Serializable
enum class AppLocale {
    SYSTEM,
    ENGLISH,
    ARABIC,
}

@Serializable
enum class AppTheme {
    SYSTEM,
    LIGHT,
    DARK,
}

@Serializable
enum class AppPalette {
    DYNAMIC,
    VIOLET,
    INDIGO,
    BLUE,
    OCEAN,
    TEAL,
    FOREST,
    LIME,
    AMBER,
    ORANGE,
    RED,
    ROSE,
}

@Serializable
enum class TimelineGridProfile(val maximumColumns: Int) {
    COMPACT(maximumColumns = 5),
    EXPANDED(maximumColumns = 10),
}

@Serializable
enum class TimelineGridColumnChoice(val columns: Int?) {
    AUTOMATIC(columns = null),
    TWO(columns = 2),
    THREE(columns = 3),
    FOUR(columns = 4),
    FIVE(columns = 5),
    SIX(columns = 6),
    SEVEN(columns = 7),
    EIGHT(columns = 8),
    NINE(columns = 9),
    TEN(columns = 10),
    ;

    fun isValidFor(profile: TimelineGridProfile): Boolean =
        columns == null || columns <= profile.maximumColumns

    companion object {
        fun fixed(columns: Int): TimelineGridColumnChoice? =
            entries.firstOrNull { it.columns == columns }
    }
}

data class GridSetting(
    val surface: MediaGridSurface?,
    val compact: Int?,
    val expanded: Int?,
    val layout: CollectionLayout? = null,
) {
    fun columns(profile: TimelineGridProfile): Int? = if (profile == TimelineGridProfile.COMPACT) compact else expanded

    fun timelineChoice(profile: TimelineGridProfile): TimelineGridColumnChoice =
        columns(profile)?.let(TimelineGridColumnChoice::fixed) ?: TimelineGridColumnChoice.AUTOMATIC

    fun density(profile: TimelineGridProfile): MediaGridDensity =
        columns(profile)?.let(MediaGridDensity::fixed) ?: MediaGridDensity.AUTOMATIC
}

@Serializable
enum class MediaGridDensity(val columns: Int?) {
    AUTOMATIC(columns = null),
    TWO(columns = 2),
    THREE(columns = 3),
    FOUR(columns = 4),
    FIVE(columns = 5),
    SIX(columns = 6),
    SEVEN(columns = 7),
    EIGHT(columns = 8),
    NINE(columns = 9),
    TEN(columns = 10),
    ;

    companion object {
        fun fixed(columns: Int): MediaGridDensity? = entries.firstOrNull { it.columns == columns }
    }
}

enum class MediaGridSurface {
    ALBUMS,
    ALBUM_CONTENT,
    FOLDER_MEDIA,
}

val TIMELINE_SORT_FIELDS = listOf(MediaSortField.DATE_TAKEN, MediaSortField.DATE_ADDED)

enum class MediaSortSurface {
    TIMELINE,
    ALBUM_CONTENT,
}

@Serializable
enum class CollectionLayout {
    GRID,
    LIST,
}

@Serializable
enum class ShareChoice {
    ORIGINAL,
    WITHOUT_METADATA,
}

@Serializable
enum class AppToggle(val key: String, val default: Boolean) {
    VIEWER_SYSTEM_BARS("viewer_system_bars", false),
    VIDEO_KEEP_SCREEN_ON("video_keep_screen_on", true),
    ANIMATED_AUTOPLAY("animated_autoplay", true),
    DOUBLE_TAP_STEPS("double_tap_steps", true),
    ROOT_SWIPE("root_swipe", true),
    MEDIA_BADGES("media_badges", true),
    LAST_VIEWED_LABEL("last_viewed_label", true),
    ALBUM_JUMP_BACK("album_jump_back", true),
    MEMORY_VIDEOS_MUTED("memory_videos_muted", true),
    LOCK_HIDE_PREVIEW("lock_hide_preview", true),
    BLOCK_SCREENSHOTS("block_screenshots", false),
    PURE_BLACK("pure_black", false),
    HIGH_REFRESH("high_refresh", true),
    VIEWER_MAX_BRIGHTNESS("viewer_max_brightness", false),
    VIEWER_KEEP_AWAKE("viewer_keep_awake", false),
    VIDEO_GESTURE_BRIGHTNESS("video_gesture_brightness", true),
    VIDEO_GESTURE_VOLUME("video_gesture_volume", true),
    VIDEO_DOUBLE_TAP_SEEK("video_double_tap_seek", true),
    VIDEO_SWIPE_SEEK("video_swipe_seek", false),
    VIDEO_HOLD_SPEED("video_hold_speed", true),
    VIDEO_LOOP("video_loop", false),
    VIDEO_SKIP_BUTTONS("video_skip_buttons", true),
    VIDEO_REMAINING_TIME("video_remaining_time", false),
    VIDEO_AUTO_ROTATE("video_auto_rotate", false),
    DRAG_SELECT("drag_select", true),
    DAY_GROUP_CORNERS("day_group_corners", true),
    NAV_LABELS("nav_labels", true),
    FILE_NAMES("file_names", false),
    SELECTION_HAPTICS("selection_haptics", true),
    TILE_BORDER("tile_border", false),
    DELETE_WAIT("delete_wait", true),
}

/** How long the app may stay in the background before it asks to be unlocked again. */
@Serializable
enum class AppLockTimeout(val millis: Long) {
    OFF(-1L),
    IMMEDIATELY(0L),
    SECONDS_30(30_000L),
    MINUTE_1(60_000L),
    MINUTES_2(120_000L),
    MINUTES_5(300_000L),
    MINUTES_10(600_000L),
    MINUTES_30(1_800_000L),
}

@Serializable
enum class TransitionStyle { SMOOTH, SUBTLE, FADE, SLIDE }

/** How strong touch feedback is. SYSTEM leaves it to Android. */
@Serializable
enum class HapticStrength { SYSTEM, OFF, LIGHT, MEDIUM, STRONG }

@Serializable
enum class AnimationSpeed(val durationScale: Float) { FAST(0.7f), NORMAL(1f), RELAXED(1.4f) }

@Serializable
enum class PerformanceMode { AUTO, BATTERY_SAVER, FULL_QUALITY }

@Serializable
enum class PlaybackRate(val speed: Float) { X050(0.5f), X075(0.75f), X100(1f), X125(1.25f), X150(1.5f), X200(2f) }

@Serializable
enum class HoldRate(val speed: Float) { X150(1.5f), X200(2f), X300(3f) }

@Serializable
enum class VideoPicture { FIT, FILL, STRETCH }

@Serializable
enum class VideoStart { TAP, AUTOPLAY_MUTED, AUTOPLAY_SOUND }

@Serializable
enum class VideoResume { UNTIL_EXIT, RESTART, REMEMBER }

@Serializable
enum class DoubleTapZoom(val scale: Float) { FILL(0f), X2(2f), X3(3f), X4(4f) }

@Serializable
enum class SeekStep(val seconds: Int) { S5(5), S10(10), S15(15), S30(30) }

@Serializable
enum class ControlsTimeout(val seconds: Int) { NEVER(0), S2(2), S4(4), S8(8) }

/** The share of the screen height a drag must cover to go from nothing to full. */
@Serializable
enum class GestureSensitivity(val span: Float) { LOW(1f), NORMAL(0.7f), HIGH(0.45f) }

@Serializable
enum class MemoryPhotoTime(val seconds: Int) { S3(3), S5(5), S8(8) }

@Serializable
enum class StartPage(val root: RootDestination?) {
    LAST_USED(null),
    TIMELINE(RootDestination.TIMELINE),
    ALBUMS(RootDestination.ALBUMS),
    FOLDERS(RootDestination.FOLDERS),
    MEMORIES(RootDestination.MEMORIES),
}

@Serializable
enum class PinnedMarker { PIN, GLOW }

@Serializable
enum class GridSpacing(val dp: Float) { NONE(0f), THIN(2f), MEDIUM(4f), WIDE(8f) }

@Serializable
enum class TileCorners(val dp: Float) { SQUARE(0f), SOFT(4f), ROUNDED(10f), EXTRA_ROUNDED(18f) }

@Serializable
enum class SelectionStyle { SHRINK, OUTLINE, TINT }

@Serializable
enum class AppFont { RUBIK, SYSTEM, SERIF, MONOSPACE }

@Serializable
enum class TextSize(val scale: Float) { SMALL(0.9f), DEFAULT(1f), LARGE(1.12f), EXTRA_LARGE(1.25f) }

@Serializable
enum class CornerStyle(val scale: Float) { SHARP(0.25f), SUBTLE(0.6f), ROUND(1f) }

@Serializable
enum class ColorStyle(val saturation: Float) { MONOCHROME(0f), MUTED(0.6f), NORMAL(1f), VIVID(1.4f) }

@Serializable
enum class DayHeaderSize { SMALL, NORMAL, LARGE }

@Serializable
enum class DragScrollSpeed(val factor: Float) { SLOW(0.5f), NORMAL(1f), FAST(1.8f) }

@Serializable
enum class DateAlignment { START, CENTER }

@Serializable
enum class CheckPosition { TOP_END, TOP_START }

@Serializable
enum class DayRadius(val dp: Float) { SMALL(10f), MEDIUM(20f), LARGE(32f) }

@Serializable
enum class TabShape(val percent: Int) { PILL(50), ROUNDED(30), SQUARE(12) }

@Serializable
enum class PhotoTap { ZOOM, FAVORITE, DETAILS, CLOSE, NOTHING }

@Serializable
enum class PhotoSwipe { NOTHING, CLOSE, DETAILS, SHARE, EDIT, FAVORITE, TRASH }

@Serializable
enum class SlideTime(val seconds: Int) { S2(2), S4(4), S6(6), S10(10) }

@Serializable
enum class SlideTransition { SLIDE, FADE, ZOOM }

/** Choices that are an ordered list of names, stored comma separated. Empty means the default. */
enum class AppList(val key: String) { TABS("tab_order"), SELECTION_BUTTONS("selection_buttons"), VIEWER_MENU("viewer_menu") }

/** How day headings are written. */
@Serializable
enum class DayStyle { SMART, DATE, WEEKDAY }

/** What a swipe up or down one side of a video changes. */
@Serializable
enum class VideoSide { BRIGHTNESS, VOLUME, NOTHING }

/** What a double tap on part of a video does. */
@Serializable
enum class VideoTapAction { REWIND, FORWARD, PLAY_PAUSE, MUTE, NOTHING }

/** What the trash button does: move to the trash, ask, or delete for good. */
@Serializable
enum class DeleteMode { TRASH, ASK, PERMANENT }

@Serializable
enum class AppChoice(val key: String, val default: Enum<*>) {
    VIDEO_START("video_start", VideoStart.TAP),
    VIDEO_RESUME("video_resume", VideoResume.UNTIL_EXIT),
    DOUBLE_TAP_ZOOM("double_tap_zoom", DoubleTapZoom.X2),
    SEEK_STEP("seek_step", SeekStep.S5),
    MEMORY_PHOTO_TIME("memory_photo_time", MemoryPhotoTime.S5),
    START_PAGE("start_page", StartPage.LAST_USED),
    PINNED_MARKER("pinned_marker", PinnedMarker.PIN),
    APP_LOCK("app_lock", AppLockTimeout.OFF),
    TRANSITION_STYLE("transition_style", TransitionStyle.SMOOTH),
    ANIMATION_SPEED("animation_speed", AnimationSpeed.NORMAL),
    PERFORMANCE_MODE("performance_mode", PerformanceMode.AUTO),
    VIDEO_SPEED("video_speed", PlaybackRate.X100),
    VIDEO_HOLD_RATE("video_hold_rate", HoldRate.X200),
    VIDEO_PICTURE("video_picture", VideoPicture.FIT),
    VIDEO_CONTROLS_TIMEOUT("video_controls_timeout", ControlsTimeout.S4),
    VIDEO_GESTURE_SENSITIVITY("video_gesture_sensitivity", GestureSensitivity.NORMAL),
    GRID_SPACING("grid_spacing", GridSpacing.THIN),
    TILE_CORNERS("tile_corners", TileCorners.SOFT),
    SELECTION_STYLE("selection_style", SelectionStyle.SHRINK),
    APP_FONT("app_font", AppFont.RUBIK),
    TEXT_SIZE("text_size", TextSize.DEFAULT),
    APP_CORNERS("app_corners", CornerStyle.ROUND),
    COLOR_STYLE("color_style", ColorStyle.NORMAL),
    DAY_HEADER_SIZE("day_header_size", DayHeaderSize.NORMAL),
    DRAG_SCROLL_SPEED("drag_scroll_speed", DragScrollSpeed.NORMAL),
    DATE_ALIGNMENT("date_alignment", DateAlignment.START),
    CHECK_POSITION("check_position", CheckPosition.TOP_END),
    DAY_GROUP_RADIUS("day_group_radius", DayRadius.MEDIUM),
    TAB_SHAPE("tab_shape", TabShape.PILL),
    DELETE_MODE("delete_mode", DeleteMode.TRASH),
    PHOTO_DOUBLE_TAP("photo_double_tap", PhotoTap.ZOOM),
    PHOTO_SWIPE_UP("photo_swipe_up", PhotoSwipe.NOTHING),
    PHOTO_SWIPE_DOWN("photo_swipe_down", PhotoSwipe.CLOSE),
    SLIDESHOW_TIME("slideshow_time", SlideTime.S4),
    SLIDESHOW_TRANSITION("slideshow_transition", SlideTransition.SLIDE),
    DAY_STYLE("day_style", DayStyle.SMART),
    VIBRATION_STRENGTH("vibration_strength", HapticStrength.SYSTEM),
    VIDEO_LEFT_SWIPE("video_left_swipe", VideoSide.BRIGHTNESS),
    VIDEO_RIGHT_SWIPE("video_right_swipe", VideoSide.VOLUME),
    VIDEO_LEFT_TAP("video_left_tap", VideoTapAction.REWIND),
    VIDEO_MIDDLE_TAP("video_middle_tap", VideoTapAction.PLAY_PAUSE),
    VIDEO_RIGHT_TAP("video_right_tap", VideoTapAction.FORWARD),
    ;

    val options: List<Enum<*>> get() = default.javaClass.enumConstants!!.toList()

    fun option(name: String?): Enum<*> = options.firstOrNull { it.name == name } ?: default
}

@Serializable
data class AppPreferences(
    val selectedRoot: RootDestination = RootDestination.TIMELINE,
    val locale: AppLocale = AppLocale.SYSTEM,
    val theme: AppTheme = AppTheme.SYSTEM,
    val palette: AppPalette = AppPalette.DYNAMIC,
    /** A colour picked by the user as ARGB; 0 means the palette decides. */
    val accent: Int = 0,
    val tabOrder: String = "",
    val selectionButtons: String = "",
    val viewerMenu: String = "",
    val compactTimelineGridColumns: TimelineGridColumnChoice = TimelineGridColumnChoice.AUTOMATIC,
    val expandedTimelineGridColumns: TimelineGridColumnChoice = TimelineGridColumnChoice.AUTOMATIC,
    val albumsGridDensity: MediaGridDensity = MediaGridDensity.AUTOMATIC,
    val expandedAlbumsGridDensity: MediaGridDensity = MediaGridDensity.AUTOMATIC,
    val albumContentGridDensity: MediaGridDensity = MediaGridDensity.AUTOMATIC,
    val expandedAlbumContentGridDensity: MediaGridDensity = MediaGridDensity.AUTOMATIC,
    val folderMediaGridDensity: MediaGridDensity = MediaGridDensity.AUTOMATIC,
    val expandedFolderMediaGridDensity: MediaGridDensity = MediaGridDensity.AUTOMATIC,
    val albumsLayout: CollectionLayout = CollectionLayout.GRID,
    val foldersLayout: CollectionLayout = CollectionLayout.LIST,
    val timelineSortDirection: TimelineDirection = TimelineDirection.NEWEST_FIRST,
    val albumContentSortDirection: TimelineDirection = TimelineDirection.NEWEST_FIRST,
    val albumContentSortField: MediaSortField = MediaSortField.DATE_TAKEN,
    val timelineSortField: MediaSortField = MediaSortField.DATE_TAKEN,
    val trashSortField: TrashSortField = TrashSortField.DATE_DELETED,
    val trashSortDirection: TimelineDirection = TimelineDirection.NEWEST_FIRST,
    val navigationAnimations: Boolean = true,
    val confirmTrash: Boolean = true,
    val shareChoice: ShareChoice? = null,
    val cleanSharedVideos: Boolean = false,
    val hideTipShown: Int = 0,
    val hideTipEnabled: Boolean = true,
    val firstFavoriteShown: Boolean = false,
    val whatsNewShown: String? = null,
    val secondaryRoutes: List<SecondaryRouteDescriptor> = emptyList(),
    val toggles: Map<AppToggle, Boolean> = emptyMap(),
    val choices: Map<AppChoice, String> = emptyMap(),
) {
    fun isOn(toggle: AppToggle): Boolean = toggles[toggle] ?: toggle.default

    fun choice(choice: AppChoice): Enum<*> = choice.option(choices[choice])

    val photoDoubleTap: PhotoTap get() = choice(AppChoice.PHOTO_DOUBLE_TAP) as PhotoTap
    val photoSwipeUp: PhotoSwipe get() = choice(AppChoice.PHOTO_SWIPE_UP) as PhotoSwipe
    val photoSwipeDown: PhotoSwipe get() = choice(AppChoice.PHOTO_SWIPE_DOWN) as PhotoSwipe
    val vibrationStrength: HapticStrength get() = choice(AppChoice.VIBRATION_STRENGTH) as HapticStrength
    val dayStyle: DayStyle get() = choice(AppChoice.DAY_STYLE) as DayStyle
    val videoLeftSwipe: VideoSide get() = choice(AppChoice.VIDEO_LEFT_SWIPE) as VideoSide
    val videoRightSwipe: VideoSide get() = choice(AppChoice.VIDEO_RIGHT_SWIPE) as VideoSide
    val videoLeftTap: VideoTapAction get() = choice(AppChoice.VIDEO_LEFT_TAP) as VideoTapAction
    val videoMiddleTap: VideoTapAction get() = choice(AppChoice.VIDEO_MIDDLE_TAP) as VideoTapAction
    val videoRightTap: VideoTapAction get() = choice(AppChoice.VIDEO_RIGHT_TAP) as VideoTapAction
    val slideTime: SlideTime get() = choice(AppChoice.SLIDESHOW_TIME) as SlideTime
    val slideTransition: SlideTransition get() = choice(AppChoice.SLIDESHOW_TRANSITION) as SlideTransition
    val videoStart: VideoStart get() = choice(AppChoice.VIDEO_START) as VideoStart
    val videoResume: VideoResume get() = choice(AppChoice.VIDEO_RESUME) as VideoResume
    val doubleTapZoom: DoubleTapZoom get() = choice(AppChoice.DOUBLE_TAP_ZOOM) as DoubleTapZoom
    val seekStep: SeekStep get() = choice(AppChoice.SEEK_STEP) as SeekStep
    val memoryPhotoTime: MemoryPhotoTime get() = choice(AppChoice.MEMORY_PHOTO_TIME) as MemoryPhotoTime
    val startPage: StartPage get() = choice(AppChoice.START_PAGE) as StartPage
    val pinnedMarker: PinnedMarker get() = choice(AppChoice.PINNED_MARKER) as PinnedMarker
    val appLock: AppLockTimeout get() = choice(AppChoice.APP_LOCK) as AppLockTimeout
    val transitionStyle: TransitionStyle get() = choice(AppChoice.TRANSITION_STYLE) as TransitionStyle
    val animationSpeed: AnimationSpeed get() = choice(AppChoice.ANIMATION_SPEED) as AnimationSpeed
    val performanceMode: PerformanceMode get() = choice(AppChoice.PERFORMANCE_MODE) as PerformanceMode
    val videoSpeed: PlaybackRate get() = choice(AppChoice.VIDEO_SPEED) as PlaybackRate
    val videoHoldRate: HoldRate get() = choice(AppChoice.VIDEO_HOLD_RATE) as HoldRate
    val videoPicture: VideoPicture get() = choice(AppChoice.VIDEO_PICTURE) as VideoPicture
    val videoControlsTimeout: ControlsTimeout get() = choice(AppChoice.VIDEO_CONTROLS_TIMEOUT) as ControlsTimeout
    val videoGestureSensitivity: GestureSensitivity get() = choice(AppChoice.VIDEO_GESTURE_SENSITIVITY) as GestureSensitivity

    val gridSpacing: GridSpacing get() = choice(AppChoice.GRID_SPACING) as GridSpacing
    val tileCorners: TileCorners get() = choice(AppChoice.TILE_CORNERS) as TileCorners
    val selectionStyle: SelectionStyle get() = choice(AppChoice.SELECTION_STYLE) as SelectionStyle

    val appFont: AppFont get() = choice(AppChoice.APP_FONT) as AppFont
    val textSize: TextSize get() = choice(AppChoice.TEXT_SIZE) as TextSize
    val appCorners: CornerStyle get() = choice(AppChoice.APP_CORNERS) as CornerStyle
    val colorStyle: ColorStyle get() = choice(AppChoice.COLOR_STYLE) as ColorStyle
    val dayHeaderSize: DayHeaderSize get() = choice(AppChoice.DAY_HEADER_SIZE) as DayHeaderSize
    val dragScrollSpeed: DragScrollSpeed get() = choice(AppChoice.DRAG_SCROLL_SPEED) as DragScrollSpeed
    val dateAlignment: DateAlignment get() = choice(AppChoice.DATE_ALIGNMENT) as DateAlignment
    val checkPosition: CheckPosition get() = choice(AppChoice.CHECK_POSITION) as CheckPosition
    val dayGroupRadius: DayRadius get() = choice(AppChoice.DAY_GROUP_RADIUS) as DayRadius
    val tabShape: TabShape get() = choice(AppChoice.TAB_SHAPE) as TabShape
    val deleteMode: DeleteMode get() = choice(AppChoice.DELETE_MODE) as DeleteMode

    fun timelineGridColumns(profile: TimelineGridProfile): TimelineGridColumnChoice = when (profile) {
        TimelineGridProfile.COMPACT -> compactTimelineGridColumns
        TimelineGridProfile.EXPANDED -> expandedTimelineGridColumns
    }

    fun mediaGridDensity(surface: MediaGridSurface, profile: TimelineGridProfile): MediaGridDensity = when (surface) {
        MediaGridSurface.ALBUMS -> if (profile == TimelineGridProfile.COMPACT) albumsGridDensity else expandedAlbumsGridDensity
        MediaGridSurface.ALBUM_CONTENT -> if (profile == TimelineGridProfile.COMPACT) albumContentGridDensity else expandedAlbumContentGridDensity
        MediaGridSurface.FOLDER_MEDIA -> if (profile == TimelineGridProfile.COMPACT) folderMediaGridDensity else expandedFolderMediaGridDensity
    }

    fun sortDirection(surface: MediaSortSurface): TimelineDirection = when (surface) {
        MediaSortSurface.TIMELINE -> timelineSortDirection
        MediaSortSurface.ALBUM_CONTENT -> albumContentSortDirection
    }

    fun sortField(surface: MediaSortSurface): MediaSortField = when (surface) {
        MediaSortSurface.TIMELINE -> timelineSortField
        MediaSortSurface.ALBUM_CONTENT -> albumContentSortField
    }
}

sealed interface PreferenceLoadState {
    data object Loading : PreferenceLoadState
    data class Ready(val preferences: AppPreferences) : PreferenceLoadState
    data class Failed(val failure: PreferenceReadFailure) : PreferenceLoadState
}

enum class PreferenceFailureCode {
    STORAGE_UNAVAILABLE,
    MALFORMED_STORED_VALUE,
    WRITE_REJECTED,
}

data class PreferenceReadFailure(
    val code: PreferenceFailureCode,
    val diagnosticId: DiagnosticId,
)

data class PreferenceUpdateFailure(
    val code: PreferenceFailureCode,
    val diagnosticId: DiagnosticId,
)

interface PreferenceStore {
    val state: Flow<PreferenceLoadState>

    suspend fun updateNavigation(
        selectedRoot: RootDestination,
        secondaryRoutes: List<SecondaryRouteDescriptor>,
    ): Either<PreferenceUpdateFailure, Unit>

    suspend fun updateLocale(locale: AppLocale): Either<PreferenceUpdateFailure, Unit>

    suspend fun updateTheme(theme: AppTheme): Either<PreferenceUpdateFailure, Unit>

    suspend fun updatePalette(palette: AppPalette): Either<PreferenceUpdateFailure, Unit>

    suspend fun updateList(list: AppList, value: String): Either<PreferenceUpdateFailure, Unit> = Either.Right(Unit)

    suspend fun updateAccent(argb: Int): Either<PreferenceUpdateFailure, Unit> = Either.Right(Unit)

    suspend fun updateTimelineGridColumns(
        profile: TimelineGridProfile,
        choice: TimelineGridColumnChoice,
    ): Either<PreferenceUpdateFailure, Unit>

    suspend fun updateMediaGridDensity(
        surface: MediaGridSurface,
        profile: TimelineGridProfile,
        density: MediaGridDensity,
    ): Either<PreferenceUpdateFailure, Unit>

    suspend fun updateAlbumsLayout(layout: CollectionLayout): Either<PreferenceUpdateFailure, Unit>

    suspend fun updateFoldersLayout(layout: CollectionLayout): Either<PreferenceUpdateFailure, Unit>

    suspend fun updateSort(
        surface: MediaSortSurface,
        field: MediaSortField,
        direction: TimelineDirection,
    ): Either<PreferenceUpdateFailure, Unit>

    suspend fun updateTrashSort(field: TrashSortField, direction: TimelineDirection): Either<PreferenceUpdateFailure, Unit>

    suspend fun updateNavigationAnimations(enabled: Boolean): Either<PreferenceUpdateFailure, Unit>

    suspend fun updateConfirmTrash(enabled: Boolean): Either<PreferenceUpdateFailure, Unit>

    suspend fun updateShareChoice(choice: ShareChoice?): Either<PreferenceUpdateFailure, Unit>

    suspend fun updateCleanSharedVideos(enabled: Boolean): Either<PreferenceUpdateFailure, Unit>

    suspend fun updateToggle(toggle: AppToggle, enabled: Boolean): Either<PreferenceUpdateFailure, Unit>

    suspend fun updateChoice(choice: AppChoice, value: Enum<*>): Either<PreferenceUpdateFailure, Unit>

    suspend fun updateGrid(grid: GridSetting): Either<PreferenceUpdateFailure, Unit> {
        TimelineGridProfile.entries.forEach { profile ->
            val result = grid.surface?.let { updateMediaGridDensity(it, profile, grid.density(profile)) }
                ?: updateTimelineGridColumns(profile, grid.timelineChoice(profile))
            if (result is Either.Left) return result
        }
        return grid.layout?.let { updateAlbumsLayout(it) } ?: Either.Right(Unit)
    }

    suspend fun updateDoubleTapZoom(steps: Boolean, zoom: DoubleTapZoom): Either<PreferenceUpdateFailure, Unit> =
        updateToggle(AppToggle.DOUBLE_TAP_STEPS, steps).let {
            if (it is Either.Left) it else updateChoice(AppChoice.DOUBLE_TAP_ZOOM, zoom)
        }

    suspend fun recordHideTipShown(): Either<PreferenceUpdateFailure, Unit>

    suspend fun disableHideTip(): Either<PreferenceUpdateFailure, Unit>

    suspend fun recordFirstFavoriteShown(): Either<PreferenceUpdateFailure, Unit> = Either.Right(Unit)

    suspend fun recordWhatsNewShown(release: String): Either<PreferenceUpdateFailure, Unit> = Either.Right(Unit)
}
