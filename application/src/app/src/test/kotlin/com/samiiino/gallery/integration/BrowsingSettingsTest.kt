package com.samiiino.gallery.integration

import androidx.navigation3.runtime.NavKey
import com.samiiino.gallery.domain.media.MediaKey
import com.samiiino.gallery.domain.media.MediaKind
import com.samiiino.gallery.domain.navigation.RootDestination
import com.samiiino.gallery.domain.navigation.SearchRouteDescriptor
import com.samiiino.gallery.domain.navigation.SettingsRouteDescriptor
import com.samiiino.gallery.navigation.RootKey
import com.samiiino.gallery.navigation.SettingsKey
import com.samiiino.gallery.preferences.AppChoice
import com.samiiino.gallery.preferences.AppPreferences
import com.samiiino.gallery.preferences.AppToggle
import com.samiiino.gallery.preferences.LastViewedMediaState
import com.samiiino.gallery.preferences.StartPage
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class BrowsingSettingsTest {
    private val saved = AppPreferences(selectedRoot = RootDestination.ALBUMS, secondaryRoutes = listOf(SettingsRouteDescriptor))
    private val savedStack = listOf<NavKey>(RootKey(RootDestination.ALBUMS), SettingsKey)

    private fun AppPreferences.starting(page: StartPage) = copy(choices = mapOf(AppChoice.START_PAGE to page.name))

    @Test fun `last used opens the saved stack on a fresh launch and on a restored one`() {
        assertEquals(StartPage.LAST_USED, saved.startPage)
        assertEquals(savedStack, saved.launchNavigationKeys(freshLaunch = true))
        assertEquals(savedStack, saved.launchNavigationKeys(freshLaunch = false))
        assertEquals(saved.restoredNavigationKeys(), saved.launchNavigationKeys(freshLaunch = true))
    }

    @Test fun `a fixed start page opens alone on a fresh launch whatever was saved`() {
        StartPage.entries.filter { it.root != null }.forEach { page ->
            assertEquals(listOf<NavKey>(RootKey(page.root!!)), saved.starting(page).launchNavigationKeys(freshLaunch = true))
        }
        val trash = AppPreferences(selectedRoot = RootDestination.TRASH).starting(StartPage.TIMELINE)
        assertEquals(listOf<NavKey>(RootKey(RootDestination.TIMELINE)), trash.launchNavigationKeys(freshLaunch = true))
    }

    @Test fun `a fixed start page never replaces a session being restored`() {
        StartPage.entries.forEach { page ->
            assertEquals(savedStack, saved.starting(page).launchNavigationKeys(freshLaunch = false))
        }
    }

    @Test fun `a saved search is dropped with or without a fixed start page`() {
        val search = AppPreferences(selectedRoot = RootDestination.FOLDERS, secondaryRoutes = listOf(SearchRouteDescriptor))
        assertEquals(listOf<NavKey>(RootKey(RootDestination.FOLDERS)), search.launchNavigationKeys(freshLaunch = true))
        assertEquals(listOf<NavKey>(RootKey(RootDestination.MEMORIES)),
            search.starting(StartPage.MEMORIES).launchNavigationKeys(freshLaunch = true))
    }

    @Test fun `opening on a fixed start page is saved as the new last used stack`() {
        val fixed = saved.starting(StartPage.TIMELINE)
        val request = requireNotNull(reconcileRestoredNavigation(fixed.launchNavigationKeys(freshLaunch = true), fixed))
        assertEquals(RootDestination.TIMELINE, request.selectedRoot)
        assertEquals(emptyList<Any>(), request.savedRoutes)
        assertNull(reconcileRestoredNavigation(saved.launchNavigationKeys(freshLaunch = true), saved))
        val same = AppPreferences(selectedRoot = RootDestination.TIMELINE).starting(StartPage.TIMELINE)
        assertNull(reconcileRestoredNavigation(same.launchNavigationKeys(freshLaunch = true), same))
    }

    @Test fun `root swipes follow the setting and still stop for selection and search`() {
        val on = AppPreferences()
        val off = AppPreferences(toggles = mapOf(AppToggle.ROOT_SWIPE to false))
        assertTrue(on.rootSwipesEnabled(selecting = false, searchActive = false))
        assertFalse(on.rootSwipesEnabled(selecting = true, searchActive = false))
        assertFalse(on.rootSwipesEnabled(selecting = false, searchActive = true))
        assertFalse(off.rootSwipesEnabled(selecting = false, searchActive = false))
        assertFalse(off.rootSwipesEnabled(selecting = true, searchActive = true))
    }

    @Test fun `the last viewed label follows the setting and waits for a loaded item`() {
        val key = requireNotNull(MediaKey.create("external_primary", MediaKind.IMAGE, 7).getOrNull())
        val on = AppPreferences()
        val off = AppPreferences(toggles = mapOf(AppToggle.LAST_VIEWED_LABEL to false))
        assertEquals(key, on.lastViewedLabelKey(LastViewedMediaState.Ready(key)))
        assertNull(on.lastViewedLabelKey(LastViewedMediaState.Ready(null)))
        assertNull(on.lastViewedLabelKey(LastViewedMediaState.Loading))
        assertNull(off.lastViewedLabelKey(LastViewedMediaState.Ready(key)))
    }
}
