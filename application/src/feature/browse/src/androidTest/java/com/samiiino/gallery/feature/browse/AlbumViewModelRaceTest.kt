package com.samiiino.gallery.feature.browse

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelStore
import androidx.paging.PagingData
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import arrow.core.right
import arrow.core.left
import com.samiiino.gallery.domain.media.AlbumId
import com.samiiino.gallery.domain.media.MediaAccessScope
import com.samiiino.gallery.domain.media.MediaGrant
import com.samiiino.gallery.domain.media.MediaKey
import com.samiiino.gallery.domain.media.MediaKind
import com.samiiino.gallery.domain.media.MediaTile
import com.samiiino.gallery.domain.media.TimelinePosition
import com.samiiino.gallery.library.AlbumCatalogGeneration
import com.samiiino.gallery.library.AlbumCatalogItem
import com.samiiino.gallery.library.AlbumCatalogTarget
import com.samiiino.gallery.library.AlbumContentGeneration
import com.samiiino.gallery.library.AlbumContentTarget
import com.samiiino.gallery.library.AlbumReader
import com.samiiino.gallery.library.AlbumSummary
import com.samiiino.gallery.library.LibraryState
import com.samiiino.gallery.library.LibraryVisibility
import com.samiiino.gallery.library.AlbumReaderFailure
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AlbumViewModelRaceTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @Test
    fun catalogRetiresChangedGenerationBeforeReadAndCancelledReadCannotReturn() = runBlocking {
        val library = MutableStateFlow<LibraryState>(ready(1))
        val reader = DelayedReader()
        val store = ViewModelStore()
        lateinit var model: AlbumsViewModel
        onMain {
            model = AlbumsViewModel(library, reader, SavedStateHandle())
            store.put("albums", model)
        }
        val installed = CopyOnWriteArrayList<Long>()
        val observations = launch {
            model.presentation.collect { presentation ->
                (presentation.state as? AlbumsScreenState.Content)
                    ?.identity?.presentationRevision?.let(installed::add)
            }
        }
        try {
            awaitCatalog(model, 1)
            reader.revision = 2
            reader.blockRevision = 2
            library.value = ready(2)
            reader.catalogStarted.await()
            assertEquals(AlbumsScreenState.Opening, model.presentation.value.state)

            reader.revision = 3
            library.value = ready(3)
            reader.releaseCatalog.complete(Unit)
            awaitCatalog(model, 3)

            assertTrue(2L !in installed)
            assertEquals(3L, (model.presentation.value.state as AlbumsScreenState.Content)
                .identity.presentationRevision)
        } finally {
            observations.cancelAndJoin()
            onMain { store.clear() }
        }
    }

    private suspend fun awaitCatalog(model: AlbumsViewModel, revision: Long) = withTimeout(5_000) {
        model.presentation.first {
            (it.state as? AlbumsScreenState.Content)?.identity?.presentationRevision == revision
        }
    }

    @Test
    fun ordinaryRefreshRetainsCatalogAndItsMeasuredAnchorUntilReplacementIsReady() = runBlocking {
        val visibility = LibraryVisibility(1, mapOf("external_primary" to "v1"))
        val library = MutableStateFlow<LibraryState>(ready(1).copy(visibility = visibility))
        val reader = DelayedReader()
        val store = ViewModelStore()
        lateinit var model: AlbumsViewModel
        onMain {
            model = AlbumsViewModel(library, reader, SavedStateHandle())
            store.put("retained-catalog", model)
        }
        try {
            val before = awaitCatalog(model, 1)
            val content = before.state as AlbumsScreenState.Content
            onMain { model.updateAnchor(content.resolvedAnchor.copy(pixelOffset = -27)) }
            reader.revision = 2
            reader.blockRevision = 2
            library.value = ready(2).copy(visibility = visibility)
            withTimeout(5_000) { reader.catalogStarted.await() }
            val pending = model.presentation.value.state as AlbumsScreenState.Content
            assertEquals(content.identity, pending.identity)
            assertTrue(pending.catalogOutdated)
            assertTrue(pending.refreshing)
            assertSame(before.pages, model.presentation.value.pages)
            onMain { model.updateAnchor(pending.resolvedAnchor.copy(pixelOffset = -41)) }
            reader.releaseCatalog.complete(Unit)
            val after = awaitCatalog(model, 2).state as AlbumsScreenState.Content
            assertEquals(ALBUM, after.resolvedAnchor.album)
            assertEquals(-41, after.resolvedAnchor.pixelOffset)
            assertFalse(after.catalogOutdated)
        } finally {
            reader.releaseCatalog.complete(Unit)
            onMain { store.clear() }
        }
    }

    @Test
    fun catalogAtItsStartReopensAtTheStartSoNewAlbumsAboveItAreShown() = runBlocking {
        val library = MutableStateFlow<LibraryState>(ready(1))
        val reader = DelayedReader()
        val store = ViewModelStore()
        lateinit var model: AlbumsViewModel
        onMain {
            model = AlbumsViewModel(library, reader, SavedStateHandle())
            store.put("start-catalog", model)
        }
        try {
            val content = awaitCatalog(model, 1).state as AlbumsScreenState.Content
            onMain { model.updateAnchor(content.resolvedAnchor.copy(pixelOffset = 0)) }
            reader.revision = 2
            library.value = ready(2)
            awaitCatalog(model, 2)
            assertEquals(null, reader.catalogTargets.last())
            val reopened = model.presentation.value.state as AlbumsScreenState.Content
            onMain { model.updateAnchor(reopened.resolvedAnchor.copy(pixelOffset = -27)) }
            reader.revision = 3
            library.value = ready(3)
            awaitCatalog(model, 3)
            assertEquals(ALBUM, reader.catalogTargets.last()?.album)
        } finally {
            onMain { store.clear() }
        }
    }

    @Test
    fun changedVisibilityRetiresCachedCardsEvenWhenBootstrapEmissionWasMissed() = runBlocking {
        val initial = LibraryVisibility(1, mapOf("external_primary" to "v1", "card" to "v1"))
        for (changed in listOf(
            initial.copy(accessEpoch = 2),
            initial.copy(volumeVersions = mapOf("external_primary" to "v1")),
            initial.copy(volumeVersions = mapOf("external_primary" to "v2", "card" to "v1")),
        )) {
            val library = MutableStateFlow<LibraryState>(ready(1).copy(visibility = initial))
            val reader = DelayedReader()
            val store = ViewModelStore()
            lateinit var model: AlbumsViewModel
            onMain {
                model = AlbumsViewModel(library, reader, SavedStateHandle())
                store.put("unsafe-catalog", model)
            }
            try {
                awaitCatalog(model, 1)
                reader.revision = 2
                reader.blockRevision = 2
                library.value = ready(2).copy(visibility = changed)
                withTimeout(5_000) { reader.catalogStarted.await() }
                assertEquals(AlbumsScreenState.Opening, model.presentation.value.state)
                reader.releaseCatalog.complete(Unit)
                assertEquals(changed, (awaitCatalog(model, 2).state as AlbumsScreenState.Content).visibility)
            } finally {
                reader.releaseCatalog.complete(Unit)
                onMain { store.clear() }
            }
        }
    }

    @Test
    fun failedReplacementKeepsAuthorizedCardsAndExplicitRetryReopensTheCatalog() = runBlocking {
        val visibility = LibraryVisibility(1, mapOf("external_primary" to "v1"))
        val library = MutableStateFlow<LibraryState>(ready(1).copy(visibility = visibility))
        val reader = DelayedReader()
        val store = ViewModelStore()
        lateinit var model: AlbumsViewModel
        onMain {
            model = AlbumsViewModel(library, reader, SavedStateHandle())
            store.put("retry-catalog", model)
        }
        try {
            val before = awaitCatalog(model, 1)
            reader.revision = 2
            reader.catalogFailure = AlbumReaderFailure.DATABASE_BUSY
            library.value = ready(2).copy(visibility = visibility)
            withTimeout(5_000) {
                model.presentation.first { (it.state as? AlbumsScreenState.Content)?.refreshFailed == true }
            }
            val failed = model.presentation.value.state as AlbumsScreenState.Content
            assertEquals(1L, failed.identity.presentationRevision)
            assertFalse(failed.refreshing)
            assertSame(before.pages, model.presentation.value.pages)
            reader.catalogFailure = null
            onMain { model.retry() }
            assertFalse((awaitCatalog(model, 2).state as AlbumsScreenState.Content).refreshFailed)
        } finally {
            onMain { store.clear() }
        }
    }

    private fun onMain(block: () -> Unit) = instrumentation.runOnMainSync(block)

    private class DelayedReader : AlbumReader {
        @Volatile var revision = 1L
        @Volatile var blockRevision: Long? = null
        val catalogStarted = CompletableDeferred<Unit>()
        val releaseCatalog = CompletableDeferred<Unit>()
        val detailStarted = CompletableDeferred<Unit>()
        val releaseDetail = CompletableDeferred<Unit>()
        val albumTargets = CopyOnWriteArrayList<AlbumContentTarget>()
        val albumReturns = MutableStateFlow(0)
        val catalogCalls = AtomicInteger()
        val catalogTargets = CopyOnWriteArrayList<AlbumCatalogTarget?>()
        @Volatile var catalogFailure: AlbumReaderFailure? = null
        @Volatile var albumFailure: AlbumReaderFailure? = null

        override suspend fun catalogAlbumIds(revision: Long) =
            if (revision == this.revision) listOf(ALBUM).right() else AlbumReaderFailure.STALE_GENERATION.left()

        override suspend fun albumDays(album: AlbumId, timeZoneId: String, field: com.samiiino.gallery.domain.media.MediaSortField) =
            com.samiiino.gallery.domain.media.TimelineDayIndex.Builder(revision, timeZoneId).apply {
                check(album == ALBUM)
                append(java.time.Instant.ofEpochMilli(POSITION.timelineInstant).atZone(java.time.ZoneId.of(timeZoneId))
                    .toLocalDate().toEpochDay(), 1)
            }.build().right()

        override suspend fun openCatalog(target: AlbumCatalogTarget?) = run {
            catalogCalls.incrementAndGet()
            catalogTargets += target
            catalogFailure?.let { return@run it.left() }
            val captured = revision
            if (captured == blockRevision) awaitIgnoringCancellation(catalogStarted, releaseCatalog)
            AlbumCatalogGeneration(
                captured,
                1,
                AlbumCatalogItem(AlbumSummary(ALBUM, 1, 1_000, false, TILE), 0, captured),
                flowOf(PagingData.empty()),
            ).right()
        }

        override suspend fun openAlbum(
            album: AlbumId,
            timeZoneId: String,
            target: AlbumContentTarget,
            direction: com.samiiino.gallery.domain.media.TimelineDirection,
            field: com.samiiino.gallery.domain.media.MediaSortField,
        ) = run {
            albumTargets += target
            val captured = revision
            if (captured == blockRevision) awaitIgnoringCancellation(detailStarted, releaseDetail)
            val failure = albumFailure
            albumReturns.value++
            failure?.let { return@run it.left() }
            AlbumContentGeneration(
                album,
                timeZoneId,
                captured,
                1,
                com.samiiino.gallery.library.AlbumResolvedMedia(POSITION, 0),
                flowOf(PagingData.empty()),
            ).right()
        }

        private suspend fun awaitIgnoringCancellation(
            started: CompletableDeferred<Unit>,
            release: CompletableDeferred<Unit>,
        ) {
            started.complete(Unit)
            try {
                release.await()
            } catch (_: CancellationException) {
                withContext(NonCancellable) { release.await() }
            }
        }
    }

    private companion object {
        val FULL = MediaAccessScope(MediaGrant.FULL, MediaGrant.FULL)
        val VISIBILITY = LibraryVisibility(1, mapOf("external_primary" to "v1"))
        val ALBUM = AlbumId("external_primary", "Pictures/Trips/")
        val KEY = requireNotNull(MediaKey.create("external_primary", MediaKind.IMAGE, 1).getOrNull())
        val POSITION = TimelinePosition(1_000, 1, KEY)
        val TILE = MediaTile(
            KEY,
            "one.jpg",
            "image/jpeg",
            10,
            10,
            0,
            1_000,
            1,
            1,
            1,
        )

        fun ready(revision: Long) = LibraryState.Ready(FULL, 1, revision)
    }
}
