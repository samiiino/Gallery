package com.samiiino.gallery

import android.os.Bundle
import android.text.BidiFormatter
import android.view.KeyEvent
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.samiiino.gallery.design.GalleryErrorState
import com.samiiino.gallery.design.GalleryTheme
import com.samiiino.gallery.diagnostics.ProcessSummaryController
import com.samiiino.gallery.integration.AppShell
import com.samiiino.gallery.integration.HiddenAccess
import com.samiiino.gallery.integration.secureForHidden
import com.samiiino.gallery.integration.ApplySystemBarAppearance
import com.samiiino.gallery.integration.hingeSafeContentRegion
import com.samiiino.gallery.integration.rememberFoldingFeature
import com.samiiino.gallery.feature.browse.StartupBrowsePreviewWarmup
import com.samiiino.gallery.feature.browse.MediaManagementGate
import com.samiiino.gallery.feature.browse.MediaManagementViewModel
import com.samiiino.gallery.integration.toGalleryThemeMode
import com.samiiino.gallery.integration.toGalleryPalette
import com.samiiino.gallery.library.StartupPreviewWarmupReader
import com.samiiino.gallery.library.LibraryCoordinator
import com.samiiino.gallery.library.RefreshTrigger
import com.samiiino.gallery.media.PreviewRenderer
import com.samiiino.gallery.media.PreviewPerformanceCounters
import com.samiiino.gallery.media.PreviewPrefetchLifecycle
import com.samiiino.gallery.preferences.AppLocaleAdapter
import com.samiiino.gallery.preferences.LastViewedMediaStore
import com.samiiino.gallery.preferences.LocaleStartupResult
import com.samiiino.gallery.preferences.PreferenceLoadState
import com.samiiino.gallery.preferences.PreferenceStore
import com.samiiino.gallery.preferences.reconcileLocaleAtStartup
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {
    private val mediaManagement: MediaManagementViewModel by viewModels()
    @Inject lateinit var preferenceStore: PreferenceStore
    @Inject lateinit var lastViewed: LastViewedMediaStore
    @Inject lateinit var appLocaleAdapter: AppLocaleAdapter
    @Inject lateinit var processSummaryController: ProcessSummaryController
    @Inject lateinit var previewRenderer: PreviewRenderer
    @Inject lateinit var previewPrefetchLifecycle: PreviewPrefetchLifecycle
    @Inject lateinit var previewPerformanceCounters: PreviewPerformanceCounters
    @Inject lateinit var libraryCoordinator: LibraryCoordinator
    @Inject lateinit var warmupReader: StartupPreviewWarmupReader
    @Inject lateinit var hiddenAccess: HiddenAccess
    @Inject lateinit var shareLock: com.samiiino.gallery.library.ShareLockStore
    @Inject lateinit var shareLocking: com.samiiino.gallery.integration.ShareLocking
    private var sessionRestored = false
    private var shellShown = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (closedForShareLock(shareLock)) return
        sessionRestored = savedInstanceState?.getBoolean(SHELL_SHOWN) == true
        if (BuildConfig.BUILD_TYPE == "benchmark") {
            previewPerformanceCounters.setEnabled(true)
        }
        enableEdgeToEdge()
        if (hiddenAccess.unlocked.value) window.secureForHidden()
        launchLocaleGate()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean =
        dispatchEscapeAsBack(event, dispatchWithoutCallbacks = false) || super.dispatchKeyEvent(event)

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(SHELL_SHOWN, sessionRestored || shellShown)
    }

    override fun onStart() {
        super.onStart()
        hiddenAccess.hostStarted(taskId)
        mediaManagement.refresh()
    }

    override fun onStop() {
        hiddenAccess.hostStopped(taskId, isChangingConfigurations)
        super.onStop()
    }

    private fun launchLocaleGate() {
        lifecycleScope.launch {
            when (val loaded = preferenceStore.state.first { it !is PreferenceLoadState.Loading }) {
                is PreferenceLoadState.Failed -> showPreferenceFailure(loaded)
                PreferenceLoadState.Loading -> Unit
                is PreferenceLoadState.Ready -> exposeShellAfterLocaleReconciliation(loaded)
            }
        }
    }

    private suspend fun exposeShellAfterLocaleReconciliation(loaded: PreferenceLoadState.Ready) {
        val initial = when (
            val reconciled = reconcileLocaleAtStartup(
                stored = loaded.preferences,
                store = preferenceStore,
                adapter = appLocaleAdapter,
            )
        ) {
            is LocaleStartupResult.Ready -> reconciled.preferences
            LocaleStartupResult.RecreationRequested -> {
                recreate()
                return
            }
        }
        shellShown = true
        setContent {
            val loaded by preferenceStore.state.collectAsStateWithLifecycle(PreferenceLoadState.Ready(initial))
            var preferences by remember { mutableStateOf(initial) }
            LaunchedEffect(loaded) {
                (loaded as? PreferenceLoadState.Ready)?.let { preferences = it.preferences }
            }
            val foldingFeature = rememberFoldingFeature(this)
            GalleryTheme(themeMode = preferences.theme.toGalleryThemeMode(), palette = preferences.palette.toGalleryPalette()) {
                ApplySystemBarAppearance(this)
                var setupDone by remember { mutableStateOf(SetupFlag.isDone(this@MainActivity)) }
                if (!setupDone) {
                    SetupScreen(
                        preferences = preferences,
                        store = preferenceStore,
                        onPermissionsChanged = {
                            mediaManagement.refresh()
                            libraryCoordinator.requestRefresh(RefreshTrigger.PERMISSION_RESULT)
                        },
                        onFinished = {
                            SetupFlag.markDone(this@MainActivity)
                            mediaManagement.refresh()
                            setupDone = true
                        },
                    )
                } else {
                    MediaManagementGate(mediaManagement, contentRegion = { w, h -> hingeSafeContentRegion(this@MainActivity, w, h) }) {
                        val library by libraryCoordinator.state.collectAsStateWithLifecycle()
                        AppShell(
                            activity = this@MainActivity,
                            hiltViewModelFactory = defaultViewModelProviderFactory,
                            initialPreferences = initial,
                            freshLaunch = !sessionRestored,
                            preferences = preferences,
                            preferenceLoadState = loaded,
                            preferenceStore = preferenceStore,
                            lastViewed = lastViewed,
                            processSummaryController = processSummaryController,
                            libraryCoordinator = libraryCoordinator,
                            previewRenderer = previewRenderer,
                            previewPrefetchLifecycle = previewPrefetchLifecycle,
                            hiddenAccess = hiddenAccess,
                            shareLocking = shareLocking,
                            foldingFeature = foldingFeature,
                            startupWarmup = { preferences, rootWidthPx, rootHeightPx ->
                                StartupBrowsePreviewWarmup(library, preferences, rootWidthPx, rootHeightPx, warmupReader, previewPrefetchLifecycle)
                            },
                        )
                    }
                }
            }
        }
    }

    private fun showPreferenceFailure(failure: PreferenceLoadState.Failed) {
        val message = getString(
            R.string.gallery_preference_load_failed,
            BidiFormatter.getInstance().unicodeWrap(failure.failure.diagnosticId.value),
        )
        setContent {
            GalleryTheme {
                ApplySystemBarAppearance(this)
                GalleryErrorState(message = message, onRetry = ::launchLocaleGate)
            }
        }
    }

    private companion object {
        const val SHELL_SHOWN = "gallery.shell.shown"
    }
}
