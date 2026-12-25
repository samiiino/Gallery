package com.samiiino.gallery.feature.viewer

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.SavedStateHandle
import arrow.core.Either
import arrow.core.right
import com.samiiino.gallery.domain.media.AlbumId
import com.samiiino.gallery.domain.media.MediaCollection
import com.samiiino.gallery.domain.media.MediaCollectionMembership
import com.samiiino.gallery.domain.media.MediaKey
import com.samiiino.gallery.domain.media.MediaKind
import com.samiiino.gallery.domain.media.MediaTile
import com.samiiino.gallery.domain.media.MediaViewingRequest
import com.samiiino.gallery.domain.media.TimelineDirection
import com.samiiino.gallery.domain.media.TimelinePosition
import com.samiiino.gallery.library.HiddenAlbumContent
import com.samiiino.gallery.library.HiddenContent
import com.samiiino.gallery.library.HiddenMedia
import com.samiiino.gallery.library.TimelineReaderFailure
import com.samiiino.gallery.library.ViewerReader
import com.samiiino.gallery.library.ViewerWindow
import com.samiiino.gallery.media.PreviewLoader
import com.samiiino.gallery.media.VideoResumePolicy
import com.samiiino.gallery.media.VideoSessionEngine
import com.samiiino.gallery.media.ViewerFrame
import com.samiiino.gallery.media.ViewerMediaFailure
import com.samiiino.gallery.media.ViewerVideoState
import com.samiiino.gallery.preferences.AppChoice
import com.samiiino.gallery.preferences.AppPreferences
import com.samiiino.gallery.preferences.AppToggle
import com.samiiino.gallery.preferences.DoubleTapZoom
import com.samiiino.gallery.preferences.PreferenceFailureCode
import com.samiiino.gallery.preferences.PreferenceLoadState
import com.samiiino.gallery.preferences.PreferenceReadFailure
import com.samiiino.gallery.preferences.PreferenceStore
import com.samiiino.gallery.preferences.SeekStep
import com.samiiino.gallery.preferences.VideoResume
import com.samiiino.gallery.preferences.VideoStart
import com.samiiino.gallery.domain.diagnostics.DiagnosticId
import java.io.File
import java.nio.file.Path
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

@OptIn(ExperimentalCoroutinesApi::class)
class ViewerSettingsLoadingTest {
    private val clip = MediaTile(MediaKey.create("external_primary", MediaKind.VIDEO, 1).getOrNull()!!,
        "clip.mp4", "video/mp4", 20, 30, 0, 1_700_000_000_000, 1_700_000_000_000, 1, 100)
    private val video = RecordingVideo()
    private var creations = 0
    private val chosen = AppPreferences(choices = mapOf(AppChoice.VIDEO_START to VideoStart.AUTOPLAY_MUTED.name,
        AppChoice.VIDEO_RESUME to VideoResume.RESTART.name))
    private val dispatcher = UnconfinedTestDispatcher()
    @TempDir lateinit var directory: Path
    private val positionsFile get() = File(directory.toFile(), "viewer-video-positions")

    @BeforeEach fun mainDispatcher() { Dispatchers.setMain(dispatcher) }
    @AfterEach fun resetDispatcher() { Dispatchers.resetMain() }

    @Test fun `stored settings govern the first video of a session`() {
        val model = model(Tips(chosen))
        model.setForeground(true)
        model.open(request())
        assertEquals(VideoStart.AUTOPLAY_MUTED, model.settings.value.videoStart)
        assertEquals(listOf(VideoResumePolicy.RESTART), video.policies)
        assertTrue(video.state.value.muted)
        assertTrue(video.state.value.playWhenReady)
        model.toggleMute()
        assertFalse(video.state.value.muted)
        model.close()
    }

    @Test fun `no video is selected before the stored settings are known`() {
        val loading = MutableStateFlow<PreferenceLoadState>(PreferenceLoadState.Loading)
        val model = model(object : PreferenceStore by Tips() { override val state: Flow<PreferenceLoadState> = loading })
        model.setForeground(true)
        model.open(request())
        assertEquals(0, creations)
        assertFalse(model.state.value.confirmed)
        loading.value = PreferenceLoadState.Ready(chosen)
        assertEquals(1, creations)
        assertTrue(model.state.value.confirmed)
        assertEquals(listOf(VideoResumePolicy.RESTART), video.policies)
        assertTrue(video.state.value.playWhenReady)
        model.close()
    }

    @Test fun `unreadable settings fall back to the defaults instead of blocking the viewer`() {
        positionsFile.writeText("saved 12000\n")
        video.onPolicy = { if (it != VideoResumePolicy.REMEMBER) positionsFile.delete() }
        val failed = PreferenceLoadState.Failed(PreferenceReadFailure(PreferenceFailureCode.STORAGE_UNAVAILABLE, DiagnosticId.create("diagnostic_1").getOrNull()!!))
        val model = model(object : PreferenceStore by Tips() { override val state: Flow<PreferenceLoadState> = flowOf(failed) })
        model.setForeground(true)
        model.open(request())
        assertEquals(ViewerSettings(), model.settings.value)
        assertTrue(model.state.value.confirmed)
        assertTrue(video.policies.isEmpty())
        assertTrue(positionsFile.exists())
        assertFalse(video.state.value.playWhenReady)
        model.close()
    }

    @Test fun `a ready preference applies resume policy at once`() {
        val untilExit = AppPreferences(choices = mapOf(AppChoice.VIDEO_RESUME to VideoResume.UNTIL_EXIT.name))
        val model = model(Tips(untilExit))
        model.setForeground(true)
        model.open(request())
        assertEquals(listOf(VideoResumePolicy.UNTIL_EXIT), video.policies)
        assertTrue(model.state.value.confirmed)
        model.close()
    }

    @Test fun `a late ready preference applies settings without reopening the current video`() {
        positionsFile.writeText("saved 12000\n")
        video.onPolicy = { if (it != VideoResumePolicy.REMEMBER) positionsFile.delete() }
        val loading = MutableStateFlow<PreferenceLoadState>(PreferenceLoadState.Loading)
        val store = object : PreferenceStore by Tips() { override val state: Flow<PreferenceLoadState> = loading }
        val late = AppPreferences(
            toggles = mapOf(AppToggle.VIEWER_SYSTEM_BARS to true, AppToggle.VIDEO_KEEP_SCREEN_ON to false,
                AppToggle.ANIMATED_AUTOPLAY to false, AppToggle.DOUBLE_TAP_STEPS to false),
            choices = mapOf(AppChoice.VIDEO_START to VideoStart.AUTOPLAY_MUTED.name,
                AppChoice.VIDEO_RESUME to VideoResume.REMEMBER.name, AppChoice.DOUBLE_TAP_ZOOM to DoubleTapZoom.X4.name,
                AppChoice.SEEK_STEP to SeekStep.S15.name),
        )
        val model = model(store)
        model.setForeground(true)
        model.open(request())
        dispatcher.scheduler.advanceTimeBy(2_000)
        assertEquals(1, creations)
        assertTrue(video.policies.isEmpty())
        assertTrue(positionsFile.exists())
        assertEquals(0, video.playToggles)
        loading.value = PreferenceLoadState.Ready(late)
        dispatcher.scheduler.runCurrent()
        assertEquals(late.viewerSettings(), model.settings.value)
        assertEquals(listOf(VideoResumePolicy.REMEMBER), video.policies)
        assertTrue(positionsFile.exists())
        assertEquals(1, video.selections.size)
        assertEquals(1, video.playToggles)
        assertTrue(video.state.value.playWhenReady)
        assertTrue(video.state.value.muted)
        model.close()
    }

    @Test fun `a viewer without a preference store keeps the defaults`() {
        val model = model(null)
        model.setForeground(true)
        model.open(request())
        assertTrue(model.state.value.confirmed)
        assertEquals(0, video.playToggles)
        model.close()
    }

    private fun request() =
        MediaViewingRequest(MediaCollection(MediaCollectionMembership.Timeline, TimelineDirection.NEWEST_FIRST), clip)

    private fun model(store: PreferenceStore?) = ViewerViewModel(SavedStateHandle(), Reader(), NoHidden,
        { creations++; video }, { error("No animation") }, Previews, { null }, store)

    private inner class Reader : ViewerReader {
        override fun observe(collection: MediaCollection, anchor: TimelinePosition): Flow<Either<TimelineReaderFailure, ViewerWindow>> =
            flowOf(ViewerWindow(emptyList(), clip, emptyList(), 0, 1, 1).right())
    }

    private class RecordingVideo : VideoSessionEngine {
        override val state = MutableStateFlow(ViewerVideoState())
        val policies = mutableListOf<VideoResumePolicy>()
        val selections = mutableListOf<MediaTile?>()
        var playToggles = 0
        var onPolicy: (VideoResumePolicy) -> Unit = {}
        private var foreground = false
        override fun setResumePolicy(policy: VideoResumePolicy) { policies += policy; onPolicy(policy) }
        override fun select(source: MediaTile?) {
            selections += source
            if (source?.key != state.value.key) state.value = ViewerVideoState(key = source?.key, muted = state.value.muted)
        }
        override fun setForeground(active: Boolean) { foreground = active; if (!active) pause() }
        override fun pause() { state.value = state.value.copy(playing = false, playWhenReady = false) }
        override fun togglePlayback() {
            if (!foreground) return
            playToggles++
            val playing = !state.value.playWhenReady
            state.value = state.value.copy(playing = playing, playWhenReady = playing, playbackRequested = true)
        }
        override fun toggleMute() { state.value = state.value.copy(muted = !state.value.muted) }
        override fun close() = Unit
        override fun trimMemory() = Unit
        override fun seek(position: Long) = Unit
        override fun sample() = Unit
        @Composable override fun Surface(modifier: Modifier, shutter: @Composable () -> Unit) = Unit
    }

    private object NoHidden : HiddenMedia {
        override suspend fun hide(keys: Collection<MediaKey>) = 0
        override suspend fun unhide(keys: Collection<MediaKey>) = 0
        override suspend fun hideAlbum(album: AlbumId) = 0
        override suspend fun unhideAlbum(album: AlbumId) = 0
        override suspend fun prune() = 0
        override fun observe(): Flow<Either<TimelineReaderFailure, HiddenContent>> = emptyFlow()
        override fun observeAlbum(album: AlbumId): Flow<Either<TimelineReaderFailure, HiddenAlbumContent>> = flowOf()
    }

    private object Previews : PreviewLoader {
        override fun cached(source: MediaTile, width: Int, height: Int): ViewerFrame? = null
        override suspend fun prepare(source: MediaTile, width: Int, height: Int): Either<ViewerMediaFailure, ViewerFrame> =
            awaitCancellation()
        override fun offerOpening(frame: ViewerFrame): String = error("Not browser admission")
        override fun takeOpening(id: String?, source: MediaTile): ViewerFrame? = null
        override fun discardOpening(id: String?) = Unit
        @Composable override fun Fit(frame: ViewerFrame, modifier: Modifier) = Unit
    }
}
