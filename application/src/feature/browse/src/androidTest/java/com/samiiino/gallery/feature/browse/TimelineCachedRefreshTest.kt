package com.samiiino.gallery.feature.browse

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelStore
import androidx.paging.PagingData
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import arrow.core.right
import com.samiiino.gallery.domain.media.MediaAccessScope
import com.samiiino.gallery.domain.media.MediaGrant
import com.samiiino.gallery.domain.media.MediaKey
import com.samiiino.gallery.domain.media.MediaKind
import com.samiiino.gallery.domain.media.TimelineDayIndex
import com.samiiino.gallery.domain.media.TimelinePosition
import com.samiiino.gallery.domain.media.TimelineQuery
import com.samiiino.gallery.library.LibraryState
import com.samiiino.gallery.library.LibraryVisibility
import com.samiiino.gallery.library.TimelineGeneration
import com.samiiino.gallery.library.TimelineReader
import com.samiiino.gallery.library.TimelineReaderCounters
import com.samiiino.gallery.library.TimelineReaderSnapshot
import com.samiiino.gallery.library.TimelineResolvedTarget
import com.samiiino.gallery.library.TimelineTarget
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TimelineCachedRefreshTest {
    private val full = MediaAccessScope(MediaGrant.FULL, MediaGrant.FULL)
    private val visibility = LibraryVisibility(1, mapOf("external_primary" to "v1"))
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @Test
    fun routineRefreshKeepsContentWhileReplacementIsBlocked() = runBlocking {
        val library = MutableStateFlow<LibraryState>(LibraryState.Ready(full, 100, 1, visibility = visibility))
        val reader = Reader(library)
        val store = ViewModelStore()
        lateinit var model: TimelineViewModel
        instrumentation.runOnMainSync { model = TimelineViewModel(library, reader, SavedStateHandle()); store.put("timeline", model) }
        try {
            val first = withTimeout(5_000) { model.presentation.first { it.state is TimelineScreenState.Content } }
            instrumentation.runOnMainSync {
                library.value = LibraryState.Ready(full, 101, 2, visibility = visibility)
            }
            withTimeout(5_000) { reader.blocked.await() }
            assertTrue("Refresh discarded cached media", model.presentation.value.state is TimelineScreenState.Content)
            assertSame(first.pages, model.presentation.value.pages)
            reader.release.complete(Unit)
            val fresh = withTimeout(5_000) {
                model.presentation.first { (it.state as? TimelineScreenState.Content)?.presentationRevision == 2L }
            }
            assertEquals(101, (fresh.state as TimelineScreenState.Content).itemCount)
        } finally {
            reader.release.complete(Unit)
            instrumentation.runOnMainSync { store.clear() }
        }
    }

    @Test
    fun tabReturnKeepsTheSameGenerationAndConfirmedOffset() = runBlocking {
        val library = MutableStateFlow<LibraryState>(LibraryState.Ready(full, 100, 1, visibility = visibility))
        val reader = Reader(library)
        val store = ViewModelStore()
        lateinit var model: TimelineViewModel
        instrumentation.runOnMainSync { model = TimelineViewModel(library, reader, SavedStateHandle()); store.put("timeline", model) }
        try {
            val first = withTimeout(5_000) { model.presentation.first { it.state is TimelineScreenState.Content } }
            val content = first.state as TimelineScreenState.Content
            instrumentation.runOnMainSync {
                val attachment = model.routeAttached()
                val placement = requireNotNull(content.settledPlacement)
                model.acknowledgePlacementFromRoute(attachment.attachmentId, placement.placementId,
                    TimelineViewportAnchor(placement.position.position, 1, -29, content.generationIdentity,
                        placement.position.globalOrdinal))
                model.routeDetached(attachment.attachmentId)
                model.routeAttached()
                assertEquals("Tab return reopened the reader", 1, reader.opens)
                assertEquals(first.generationId, model.presentation.value.generationId)
                assertEquals(-29, (model.presentation.value.state as TimelineScreenState.Content).settledPlacement?.pixelOffset)
            }
        } finally { instrumentation.runOnMainSync { store.clear() } }
    }

    @Test
    fun changedAccessOrVolumeIdentityRetiresContentEvenWithoutAnIntermediateLoadingState() = runBlocking {
        for (unsafe in listOf(visibility.copy(accessEpoch = 2), visibility.copy(volumeVersions = emptyMap()),
            visibility.copy(volumeVersions = mapOf("external_primary" to "v2")))) {
            val library = MutableStateFlow<LibraryState>(LibraryState.Ready(full, 100, 1, visibility = visibility))
            val reader = Reader(library)
            val store = ViewModelStore()
            lateinit var model: TimelineViewModel
            instrumentation.runOnMainSync { model = TimelineViewModel(library, reader, SavedStateHandle()); store.put("timeline", model) }
            try {
                withTimeout(5_000) { model.presentation.first { it.state is TimelineScreenState.Content } }
                instrumentation.runOnMainSync { library.value = LibraryState.Ready(full, 100, 2, visibility = unsafe) }
                withTimeout(5_000) { reader.blocked.await() }
                assertFalse("Unsafe identity retained cached media", model.presentation.value.state is TimelineScreenState.Content)
            } finally {
                reader.release.complete(Unit)
                instrumentation.runOnMainSync { store.clear() }
            }
        }
    }

    @Test
    fun scrollDuringBlockedRefreshRestoresTheLatestMeasuredKey() = runBlocking {
        val library = MutableStateFlow<LibraryState>(LibraryState.Ready(full, 100, 1, visibility = visibility))
        val reader = Reader(library)
        val store = ViewModelStore()
        lateinit var model: TimelineViewModel
        instrumentation.runOnMainSync { model = TimelineViewModel(library, reader, SavedStateHandle()); store.put("timeline", model) }
        try {
            val first = withTimeout(5_000) { model.presentation.first { it.state is TimelineScreenState.Content } }.state as TimelineScreenState.Content
            instrumentation.runOnMainSync { library.value = LibraryState.Ready(full, 101, 2, visibility = visibility) }
            withTimeout(5_000) { reader.blocked.await() }
            val position = TimelinePosition(500, 1, requireNotNull(MediaKey.create("external_primary", MediaKind.IMAGE, 50).getOrNull()))
            instrumentation.runOnMainSync { model.updateViewportAnchor(TimelineViewportAnchor(position, 1, -37, first.generationIdentity, 50)) }
            reader.release.complete(Unit)
            val fresh = withTimeout(5_000) {
                model.presentation.first { (it.state as? TimelineScreenState.Content)?.presentationRevision == 2L }
            }.state as TimelineScreenState.Content
            assertEquals(position, fresh.settledPlacement?.position?.position)
            assertEquals(-37, fresh.settledPlacement?.pixelOffset)
        } finally {
            reader.release.complete(Unit)
            instrumentation.runOnMainSync { store.clear() }
        }
    }

    private class Reader(val library: MutableStateFlow<LibraryState>) : TimelineReader {
        val blocked = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        var opens = 0
        override suspend fun open(query: TimelineQuery, target: TimelineTarget): arrow.core.Either<com.samiiino.gallery.library.TimelineReaderFailure, TimelineGeneration> {
            opens++
            val state = library.value as LibraryState.Ready
            if (state.presentationRevision == 2L) { blocked.complete(Unit); release.await() }
            val snapshot = TimelineReaderSnapshot(query, state.presentationRevision, state.itemCount)
            val position = (target as? TimelineTarget.Media)?.fallbackPosition ?: TimelinePosition(1_000, 1, requireNotNull(MediaKey.create("external_primary", MediaKind.IMAGE, 1).getOrNull()))
            return TimelineGeneration(snapshot, TimelineResolvedTarget(position, 0, snapshot), flowOf(PagingData.empty())).right()
        }
        override suspend fun prepareNavigation(query: TimelineQuery) = TimelineDayIndex.Builder(
            (library.value as LibraryState.Ready).presentationRevision, query.dayZoneId,
        ).apply { append(0, (library.value as LibraryState.Ready).itemCount) }.build().right()
        override fun counters() = TimelineReaderCounters(0, 0, 0, 0, 0, 0, 0, 0, 0)
    }
}
