package com.samiiino.gallery

import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.view.ViewTreeObserver
import android.view.accessibility.AccessibilityManager
import androidx.activity.addCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.samiiino.gallery.design.SlideshowMusic
import androidx.compose.runtime.remember
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.samiiino.gallery.design.GalleryTheme
import com.samiiino.gallery.design.GalleryPalette
import com.samiiino.gallery.design.GalleryThemeMode
import com.samiiino.gallery.domain.media.MediaCollection
import com.samiiino.gallery.domain.media.MediaCollectionMembership
import com.samiiino.gallery.domain.media.MediaTile
import com.samiiino.gallery.domain.media.MediaViewingRequest
import com.samiiino.gallery.feature.browse.MediaShareDialogs
import com.samiiino.gallery.feature.browse.MediaShareViewModel
import com.samiiino.gallery.feature.memories.MemoryStoryLaunch
import com.samiiino.gallery.feature.memories.MemoryStoryRoute
import com.samiiino.gallery.feature.memories.MemoryStoryViewModel
import com.samiiino.gallery.integration.toGalleryPalette
import com.samiiino.gallery.media.PreviewLoader
import com.samiiino.gallery.media.StoryZoomRenderer
import com.samiiino.gallery.preferences.AppToggle
import com.samiiino.gallery.preferences.PreferenceLoadState
import com.samiiino.gallery.preferences.PreferenceStore
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MemoryStoryActivity : AppCompatActivity() {
    @Inject lateinit var images: PreviewLoader
    @Inject lateinit var zoom: StoryZoomRenderer
    @Inject lateinit var preferences: PreferenceStore
    @Inject lateinit var appearance: AppAppearance
    @Inject lateinit var shareLock: com.samiiino.gallery.library.ShareLockStore
    private val model: MemoryStoryViewModel by viewModels()
    private val sharing: MediaShareViewModel by viewModels()
    private val viewer = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()) {
        val album = it.data?.getStringArrayListExtra(com.samiiino.gallery.integration.ALBUM_OPEN_EXTRA)
        val favorites = it.data?.getBooleanExtra(ViewerActivity.EXTRA_OPEN_FAVORITES, false) == true
        if (album == null && !favorites) return@registerForActivityResult
        forward(Bundle().apply {
            putStringArrayList(com.samiiino.gallery.integration.ALBUM_OPEN_EXTRA, album)
            putBoolean(ViewerActivity.EXTRA_OPEN_FAVORITES, favorites)
        })
        model.close()
    }

    private var forwarded: Bundle? = null

    private fun forward(extras: Bundle) {
        forwarded = extras
        setResult(RESULT_OK, Intent().putExtras(extras))
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        forwarded?.let { outState.putBundle(FORWARDED, it) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        savedInstanceState?.getBundle(FORWARDED)?.let(::forward)
        if (closedForShareLock(shareLock)) return
        if (Build.VERSION.SDK_INT >= 34) window.colorMode = ActivityInfo.COLOR_MODE_HDR
        if (Build.VERSION.SDK_INT >= 35) window.setDesiredHdrHeadroom(0f)
        val switchedDay = savedInstanceState == null && model.state.value.plainDay
        @Suppress("DEPRECATION")
        if (switchedDay) overridePendingTransition(R.anim.gallery_story_day_enter, R.anim.gallery_story_day_hold) else overridePendingTransition(0, 0)
        enableEdgeToEdge()
        window.isNavigationBarContrastEnforced = false
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
            show(WindowInsetsCompat.Type.navigationBars())
            hide(WindowInsetsCompat.Type.statusBars())
        }
        if (savedInstanceState == null && getSystemService(AccessibilityManager::class.java)?.isTouchExplorationEnabled == true) {
            model.startPaused()
        }
        onBackPressedDispatcher.addCallback(this) { model.close() }
        lifecycleScope.launch {
            val stored = preferences.state.mapNotNull { (it as? PreferenceLoadState.Ready)?.preferences }.first()
            model.settings(stored.memoryPhotoTime.seconds, stored.isOn(AppToggle.MEMORY_VIDEOS_MUTED))
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                model.dayLaunch.filterNotNull().collect { launch ->
                    model.dayLaunched()
                    switchDay(launch)
                }
            }
        }
        if (switchedDay) holdFirstDrawUntilShown()
        setContent {
            val palette by remember {
                preferences.state.mapNotNull { (it as? PreferenceLoadState.Ready)?.preferences?.palette?.toGalleryPalette() }
            }.collectAsStateWithLifecycle(appearance.latest?.palette?.toGalleryPalette() ?: GalleryPalette.DYNAMIC)
            GalleryTheme(themeMode = GalleryThemeMode.DARK, palette = palette) {
                CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
                    MemoryStoryRoute(
                        model = model,
                        images = images,
                        zoom = zoom,
                        onShare = { sharing.review(listOf(it)) },
                        onOpenInViewer = ::openInViewer,
                        onExited = ::exit,
                        onSaveVideo = ::saveVideo,
                    )
                    val story by model.state.collectAsStateWithLifecycle()
                    val stage by lifecycle.currentStateFlow.collectAsState()
                    SlideshowMusic(story.playing && !story.ended && !story.closed &&
                        stage.isAtLeast(Lifecycle.State.RESUMED))
                    MediaShareDialogs(sharing)
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        val bounds = windowManager.currentWindowMetrics.bounds
        model.hostStarted(bounds.width(), bounds.height())
    }

    override fun onStop() {
        model.hostStopped(isChangingConfigurations)
        super.onStop()
    }

    private fun saveVideo(keys: List<com.samiiino.gallery.domain.media.MediaKey>) {
        val pictures = ArrayList(keys.filter { it.kind == com.samiiino.gallery.domain.media.MediaKind.IMAGE }.map {
            android.content.ContentUris.withAppendedId(
                android.provider.MediaStore.Images.Media.getContentUri(it.volumeName), it.mediaStoreId)
        })
        startActivity(Intent(this, MemoryVideoActivity::class.java).putParcelableArrayListExtra("uris", pictures))
    }

    private fun openInViewer(item: MediaTile) {
        viewer.launch(ViewerActivity.intent(this, MediaViewingRequest(MediaCollection(memoryStoryMembership(model.state.value.favorites)), item)))
    }

    private fun exit() {
        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }

    private fun switchDay(launch: MemoryStoryLaunch) {
        startActivity(intent(this, launch).addFlags(Intent.FLAG_ACTIVITY_FORWARD_RESULT))
        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(R.anim.gallery_story_day_enter, R.anim.gallery_story_day_hold)
    }

    private fun holdFirstDrawUntilShown() {
        val content = findViewById<View>(android.R.id.content)
        val since = SystemClock.uptimeMillis()
        var readyFrames = 0
        content.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                val shown = model.state.value.let { it.frame != null || it.unavailable || it.closed }
                if (shown) readyFrames++
                val ready = readyFrames > 1 || SystemClock.uptimeMillis() - since > FIRST_DRAW_LIMIT_MILLIS
                if (ready) content.viewTreeObserver.removeOnPreDrawListener(this)
                return ready
            }
        })
    }

    companion object {
        private const val FIRST_DRAW_LIMIT_MILLIS = 300L
        private const val FORWARDED = "com.samiiino.gallery.STORY_FORWARDED"

        fun intent(context: Context, launch: MemoryStoryLaunch): Intent =
            Intent(context, MemoryStoryActivity::class.java).putExtras(launch.toExtras())
    }
}

internal fun memoryStoryMembership(favorites: Boolean): MediaCollectionMembership =
    if (favorites) MediaCollectionMembership.Favorites else MediaCollectionMembership.Timeline
