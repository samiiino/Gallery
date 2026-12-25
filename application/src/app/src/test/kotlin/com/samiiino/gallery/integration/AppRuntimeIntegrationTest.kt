package com.samiiino.gallery.integration

import com.samiiino.gallery.design.GalleryRootDestination
import com.samiiino.gallery.diagnostics.ProcessRouteCategory
import com.samiiino.gallery.domain.media.AlbumId
import com.samiiino.gallery.domain.media.FolderId
import com.samiiino.gallery.domain.navigation.RootDestination
import com.samiiino.gallery.navigation.AboutKey
import com.samiiino.gallery.navigation.AlbumKey
import com.samiiino.gallery.navigation.DiagnosticExportReviewKey
import com.samiiino.gallery.navigation.DiagnosticsKey
import com.samiiino.gallery.navigation.FavoritesKey
import com.samiiino.gallery.navigation.FolderKey
import com.samiiino.gallery.navigation.HiddenKey
import com.samiiino.gallery.navigation.LicenseDetailsKey
import com.samiiino.gallery.navigation.LicensesKey
import com.samiiino.gallery.navigation.RootKey
import com.samiiino.gallery.navigation.SettingsPageKey
import com.samiiino.gallery.navigation.SettingsKey
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class AppRuntimeIntegrationTest {
    @Test
    fun `every live route maps to its process summary category with zero operations`() {
        val routes = mapOf(
            RootKey(RootDestination.TIMELINE) to ProcessRouteCategory.TIMELINE,
            RootKey(RootDestination.ALBUMS) to ProcessRouteCategory.ALBUMS,
            RootKey(RootDestination.FOLDERS) to ProcessRouteCategory.FOLDERS,
            RootKey(RootDestination.MEMORIES) to ProcessRouteCategory.MEMORIES,
            RootKey(RootDestination.TRASH) to ProcessRouteCategory.TRASH,
            AlbumKey(AlbumId("external_primary", "DCIM/Camera/")) to ProcessRouteCategory.ALBUMS,
            FolderKey(FolderId("external_primary", "DCIM/")) to ProcessRouteCategory.FOLDERS,
            HiddenKey to ProcessRouteCategory.TRASH,
            FavoritesKey to ProcessRouteCategory.MEMORIES,
            SettingsKey to ProcessRouteCategory.SETTINGS,
            SettingsPageKey() to ProcessRouteCategory.SETTINGS,
            AboutKey to ProcessRouteCategory.ABOUT,
            LicensesKey to ProcessRouteCategory.LICENSES,
            LicenseDetailsKey("license") to ProcessRouteCategory.LICENSES,
            DiagnosticsKey to ProcessRouteCategory.DIAGNOSTICS,
            DiagnosticExportReviewKey to ProcessRouteCategory.DIAGNOSTICS,
            com.samiiino.gallery.navigation.SearchKey to ProcessRouteCategory.TIMELINE,
        )

        routes.forEach { (route, expectedCategory) ->
            val summary = route.toStageZeroProcessSummary()
            assertEquals(expectedCategory, summary.route)
            assertEquals(0, summary.activeAcceptedOperationCount)
            assertTrue(summary.representedOperations.isEmpty())
        }
    }

    @Test
    fun `root navigation dispatch maps every UI destination to its domain route`() {
        GalleryRootDestination.entries.forEach { selected ->
            assertEquals(RootDestination.valueOf(selected.name), selected.toRootDestination())
        }
    }

}
