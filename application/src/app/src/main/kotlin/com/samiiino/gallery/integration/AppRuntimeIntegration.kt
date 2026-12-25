package com.samiiino.gallery.integration

import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.samiiino.gallery.BuildConfig
import com.samiiino.gallery.design.GalleryRootLayoutRegion
import com.samiiino.gallery.design.GalleryPermissionScope
import com.samiiino.gallery.design.GalleryRootDestination
import com.samiiino.gallery.diagnostics.ProcessRouteCategory
import com.samiiino.gallery.diagnostics.ProcessSummaryState
import com.samiiino.gallery.domain.navigation.RootDestination
import com.samiiino.gallery.feature.browse.BrowseCallbacks
import com.samiiino.gallery.feature.browse.BrowseContent
import com.samiiino.gallery.feature.browse.BrowseLayout
import com.samiiino.gallery.feature.browse.BrowseRoot
import com.samiiino.gallery.feature.browse.BrowseScreen
import com.samiiino.gallery.feature.browse.BrowseState
import com.samiiino.gallery.feature.memories.MemoriesScreen
import com.samiiino.gallery.feature.memories.MemoriesScreenState
import com.samiiino.gallery.navigation.AboutKey
import com.samiiino.gallery.navigation.AlbumKey
import com.samiiino.gallery.navigation.FolderKey
import com.samiiino.gallery.navigation.AppNavKey
import com.samiiino.gallery.navigation.DiagnosticExportReviewKey
import com.samiiino.gallery.navigation.HiddenKey
import com.samiiino.gallery.navigation.SearchKey
import com.samiiino.gallery.navigation.FavoritesKey
import com.samiiino.gallery.navigation.DiagnosticsKey
import com.samiiino.gallery.navigation.LicenseDetailsKey
import com.samiiino.gallery.navigation.LicensesKey
import com.samiiino.gallery.navigation.RootKey
import com.samiiino.gallery.navigation.SettingsPageKey
import com.samiiino.gallery.navigation.SettingsKey


internal fun GalleryRootDestination.toRootDestination(): RootDestination = RootDestination.valueOf(name)

internal fun AppNavKey.processRouteCategory(): ProcessRouteCategory = when (this) {
    is RootKey -> when (destination) {
        RootDestination.TIMELINE -> ProcessRouteCategory.TIMELINE
        RootDestination.ALBUMS -> ProcessRouteCategory.ALBUMS
        RootDestination.FOLDERS -> ProcessRouteCategory.FOLDERS
        RootDestination.MEMORIES -> ProcessRouteCategory.MEMORIES
        RootDestination.TRASH -> ProcessRouteCategory.TRASH
    }
    is AlbumKey -> ProcessRouteCategory.ALBUMS
    is FolderKey -> ProcessRouteCategory.FOLDERS
    SettingsKey, is SettingsPageKey -> ProcessRouteCategory.SETTINGS
    AboutKey -> ProcessRouteCategory.ABOUT
    LicensesKey, is LicenseDetailsKey -> ProcessRouteCategory.LICENSES
    DiagnosticsKey, DiagnosticExportReviewKey -> ProcessRouteCategory.DIAGNOSTICS
    HiddenKey -> ProcessRouteCategory.TRASH
    SearchKey -> ProcessRouteCategory.TIMELINE
    FavoritesKey -> ProcessRouteCategory.MEMORIES
}

internal fun AppNavKey.toStageZeroProcessSummary(): ProcessSummaryState = ProcessSummaryState(
    route = processRouteCategory(),
    activeAcceptedOperationCount = 0,
    representedOperations = emptyList(),
)

@Composable
internal fun RootFeatureRoute(
    destination: RootDestination,
    deferredMediaAccessAvailable: Boolean,
    timelineContent: @Composable () -> Unit,
    albumsContent: @Composable () -> Unit = {},
    foldersContent: @Composable () -> Unit = {},
    trashContent: @Composable () -> Unit = {},
    memoriesContent: (@Composable () -> Unit)? = null,
    onRequestDeferredMediaAccess: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    layoutRegions: List<GalleryRootLayoutRegion> = emptyList(),
) {
    if (destination == RootDestination.TIMELINE) {
        timelineContent()
        return
    }
    if (destination == RootDestination.ALBUMS) {
        albumsContent()
        return
    }
    if (destination == RootDestination.FOLDERS) {
        foldersContent()
        return
    }
    if (destination == RootDestination.TRASH) {
        trashContent()
        return
    }
    if (destination == RootDestination.MEMORIES) {
        if (memoriesContent != null) {
            memoriesContent()
            return
        }
        MemoriesScreen(
            state = if (deferredMediaAccessAvailable) MemoriesScreenState.Opening else MemoriesScreenState.PermissionRequired,
            previewRenderer = { _, _ -> },
            onOpenMemory = { _, _ -> },
            onRequestAccess = onRequestDeferredMediaAccess,
            onRetry = {},
            onOpenSettings = onOpenSettings,
            modifier = modifier,
            layoutRegions = layoutRegions,
        )
        return
    }

    val root = BrowseRoot.valueOf(destination.name)
    val content: BrowseContent<Any> = if (deferredMediaAccessAvailable) {
        BrowseContent.AuthorityUnavailable
    } else {
        BrowseContent.PermissionRequired(GalleryPermissionScope.IMAGES_AND_VIDEOS)
    }
    val callbacks = remember(onRequestDeferredMediaAccess, onOpenSettings) {
        BrowseCallbacks<Any>(
            onSearch = {},
            onToggleLayout = {},
            onSortOrGroup = {},
            onOpenSettings = onOpenSettings,
            onOpenMedia = {},
            onOpenCollection = {},
            onToggleMediaSelection = {},
            onFocusChanged = {},
            onRetry = {},
            onRequestPermission = onRequestDeferredMediaAccess,
            onCancelLoading = {},
        )
    }
    BrowseScreen(
        state = BrowseState(root, BrowseLayout.GRID, content),
        callbacks = callbacks,
        modifier = modifier,
        layoutRegions = layoutRegions,
    )
}
