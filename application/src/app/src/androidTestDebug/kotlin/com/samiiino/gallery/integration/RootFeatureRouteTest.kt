package com.samiiino.gallery.integration

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.paging.PagingData
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.samiiino.gallery.design.GalleryTheme
import com.samiiino.gallery.design.R as DesignR
import com.samiiino.gallery.domain.media.MediaAccessScope
import com.samiiino.gallery.domain.media.MediaGrant
import com.samiiino.gallery.domain.navigation.RootDestination
import com.samiiino.gallery.preferences.TimelineGridColumnChoice
import com.samiiino.gallery.preferences.TimelineGridProfile
import com.samiiino.gallery.feature.browse.R as BrowseR
import com.samiiino.gallery.feature.browse.TimelineCallbacks
import com.samiiino.gallery.feature.browse.TimelineEmptyReason
import com.samiiino.gallery.feature.browse.TimelineGridConfiguration
import com.samiiino.gallery.feature.browse.TimelineGridPreferenceWriteResult
import com.samiiino.gallery.feature.browse.TimelinePreview
import com.samiiino.gallery.feature.browse.TimelinePagingItem
import com.samiiino.gallery.feature.browse.TimelineScreenState
import com.samiiino.gallery.feature.browse.BrowseCallbacks
import com.samiiino.gallery.feature.browse.BrowseContent
import com.samiiino.gallery.feature.browse.BrowseLayout
import com.samiiino.gallery.feature.browse.BrowseRoot
import com.samiiino.gallery.feature.browse.BrowseScreen
import com.samiiino.gallery.feature.browse.BrowseState
import com.samiiino.gallery.feature.memories.R as MemoriesR
import com.samiiino.gallery.media.PreviewPrefetchLifecycle
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RootFeatureRouteTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun everyDeniedRootShowsItsTitleAndDispatchesPermissionAndSettings() {
        val destination = mutableStateOf(RootDestination.TIMELINE)
        val requests = AtomicInteger()
        val settingsRequests = AtomicInteger()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val titleResources = mapOf(
            RootDestination.TIMELINE to BrowseR.string.browse_title_timeline,
            RootDestination.ALBUMS to BrowseR.string.browse_title_albums,
            RootDestination.FOLDERS to BrowseR.string.browse_title_folders,
            RootDestination.MEMORIES to MemoriesR.string.memories_title,
            RootDestination.TRASH to BrowseR.string.browse_title_trash,
        )
        val deniedBrowse: @Composable (BrowseRoot) -> Unit = { root ->
            BrowseScreen(
                BrowseState<Any>(
                    root,
                    BrowseLayout.GRID,
                    BrowseContent.PermissionRequired(com.samiiino.gallery.design.GalleryPermissionScope.IMAGES_AND_VIDEOS),
                ),
                BrowseCallbacks(
                    {}, {}, {}, { settingsRequests.incrementAndGet() }, {}, {}, {}, {}, {},
                    { requests.incrementAndGet() }, {},
                ),
            )
        }
        compose.setContent {
            val items = remember { flowOf(PagingData.empty<TimelinePagingItem>()) }
                .collectAsLazyPagingItems()
            GalleryTheme {
                RootFeatureRoute(
                    destination = destination.value,
                    deferredMediaAccessAvailable = false,
                    timelineContent = {
                        com.samiiino.gallery.feature.browse.TimelineScreen(
                            TimelineScreenState.PermissionRequired(DENIED),
                            items,
                            null,
                            GRID,
                            callbacks(
                                request = { requests.incrementAndGet() },
                                settings = { settingsRequests.incrementAndGet() },
                            ),
                            EMPTY_PREVIEW,
                            EMPTY_PREFETCH,
                        )
                    },
                    albumsContent = { deniedBrowse(BrowseRoot.ALBUMS) },
                    foldersContent = { deniedBrowse(BrowseRoot.FOLDERS) },
                    trashContent = { deniedBrowse(BrowseRoot.TRASH) },
                    onRequestDeferredMediaAccess = { requests.incrementAndGet() },
                    onOpenSettings = { settingsRequests.incrementAndGet() },
                )
            }
        }

        titleResources.forEach { (root, titleResource) ->
            compose.runOnIdle { destination.value = root }
            compose.onNodeWithText(context.getString(titleResource)).assertIsDisplayed()
            compose.onNodeWithText(context.getString(DesignR.string.design_permission_action)).performClick()
            compose.onNodeWithContentDescription(context.getString(DesignR.string.design_settings)).performClick()
        }
        assertEquals(titleResources.size, requests.get())
        assertEquals(titleResources.size, settingsRequests.get())
    }

    @Test
    fun timelineRendersAuthoritativeBootstrapEmptyAndUnavailableStates() {
        val state = mutableStateOf<TimelineScreenState>(TimelineScreenState.Bootstrapping)
        val retries = AtomicInteger()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        compose.setContent {
            val items = remember { flowOf(PagingData.empty<TimelinePagingItem>()) }
                .collectAsLazyPagingItems()
            GalleryTheme {
                RootFeatureRoute(
                    destination = RootDestination.TIMELINE,
                    deferredMediaAccessAvailable = true,
                    timelineContent = {
                        com.samiiino.gallery.feature.browse.TimelineScreen(
                            state.value,
                            items,
                            null,
                            GRID,
                            callbacks(retry = { retries.incrementAndGet() }),
                            EMPTY_PREVIEW,
                            EMPTY_PREFETCH,
                        )
                    },
                    onRequestDeferredMediaAccess = {},
                    onOpenSettings = {},
                )
            }
        }

        compose.onNodeWithText(context.getString(BrowseR.string.browse_title_timeline)).assertIsDisplayed()
        compose.onNodeWithText(context.getString(BrowseR.string.browse_empty_library_message)).assertDoesNotExist()
        compose.runOnIdle {
            state.value = TimelineScreenState.Empty(TimelineEmptyReason.NO_ACCESSIBLE_MEDIA, FULL)
        }
        compose.onNodeWithText(context.getString(BrowseR.string.browse_empty_library_message)).assertIsDisplayed()
        compose.runOnIdle { state.value = TimelineScreenState.Unavailable }
        compose.onNodeWithText(context.getString(BrowseR.string.browse_timeline_unavailable_title)).assertIsDisplayed()
        compose.onNodeWithText(context.getString(DesignR.string.design_retry)).performClick()
        assertEquals(1, retries.get())
    }

    @Test
    fun grantedDeferredRootsRemainUnavailableRatherThanFabricatingContent() {
        val destination = mutableStateOf(RootDestination.ALBUMS)
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val roots = listOf(
            RootDestination.ALBUMS,
            RootDestination.FOLDERS,
            RootDestination.MEMORIES,
            RootDestination.TRASH,
        )
        compose.setContent {
            GalleryTheme {
                RootFeatureRoute(
                    destination = destination.value,
                    deferredMediaAccessAvailable = true,
                    timelineContent = {},
                    onRequestDeferredMediaAccess = {},
                    onOpenSettings = {},
                )
            }
        }
        roots.forEach { root ->
            compose.runOnIdle { destination.value = root }
            compose.onNodeWithText(context.getString(DesignR.string.design_permission_action)).assertDoesNotExist()
            compose.onNodeWithText(context.getString(BrowseR.string.browse_empty_library_title)).assertDoesNotExist()
            compose.onNodeWithText(context.getString(BrowseR.string.browse_empty_trash_title)).assertDoesNotExist()
            compose.onNodeWithText(context.getString(MemoriesR.string.memories_empty_title)).assertDoesNotExist()
        }
    }

    @Test
    fun memoriesRouteContentReplacesThePlaceholder() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        compose.setContent {
            GalleryTheme {
                RootFeatureRoute(
                    destination = RootDestination.MEMORIES,
                    deferredMediaAccessAvailable = false,
                    timelineContent = {},
                    memoriesContent = { Text("memories-route") },
                    onRequestDeferredMediaAccess = {},
                    onOpenSettings = {},
                )
            }
        }

        compose.onNodeWithText("memories-route").assertIsDisplayed()
        compose.onNodeWithText(context.getString(DesignR.string.design_permission_action)).assertDoesNotExist()
    }

    private fun callbacks(
        request: () -> Unit = {},
        retry: () -> Unit = {},
        settings: () -> Unit = {},
    ) = TimelineCallbacks(
        onRequestAccess = request,
        onChangeAccess = request,
        onRetry = retry,
        onOpenSettings = settings,
        onGridColumnsChanged = { _, _ -> TimelineGridPreferenceWriteResult.SAVED },
        onNavigationRequested = { it },
        onReflowRequested = { false },
        onViewportAnchorChanged = {},
        onPlacementAcknowledged = { _, _ -> },
        onPlacementRejected = {},
    )

    private companion object {
        val EMPTY_PREFETCH = PreviewPrefetchLifecycle { _, _ -> }
        val GRID = TimelineGridConfiguration(
            TimelineGridProfile.COMPACT,
            TimelineGridColumnChoice.AUTOMATIC,
        )
        val DENIED = MediaAccessScope(MediaGrant.DENIED, MediaGrant.DENIED)
        val FULL = MediaAccessScope(MediaGrant.FULL, MediaGrant.FULL)
        val EMPTY_PREVIEW = TimelinePreview { _, _, _, _, _ -> }
    }
}
