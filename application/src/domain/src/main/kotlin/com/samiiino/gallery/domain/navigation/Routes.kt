package com.samiiino.gallery.domain.navigation

import com.samiiino.gallery.domain.media.AlbumId
import com.samiiino.gallery.domain.media.FolderId
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerialName

@Serializable
enum class RootDestination {
    TIMELINE,
    ALBUMS,
    FOLDERS,
    MEMORIES,
    TRASH,
}
@Serializable
enum class SettingsPage {
    GENERAL,
    SECURITY,
    APPEARANCE,
    BROWSING,
    VIEWER,
    SHARING,
}

@Serializable
enum class SettingTarget(val page: SettingsPage) {
    APP_LANGUAGE(SettingsPage.GENERAL),
    THEME(SettingsPage.APPEARANCE),
    COLOR_PALETTE(SettingsPage.APPEARANCE),
    ACCENT_COLOR(SettingsPage.APPEARANCE),
    APP_ICON(SettingsPage.APPEARANCE),
    STORAGE_CLEANER(SettingsPage.GENERAL),
    TAB_ORDER(SettingsPage.APPEARANCE),
    SELECTION_BUTTONS(SettingsPage.BROWSING),
    DAY_STYLE(SettingsPage.BROWSING),
    VIEWER_MENU(SettingsPage.VIEWER),
    SLIDESHOW_MUSIC(SettingsPage.VIEWER),
    VIDEO_LEFT_SWIPE(SettingsPage.VIEWER),
    VIDEO_RIGHT_SWIPE(SettingsPage.VIEWER),
    VIDEO_LEFT_TAP(SettingsPage.VIEWER),
    VIDEO_MIDDLE_TAP(SettingsPage.VIEWER),
    VIDEO_RIGHT_TAP(SettingsPage.VIEWER),
    PHOTO_DOUBLE_TAP(SettingsPage.VIEWER),
    PHOTO_SWIPE_UP(SettingsPage.VIEWER),
    PHOTO_SWIPE_DOWN(SettingsPage.VIEWER),
    SLIDESHOW_TIME(SettingsPage.VIEWER),
    SLIDESHOW_TRANSITION(SettingsPage.VIEWER),
    NAVIGATION_ANIMATIONS(SettingsPage.APPEARANCE),
    CONFIRM_TRASH(SettingsPage.GENERAL),
    DELETE_MODE(SettingsPage.GENERAL),
    DELETE_WAIT(SettingsPage.GENERAL),
    DESIGN_BACKUP(SettingsPage.APPEARANCE),
    SAVED_THEMES(SettingsPage.APPEARANCE),
    VIBRATION_STRENGTH(SettingsPage.APPEARANCE),
    COMPACT_GRID(SettingsPage.BROWSING),
    EXPANDED_GRID(SettingsPage.BROWSING),
    ALBUM_CONTENT_GRID(SettingsPage.BROWSING),
    FOLDER_MEDIA_GRID(SettingsPage.BROWSING),
    ASK_HOW_TO_SHARE(SettingsPage.SHARING),
    CLEAN_SHARED_VIDEOS(SettingsPage.SHARING),
    START_PAGE(SettingsPage.BROWSING),
    ROOT_SWIPE(SettingsPage.BROWSING),
    MEDIA_BADGES(SettingsPage.BROWSING),
    DATE_ALIGNMENT(SettingsPage.BROWSING),
    CHECK_POSITION(SettingsPage.BROWSING),
    DAY_GROUP_RADIUS(SettingsPage.BROWSING),
    TAB_SHAPE(SettingsPage.APPEARANCE),
    TILE_BORDER(SettingsPage.BROWSING),
    COLOR_STYLE(SettingsPage.APPEARANCE),
    APP_FONT(SettingsPage.APPEARANCE),
    TEXT_SIZE(SettingsPage.APPEARANCE),
    APP_CORNERS(SettingsPage.APPEARANCE),
    NAV_LABELS(SettingsPage.APPEARANCE),
    DAY_HEADER_SIZE(SettingsPage.BROWSING),
    FILE_NAMES(SettingsPage.BROWSING),
    SELECTION_HAPTICS(SettingsPage.BROWSING),
    DRAG_SCROLL_SPEED(SettingsPage.BROWSING),
    GRID_SPACING(SettingsPage.BROWSING),
    TILE_CORNERS(SettingsPage.BROWSING),
    DAY_GROUP_CORNERS(SettingsPage.BROWSING),
    DRAG_SELECT(SettingsPage.BROWSING),
    SELECTION_STYLE(SettingsPage.BROWSING),
    LAST_VIEWED_LABEL(SettingsPage.BROWSING),
    ALBUM_JUMP_BACK(SettingsPage.BROWSING),
    ALBUMS_LAYOUT(SettingsPage.BROWSING),
    ALBUMS_GRID(SettingsPage.BROWSING),
    PINNED_MARKER(SettingsPage.BROWSING),
    VIDEO_START(SettingsPage.VIEWER),
    VIDEO_RESUME(SettingsPage.VIEWER),
    SEEK_STEP(SettingsPage.VIEWER),
    VIDEO_KEEP_SCREEN_ON(SettingsPage.VIEWER),
    ANIMATED_AUTOPLAY(SettingsPage.VIEWER),
    DOUBLE_TAP_ZOOM(SettingsPage.VIEWER),
    VIEWER_SYSTEM_BARS(SettingsPage.VIEWER),
    MEMORY_PHOTO_TIME(SettingsPage.VIEWER),
    MEMORY_VIDEOS_MUTED(SettingsPage.VIEWER),
    APP_LOCK(SettingsPage.SECURITY),
    PRIVACY_EXTRAS(SettingsPage.SECURITY),
    LOCK_HIDE_PREVIEW(SettingsPage.SECURITY),
    BLOCK_SCREENSHOTS(SettingsPage.SECURITY),
    PERFORMANCE_MODE(SettingsPage.GENERAL),
    TRANSITION_STYLE(SettingsPage.APPEARANCE),
    ANIMATION_SPEED(SettingsPage.APPEARANCE),
    HIGH_REFRESH(SettingsPage.APPEARANCE),
    PURE_BLACK(SettingsPage.APPEARANCE),
    VIEWER_MAX_BRIGHTNESS(SettingsPage.VIEWER),
    VIEWER_KEEP_AWAKE(SettingsPage.VIEWER),
    VIDEO_GESTURE_BRIGHTNESS(SettingsPage.VIEWER),
    VIDEO_GESTURE_VOLUME(SettingsPage.VIEWER),
    VIDEO_DOUBLE_TAP_SEEK(SettingsPage.VIEWER),
    VIDEO_SWIPE_SEEK(SettingsPage.VIEWER),
    VIDEO_HOLD_SPEED(SettingsPage.VIEWER),
    VIDEO_LOOP(SettingsPage.VIEWER),
    VIDEO_SPEED(SettingsPage.VIEWER),
    VIDEO_HOLD_RATE(SettingsPage.VIEWER),
    VIDEO_PICTURE(SettingsPage.VIEWER),
    VIDEO_CONTROLS_TIMEOUT(SettingsPage.VIEWER),
    VIDEO_GESTURE_SENSITIVITY(SettingsPage.VIEWER),
    VIDEO_SKIP_BUTTONS(SettingsPage.VIEWER),
    VIDEO_REMAINING_TIME(SettingsPage.VIEWER),
    VIDEO_AUTO_ROTATE(SettingsPage.VIEWER),
}

@Serializable
sealed interface RouteDescriptor

@Serializable
sealed interface SecondaryRouteDescriptor : RouteDescriptor
@Serializable
@SerialName("root")
data class RootRouteDescriptor(val destination: RootDestination) : RouteDescriptor
@Serializable
@SerialName("settings")
data object SettingsRouteDescriptor : SecondaryRouteDescriptor

@Serializable
@SerialName("appearance")
data class SettingsPageRouteDescriptor(
    val target: SettingTarget? = null,
    val page: SettingsPage = target?.page ?: SettingsPage.APPEARANCE,
) : SecondaryRouteDescriptor

@Serializable
@SerialName("about")
data object AboutRouteDescriptor : SecondaryRouteDescriptor

@Serializable
@SerialName("licenses")
data object OpenSourceLicensesRouteDescriptor : SecondaryRouteDescriptor

@Serializable
@SerialName("license_details")
data class LicenseDetailsRouteDescriptor(val stableId: String) : SecondaryRouteDescriptor

@Serializable
@SerialName("diagnostics")
data object DiagnosticsRouteDescriptor : SecondaryRouteDescriptor

@Serializable
@SerialName("diagnostic_export_review")
data object DiagnosticExportReviewRouteDescriptor : SecondaryRouteDescriptor

@Serializable
@SerialName("album")
data class AlbumRouteDescriptor(val album: AlbumId) : SecondaryRouteDescriptor

@Serializable
@SerialName("folder")
data class FolderRouteDescriptor(val folder: FolderId, val fromShortcut: Boolean = false) : SecondaryRouteDescriptor

@Serializable
@SerialName("hidden")
data object HiddenRouteDescriptor : SecondaryRouteDescriptor

@Serializable
@SerialName("search")
data object SearchRouteDescriptor : SecondaryRouteDescriptor

@Serializable
@SerialName("favorites")
data object FavoritesRouteDescriptor : SecondaryRouteDescriptor

fun List<SecondaryRouteDescriptor>.isValidSecondaryRouteStack(): Boolean {
    if (size > MAX_SECONDARY_ROUTE_DEPTH) return false
    if (any { it is LicenseDetailsRouteDescriptor && (it.stableId.isBlank() || it.stableId.length > 256) }) {
        return false
    }
    if (any { it is SettingsPageRouteDescriptor && it.target != null && it.target.page != it.page }) return false
    if (isEmpty()) return true
    if (first() != SettingsRouteDescriptor) return false
    return zipWithNext().all { (parent, child) ->
        when (parent) {
            SettingsRouteDescriptor ->
                child is SettingsPageRouteDescriptor ||
                    child is AboutRouteDescriptor ||
                    child is DiagnosticsRouteDescriptor
            is SettingsPageRouteDescriptor -> false
            AboutRouteDescriptor -> child is OpenSourceLicensesRouteDescriptor || child is DiagnosticsRouteDescriptor
            OpenSourceLicensesRouteDescriptor -> child is LicenseDetailsRouteDescriptor
            is LicenseDetailsRouteDescriptor -> false
            DiagnosticsRouteDescriptor -> child is DiagnosticExportReviewRouteDescriptor
            DiagnosticExportReviewRouteDescriptor -> false
            is AlbumRouteDescriptor -> false
            is FolderRouteDescriptor -> false
            HiddenRouteDescriptor -> false
            SearchRouteDescriptor -> false
            FavoritesRouteDescriptor -> false
        }
    }
}

fun List<SecondaryRouteDescriptor>.isValidForRoot(root: RootDestination): Boolean = when {
    firstOrNull() == SearchRouteDescriptor -> root in SEARCH_ROOTS && drop(1).let { rest ->
        rest.isEmpty() || rest.singleOrNull() is AlbumRouteDescriptor || rest.singleOrNull() == FavoritesRouteDescriptor ||
            rest.isFolderChain(fromVolumeRoot = false)
    }
    SearchRouteDescriptor in this -> false
    FavoritesRouteDescriptor in this -> root == RootDestination.MEMORIES && size == 1
    firstOrNull() is FolderRouteDescriptor -> root == RootDestination.FOLDERS && isFolderChain(fromVolumeRoot = true)
    singleOrNull() is AlbumRouteDescriptor -> root == RootDestination.ALBUMS
    singleOrNull() == HiddenRouteDescriptor -> root == RootDestination.TRASH
    else -> isValidSecondaryRouteStack()
}

private fun List<SecondaryRouteDescriptor>.isFolderChain(fromVolumeRoot: Boolean): Boolean =
    isNotEmpty() && all { (it as? FolderRouteDescriptor)?.folder?.relativePath?.isNotEmpty() == true } &&
        (!fromVolumeRoot || (first() as FolderRouteDescriptor).let { it.fromShortcut || it.folder.parent == null }) &&
        drop(if (fromVolumeRoot) 1 else 0).none { (it as FolderRouteDescriptor).fromShortcut } &&
        zipWithNext().all { (parent, child) ->
            (child as FolderRouteDescriptor).folder.parent == (parent as FolderRouteDescriptor).folder
        }

private val SEARCH_ROOTS = setOf(RootDestination.TIMELINE, RootDestination.ALBUMS, RootDestination.FOLDERS)
private const val MAX_SECONDARY_ROUTE_DEPTH = 4
