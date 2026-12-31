package com.samiiino.gallery

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.ViewTreeObserver
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.activity.addCallback
import androidx.activity.result.contract.ActivityResultContracts
import com.samiiino.gallery.design.MessageLength
import com.samiiino.gallery.design.GallerySnackbarHost
import com.samiiino.gallery.design.show
import com.samiiino.gallery.domain.media.MediaTile
import com.samiiino.gallery.feature.editor.editable
import com.samiiino.gallery.feature.editor.toEditorResult
import com.samiiino.gallery.library.EditCommitMode
import com.samiiino.gallery.feature.editor.R as EditorR
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.samiiino.gallery.design.GalleryTheme
import com.samiiino.gallery.design.GalleryPalette
import com.samiiino.gallery.design.GalleryThemeMode
import com.samiiino.gallery.integration.toGalleryPalette
import com.samiiino.gallery.integration.toGalleryThemeMode
import com.samiiino.gallery.preferences.PreferenceLoadState
import com.samiiino.gallery.preferences.PreferenceStore
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.samiiino.gallery.domain.media.MediaViewingRequest
import com.samiiino.gallery.domain.media.pinScope
import com.samiiino.gallery.domain.media.offersFavorite
import com.samiiino.gallery.integration.DRAW_GATE_LIMIT_MS
import com.samiiino.gallery.integration.HiddenAccess
import com.samiiino.gallery.integration.secureForHidden
import com.samiiino.gallery.domain.media.MediaCollectionMembership
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import com.samiiino.gallery.domain.media.MediaKind
import com.samiiino.gallery.feature.viewer.ViewerScreen
import com.samiiino.gallery.feature.viewer.ViewerViewModel
import com.samiiino.gallery.feature.viewer.ViewerState
import com.samiiino.gallery.feature.viewer.ViewerStillState
import com.samiiino.gallery.feature.viewer.toViewerBundle
import com.samiiino.gallery.feature.viewer.viewerRequest
import com.samiiino.gallery.media.PreviewLoader
import com.samiiino.gallery.media.StillZoomRenderer
import com.samiiino.gallery.media.ViewerFrame
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class ViewerActivity : AppCompatActivity() {
    private val mediaManagement: com.samiiino.gallery.feature.browse.MediaManagementViewModel by viewModels()
    @Inject lateinit var images: PreviewLoader
    @Inject lateinit var stills: StillZoomRenderer
    private val model: ViewerViewModel by viewModels()
    private val pinModel: com.samiiino.gallery.feature.viewer.ViewerPinViewModel by viewModels()
    private val favoriteModel: com.samiiino.gallery.feature.browse.MediaFavoriteViewModel by viewModels()
    private val pinGuard: com.samiiino.gallery.feature.browse.PinGuardViewModel by viewModels()
    private val sharing: com.samiiino.gallery.feature.browse.MediaShareViewModel by viewModels()
    private val details: com.samiiino.gallery.feature.browse.MediaDetailsViewModel by viewModels()
    private val mutations: com.samiiino.gallery.feature.browse.MediaMutationViewModel by viewModels()
    private val transfers: com.samiiino.gallery.feature.browse.MediaTransferViewModel by viewModels()
    @Inject lateinit var previews: com.samiiino.gallery.media.PreviewRenderer
    @Inject lateinit var placement: com.samiiino.gallery.library.AlbumPlacement
    @Inject lateinit var hiddenAccess: HiddenAccess
    @Inject lateinit var shareLock: com.samiiino.gallery.library.ShareLockStore
    @Inject lateinit var shareLocking: com.samiiino.gallery.integration.ShareLocking
    @Inject lateinit var hideTips: com.samiiino.gallery.feature.browse.HideTipRequests
    @Inject lateinit var eligibility: com.samiiino.gallery.feature.editor.EditorEligibility
    @Inject lateinit var preferenceStore: PreferenceStore
    @Inject lateinit var appearance: AppAppearance
    private var palette by mutableStateOf(GalleryPalette.DYNAMIC)
    private var themeMode by mutableStateOf(GalleryThemeMode.SYSTEM)
    private var chromeVisible = true
    private var handoff: ViewerFrame? = null
    private var firstDraw: ViewTreeObserver.OnPreDrawListener? = null
    private var presented: Pair<ViewerState, ViewerStillState>? = null
    private val snackbar = SnackbarHostState()
    private var editing = false
    private val editor = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { outcome ->
        editing = false
        if (outcome.resultCode != Activity.RESULT_OK) return@registerForActivityResult
        val result = outcome.data?.getBundleExtra(EditorActivity.EXTRA_RESULT)?.toEditorResult() ?: return@registerForActivityResult
        val original = model.state.value.request?.item?.key
        val converted = result.key
        if (result.originalRemoved && original != null && converted != null) model.replaced(original, converted)
        val kept = result.mode == EditCommitMode.CONVERT && !result.originalRemoved
        val message = getString(when {
            result.mode == EditCommitMode.SAVE_COPY -> EditorR.string.editor_saved_copy
            kept -> EditorR.string.editor_converted_kept
            else -> EditorR.string.editor_replaced
        })
        lifecycleScope.launch { snackbar.show(message, if (kept) MessageLength.MEDIUM else MessageLength.SHORT) }
    }

    private fun lock(item: MediaTile) {
        lifecycleScope.launch {
            val refused = shareLocking.lock(com.samiiino.gallery.domain.media.ShareLock.Items(listOf(item.key)))
            if (refused == null) openLocked() else snackbar.show(getString(refused), MessageLength.MEDIUM)
        }
    }

    private fun pictureInPicture(item: MediaTile, positionMs: Long, speed: Float, loop: Boolean) {
        if (!packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_PICTURE_IN_PICTURE)) {
            lifecycleScope.launch { snackbar.show(getString(R.string.gallery_pip_unsupported), MessageLength.MEDIUM) }
            return
        }
        val uri = android.provider.MediaStore.Video.Media.getContentUri(item.key.volumeName, item.key.mediaStoreId)
        startActivity(com.samiiino.gallery.media.PipVideoActivity.intent(this, uri, positionMs, speed, loop))
        closeViewer(checkNotNull(model.state.value.request))
    }

    private fun setAsWallpaper(item: MediaTile) {
        val uri = android.provider.MediaStore.Images.Media.getContentUri(item.key.volumeName, item.key.mediaStoreId)
        val title = getString(com.samiiino.gallery.feature.viewer.R.string.viewer_wallpaper)
        try {
            startActivity(com.samiiino.gallery.integration.wallpaperIntent(this, uri, item.mimeType, title))
        } catch (_: android.content.ActivityNotFoundException) {
        }
    }

    private fun openInAlbum(item: MediaTile) {
        lifecycleScope.launch {
            val place = placement.find(item.key)
            val request = model.state.value.request?.takeIf { it.item.key == item.key } ?: return@launch
            if (place == null) {
                snackbar.show(getString(com.samiiino.gallery.feature.viewer.R.string.viewer_album_unavailable), MessageLength.MEDIUM)
            } else closeViewer(request, openFavorites = false, album = place)
        }
    }

    private fun edit(item: MediaTile) {
        if (editing) return
        editing = true
        editor.launch(EditorActivity.intent(this, item))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        editing = savedInstanceState?.getBoolean(EDITING) == true
        if (Build.VERSION.SDK_INT >= 34) window.colorMode = ActivityInfo.COLOR_MODE_HDR
        if (Build.VERSION.SDK_INT >= 35) window.setDesiredHdrHeadroom(0f)
        @Suppress("DEPRECATION")
        overridePendingTransition(fade(R.anim.gallery_viewer_enter), R.anim.gallery_viewer_hold)
        val request = intent.getBundleExtra(EXTRA_REQUEST)?.viewerRequest()
        val locked = request?.collection?.membership == MediaCollectionMembership.Locked
        if (request == null || !hiddenAccess.allows(request.collection) || locked != shareLock.active.value) { finish(); return }
        lifecycleScope.launch { shareLock.active.first { it != locked }; finish() }
        val hidden = request.collection.membership is MediaCollectionMembership.Hidden
        if (hidden) {
            window.secureForHidden()
            lifecycleScope.launch { hiddenAccess.unlocked.first { !it }; finish() }
        }
        enableEdgeToEdge()
        chrome(true)
        model.open(request)
        val selected = checkNotNull(model.state.value.request)
        handoff = images.takeOpening(intent.getStringExtra(EXTRA_HANDOFF), selected.item)
        val transferred = handoff
        onBackPressedDispatcher.addCallback(this) { closeViewer(checkNotNull(model.state.value.request)) }
        appearance.latest?.let {
            palette = it.palette.toGalleryPalette()
            themeMode = it.theme.toGalleryThemeMode()
        }
        lifecycleScope.launch {
            val loaded = preferenceStore.state.first { it !is PreferenceLoadState.Loading }
            if (loaded is PreferenceLoadState.Ready) {
                palette = loaded.preferences.palette.toGalleryPalette()
                themeMode = loaded.preferences.theme.toGalleryThemeMode()
            }
        }
        lifecycleScope.launch { model.settings.collect { chrome(chromeVisible) } }
        setContent {
            GalleryTheme(themeMode = GalleryThemeMode.DARK, palette = palette) {
                val pinTarget by remember {
                    model.state.map { state -> state.request?.let { request ->
                        request.collection.membership.pinScope?.let { it to request.item.key }
                    } }.distinctUntilChanged()
                }.collectAsState(null)
                val pinned by remember(pinTarget) {
                    pinTarget?.let { (scope, key) -> pinModel.pinned(scope, key) } ?: flowOf(null)
                }.collectAsState(null)
                val togglePin = remember(pinTarget, pinned) {
                    val target = pinTarget
                    val current = pinned
                    if (target == null || current == null) null else { { pinModel.setPinned(target.first, target.second, !current) } }
                }
                val favoriteTarget by remember {
                    model.state.map { state -> state.request?.takeIf { it.collection.membership.offersFavorite }?.item?.key }
                        .distinctUntilChanged()
                }.collectAsState(null)
                var favoriteState by remember { mutableStateOf<Pair<com.samiiino.gallery.domain.media.MediaKey, Boolean>?>(null) }
                LaunchedEffect(favoriteTarget) {
                    val key = favoriteTarget ?: return@LaunchedEffect
                    favoriteModel.favorite(key).collect { favoriteState = key to it }
                }
                val favorite = favoriteTarget?.let { key -> favoriteState?.takeIf { it.first == key }?.second ?: false }
                val toggleFavorite = remember(favoriteTarget, favoriteState) {
                    val key = favoriteTarget
                    val current = favoriteState?.takeIf { it.first == key }?.second
                    if (key == null) null
                    else { { if (current != null) favoriteModel.set(listOf(key), !current) } }
                }
                val favoritesToOpen by favoriteModel.favoritesToOpen.collectAsState()
                LaunchedEffect(favoritesToOpen) {
                    if (!favoritesToOpen) return@LaunchedEffect
                    favoriteModel.favoritesOpened()
                    closeViewer(checkNotNull(model.state.value.request), openFavorites = true)
                }
                CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
                    com.samiiino.gallery.feature.browse.MediaManagementGate(mediaManagement,
                        contentRegion = { w, h -> com.samiiino.gallery.integration.hingeSafeContentRegion(this@ViewerActivity, w, h) }) {
                        Column(Modifier.fillMaxSize()) {
                            Box(Modifier.weight(1f)) {
                                ViewerScreen(model, images, stills, ::chrome, ::closeViewer, initialFrame = transferred,
                                    onPresented = { state, fit -> presented = state to fit },
                                    onShare = { sharing.review(listOf(it), hiddenAccess.unlocked.takeIf { hidden }) },
                                    onMutation = { action, item -> if (!pinGuard.busy) mutations.review(action, listOf(item)) },
                                    onTransfer = { action, item -> transfers.begin(action, listOf(item)) },
                                    onDetails = details::show,
                                    onEdit = ::edit,
                                    onLock = ::lock,
                                    editable = ::editable,
                                    animatedEditable = eligibility::canEdit,
                                    pinned = pinned,
                                    onTogglePin = togglePin,
                                    onWallpaper = ::setAsWallpaper,
                                    onOpenInAlbum = ::openInAlbum.takeIf { callingActivity != null },
                                    favorite = favorite,
                                    onToggleFavorite = toggleFavorite,
                                    onPictureInPicture = ::pictureInPicture.takeIf { !hidden && !locked },
                                    guardHide = { item, hide -> pinGuard.items(listOf(item.key), item.displayName) { removal ->
                                        hide { removal?.let(pinGuard::removePins) }
                                    } })
                                GallerySnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding()
                                    .padding(bottom = com.samiiino.gallery.feature.viewer.ISLAND_CLEARANCE))
                            }
                            com.samiiino.gallery.feature.browse.MediaTransferBar(transfers, destination = null)
                        }
                        com.samiiino.gallery.feature.browse.MediaShareDialogs(sharing)
                        GalleryTheme(themeMode = themeMode, palette = palette) {
                            com.samiiino.gallery.feature.browse.MediaDetailsSheet(details)
                        }
                        com.samiiino.gallery.feature.browse.PinGuardDialog(pinGuard, snackbar)
                        com.samiiino.gallery.feature.viewer.ViewerPinMessages(pinModel, snackbar)
                        com.samiiino.gallery.feature.browse.MediaFavoriteFeedback(favoriteModel, snackbar,
                            offersView = callingActivity != null)
                        com.samiiino.gallery.feature.browse.UnpinAfterTrash(pinGuard, mutations)
                        com.samiiino.gallery.feature.browse.MediaMutationDialogs(mutations, previews,
                            onCompleted = model::mutationCompleted)
                        com.samiiino.gallery.feature.browse.MediaTransferFeedback(transfers, snackbar = snackbar)
                    }
                }
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean =
        dispatchEscapeAsBack(event) || super.dispatchKeyEvent(event)

    override fun onStart() {
        super.onStart()
        hiddenAccess.hostStarted(taskId)
        mediaManagement.refresh()
        val decor = window.decorView
        openDrawGate()
        presented = null
        if (model.state.value.request?.item?.key?.kind == MediaKind.IMAGE) {
            firstDraw = ViewTreeObserver.OnPreDrawListener {
                (mediaManagement.state.value.required ||
                    model.canExpose() && presented == (model.state.value to model.stillState.value)).also { ready ->
                    if (ready) openDrawGate()
                }
            }.also(decor.viewTreeObserver::addOnPreDrawListener)
            decor.postDelayed(drawGateLimit, DRAW_GATE_LIMIT_MS)
        }
        val bounds = windowManager.currentWindowMetrics.bounds
        model.attach(bounds.width(), bounds.height(), handoff)
        handoff = null
    }

    override fun onStop() {
        model.detach(isChangingConfigurations)
        hiddenAccess.hostStopped(taskId, isChangingConfigurations)
        super.onStop()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) model.trimMemory()
    }

    override fun onDestroy() {
        openDrawGate()
        super.onDestroy()
    }

    private val drawGateLimit = Runnable { if (firstDraw != null) { openDrawGate(); window.decorView.invalidate() } }

    private fun openDrawGate() {
        val decor = window.decorView
        decor.removeCallbacks(drawGateLimit)
        firstDraw?.let(decor.viewTreeObserver::removeOnPreDrawListener)
        firstDraw = null
    }

    private fun chrome(visible: Boolean) {
        chromeVisible = visible
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
            show(WindowInsetsCompat.Type.navigationBars())
            if (model.settings.value.statusBarVisible(visible)) show(WindowInsetsCompat.Type.statusBars())
            else hide(WindowInsetsCompat.Type.statusBars())
        }
    }

    private fun closeViewer(request: MediaViewingRequest) = closeViewer(request, openFavorites = false)

    private fun closeViewer(request: MediaViewingRequest, openFavorites: Boolean,
        album: com.samiiino.gallery.library.AlbumPlace? = null) {
        model.close()
        if (model.closedByHide) hideTips.request()
        setResult(Activity.RESULT_OK, Intent().putExtra(EXTRA_REQUEST, request.toViewerBundle())
            .apply { if (openFavorites) putExtra(EXTRA_OPEN_FAVORITES, true) }
            .apply { album?.let { putStringArrayListExtra(com.samiiino.gallery.integration.ALBUM_OPEN_EXTRA,
                com.samiiino.gallery.integration.encodeAlbumOpen(it.album, it.position)) } })
        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(R.anim.gallery_viewer_hold, fade(R.anim.gallery_viewer_exit))
    }

    /** No animation when the user has switched animations off. */
    private fun fade(animation: Int): Int = if (appearance.latest?.navigationAnimations != false) animation else 0

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(EDITING, editing)
    }

    companion object {
        private const val EDITING = "com.samiiino.gallery.VIEWER_EDITING"
        const val EXTRA_REQUEST = "com.samiiino.gallery.VIEWER_REQUEST"
        const val EXTRA_OPEN_FAVORITES = "com.samiiino.gallery.VIEWER_OPEN_FAVORITES"
        private const val EXTRA_HANDOFF = "com.samiiino.gallery.VIEWER_FRAME"
        fun intent(context: Context, request: MediaViewingRequest, handoff: String? = null): Intent =
            Intent(context, ViewerActivity::class.java).putExtra(EXTRA_REQUEST, request.toViewerBundle())
                .putExtra(EXTRA_HANDOFF, handoff)
    }
}
