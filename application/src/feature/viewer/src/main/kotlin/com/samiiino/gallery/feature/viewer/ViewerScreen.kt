package com.samiiino.gallery.feature.viewer

import com.samiiino.gallery.preferences.SlideTransition
import com.samiiino.gallery.preferences.PhotoTap
import com.samiiino.gallery.preferences.PhotoSwipe
import com.samiiino.gallery.media.LocalViewerDoubleTap
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Animatable
import android.text.BidiFormatter
import kotlinx.coroutines.delay
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.material3.FilledTonalButton
import android.os.SystemClock
import android.content.res.Configuration
import android.content.pm.ActivityInfo
import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.samiiino.gallery.design.GallerySnackbarHost
import com.samiiino.gallery.design.GalleryOverlayPill
import com.samiiino.gallery.design.GalleryShape
import com.samiiino.gallery.design.GalleryShapeIcon
import com.samiiino.gallery.design.GallerySizes
import com.samiiino.gallery.design.GallerySpacing
import com.samiiino.gallery.domain.media.MediaKind
import com.samiiino.gallery.domain.media.MediaViewingRequest
import com.samiiino.gallery.media.ViewerFrame
import com.samiiino.gallery.media.PreviewLoader
import com.samiiino.gallery.media.StillZoomRenderer
import com.samiiino.gallery.media.LocalViewerZoomControl
import com.samiiino.gallery.media.ViewerGifState
import com.samiiino.gallery.media.ViewerVideoState
import com.samiiino.gallery.media.ViewerPreviewSession
import com.samiiino.gallery.media.ViewerZoomCommand
import com.samiiino.gallery.media.ViewerZoomControl
import com.samiiino.gallery.media.isGif
import com.samiiino.gallery.media.mayAnimate
import kotlin.math.abs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.cancel

@Composable
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
fun ViewerScreen(
    model: ViewerViewModel,
    images: PreviewLoader,
    stills: StillZoomRenderer,
    onChrome: (Boolean) -> Unit,
    onClose: (MediaViewingRequest) -> Unit,
    initialFrame: ViewerFrame? = null,
    onPresented: (ViewerState, ViewerStillState) -> Unit = { _, _ -> },
    onShare: (com.samiiino.gallery.domain.media.MediaTile) -> Unit = {},
    onMutation: (com.samiiino.gallery.library.MutationAction, com.samiiino.gallery.domain.media.MediaTile) -> Unit = { _, _ -> },
    onTransfer: ((com.samiiino.gallery.library.TransferKind, com.samiiino.gallery.domain.media.MediaTile) -> Unit)? = null,
    onDetails: ((com.samiiino.gallery.domain.media.MediaTile) -> Unit)? = null,
    snackbar: SnackbarHostState? = null,
    onEdit: ((com.samiiino.gallery.domain.media.MediaTile) -> Unit)? = null,
    onLock: ((com.samiiino.gallery.domain.media.MediaTile) -> Unit)? = null,
    editable: (com.samiiino.gallery.domain.media.MediaTile) -> Boolean = { false },
    animatedEditable: suspend (com.samiiino.gallery.domain.media.MediaTile) -> Boolean = { false },
    pinned: Boolean? = null,
    onTogglePin: (() -> Unit)? = null,
    onWallpaper: ((com.samiiino.gallery.domain.media.MediaTile) -> Unit)? = null,
    onOpenInAlbum: ((com.samiiino.gallery.domain.media.MediaTile) -> Unit)? = null,
    onPictureInPicture: ((com.samiiino.gallery.domain.media.MediaTile, Long, Float, Boolean) -> Unit)? = null,
    favorite: Boolean? = null,
    onToggleFavorite: (() -> Unit)? = null,
    guardHide: (com.samiiino.gallery.domain.media.MediaTile, hide: (onHidden: () -> Unit) -> Unit) -> Unit = { _, hide -> hide {} },
) {
    val state by model.state.collectAsStateWithLifecycle()
    val stillState by model.stillState.collectAsStateWithLifecycle()
    val settings by model.settings.collectAsStateWithLifecycle()
    val request = state.request ?: return
    val presentation = state to stillState
    SideEffect { onPresented(presentation.first, presentation.second) }
    if (state.exitRequested) {
        LaunchedEffect(model) { model.close(); onClose(request) }
        return
    }
    var shown by remember { mutableStateOf(state) }
    var chrome by rememberSaveable { mutableStateOf(true) }
    var chromeItem by remember { mutableStateOf(request.item.key) }
    var keepChrome by remember { mutableStateOf(false) }
    if (chromeItem != request.item.key) {
        chromeItem = request.item.key
        // The next and previous buttons leave the controls up, so they can be pressed again.
        chrome = keepChrome
        keepChrome = false
    }
    var retry by remember { mutableIntStateOf(0) }
    val currentFailed = state.failed || stillState.failed ||
        state.pages.any { it.media.key == request.item.key && it.availability == ViewerPageAvailability.UNAVAILABLE }
    LaunchedEffect(request.item.key, currentFailed) { if (currentFailed) chrome = true }
    val pager = rememberPagerState(
        initialPage = shown.pages.indexOfFirst { it.media.key == request.item.key }.coerceAtLeast(0),
        pageCount = { shown.pages.size },
    )
    val scope = rememberCoroutineScope()
    var exiting by remember { mutableStateOf(false) }
    val close = {
        exiting = true
        scope.cancel()
        model.close()
        onClose(checkNotNull(model.state.value.request))
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val onSelectedPage by remember {
        derivedStateOf { shown.pages.getOrNull(pager.settledPage)?.media?.key.let { it == null || it == state.request?.item?.key } }
    }
    val leaving by remember {
        derivedStateOf { pager.currentPage != pager.settledPage || abs(pager.currentPageOffsetFraction) > SWIPE_PAUSE_FRACTION }
    }
    val currentOnSelectedPage by rememberUpdatedState(onSelectedPage && !leaving)
    DisposableEffect(lifecycle, model) {
        val observer = LifecycleEventObserver { _, _ ->
            model.setForeground(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) && currentOnSelectedPage)
        }
        lifecycle.addObserver(observer)
        model.setForeground(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
        onDispose { lifecycle.removeObserver(observer); model.setForeground(false) }
    }
    LaunchedEffect(state) {
        snapshotFlow { !pager.isScrollInProgress }.first { it }
        val settled = shown.pages.getOrNull(pager.settledPage)?.media?.key
        if (settled != null && settled != state.request?.item?.key && state.request?.item?.key == shown.request?.item?.key) {
            return@LaunchedEffect
        }
        val index = state.pages.indexOfFirst { it.media.key == state.request?.item?.key }
        Snapshot.withMutableSnapshot {
            shown = state
            if (index >= 0 && pager.currentPage != index) pager.requestScrollToPage(index)
        }
    }
    LaunchedEffect(onSelectedPage, leaving) {
        model.setForeground(onSelectedPage && !leaving && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED), swiping = leaving)
    }
    LaunchedEffect(chrome) { onChrome(chrome) }
    val ownSnackbar = remember { SnackbarHostState() }
    val messages = snackbar ?: ownSnackbar
    ViewerMessages(model, messages)
    ViewerUnhideConfirmation(model)
    var locked by rememberSaveable { mutableStateOf(false) }
    if (locked && request.item.key.kind != MediaKind.VIDEO) locked = false
    BackHandler { if (locked) locked = false else close() }
    val context = LocalContext.current
    val onVideo = request.item.key.kind == MediaKind.VIDEO
    var brightness by rememberSaveable { mutableFloatStateOf(NO_BRIGHTNESS_OVERRIDE) }
    DisposableEffect(context, onVideo) {
        val activity = context.findActivity()
        val previous = activity?.window?.attributes?.screenBrightness ?: NO_BRIGHTNESS_OVERRIDE
        onDispose {
            if (onVideo && brightness >= 0f) activity?.setWindowBrightness(previous)
        }
    }
    LifecycleResumeEffect(onVideo) {
        if (onVideo && brightness >= 0f) context.findActivity()?.setWindowBrightness(brightness)
        onPauseOrDispose {}
    }
    var range by remember(request.item.key) { mutableStateOf(RepeatRange()) }
    var sleepMinutes by rememberSaveable { mutableIntStateOf(0) }
    var sleepAt by rememberSaveable { mutableLongStateOf(0L) }
    LaunchedEffect(sleepAt) {
        if (sleepAt > 0L) {
            delay((sleepAt - SystemClock.elapsedRealtime()).coerceAtLeast(0L))
            model.video?.pause()
            sleepMinutes = 0
            sleepAt = 0L
        }
    }
    LaunchedEffect(range, model.video) {
        val engine = model.video ?: return@LaunchedEffect
        while (range.active) {
            if (engine.state.value.playWhenReady) {
                engine.sample()
                val now = engine.state.value
                val end = if (now.durationMs > 0) minOf(range.endMs, now.durationMs - 150) else range.endMs
                if (now.positionMs >= end || now.positionMs < range.startMs - 500) engine.seek(range.startMs)
            } else engine.sample()
            delay(50)
        }
    }
    val extras = VideoExtras(
        range = range,
        sleepMinutes = sleepMinutes,
        onRange = { range = it },
        onSleep = { minutes ->
            sleepMinutes = minutes
            sleepAt = if (minutes == 0) 0L else SystemClock.elapsedRealtime() + minutes * 60_000L
        },
        onRotate = {
            context.findActivity()?.let { activity ->
                val landscape = activity.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
                activity.requestedOrientation = if (landscape) ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                    else ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            }
        },
        onLock = { locked = true; chrome = false },
        onPictureInPicture = onPictureInPicture?.let { float ->
            {
                model.video?.let { engine ->
                    engine.sample()
                    val now = engine.state.value
                    engine.pause()
                    float(request.item, now.positionMs, now.speed, now.loop)
                }
            }
        },
    )
    DisposableEffect(context) {
        val activity = context.findActivity()
        onDispose {
            if (activity != null && !activity.isChangingConfigurations) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }
    val wide by remember(model.video, request.item.key) {
        val key = request.item.key
        model.video?.state?.map { if (it.key == key) it.wide else null }?.distinctUntilChanged() ?: flowOf(null)
    }.collectAsStateWithLifecycle(null)
    // Remembers which video was already turned, so a manual rotation is not undone when the screen is recreated.
    var rotatedFor by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(request.item.key, wide, settings.autoRotate) {
        val activity = context.findActivity() ?: return@LaunchedEffect
        val landscape = wide
        val key = request.item.key.toString()
        if (!onVideo) {
            if (rotatedFor != null) activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            rotatedFor = null
        } else if (settings.autoRotate && landscape != null && rotatedFor != key) {
            rotatedFor = key
            activity.requestedOrientation = if (landscape) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                else ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
        }
    }
    val swipe = remember { ViewerSwipeState() }
    var slideshow by rememberSaveable { mutableStateOf(false) }
    val slideAlpha = remember { Animatable(1f) }
    val slideScale = remember { Animatable(1f) }
    LaunchedEffect(slideshow) {
        if (!slideshow) {
            slideAlpha.snapTo(1f)
            slideScale.snapTo(1f)
            return@LaunchedEffect
        }
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var step = 1
            while (slideshow) {
                snapshotFlow {
                    !pager.isScrollInProgress &&
                        shown.pages.getOrNull(pager.settledPage)?.media?.key == state.request?.item?.key
                }.first { it }
                slideScale.snapTo(1f)
                slideAlpha.animateTo(1f, tween(SLIDE_FADE_MILLIS))
                val millis = settings.slideSeconds * 1_000
                val started = SystemClock.elapsedRealtime()
                if (settings.slideTransition == SlideTransition.ZOOM) {
                    slideScale.animateTo(1.08f, tween(millis, easing = LinearEasing))
                }
                // Waits out whatever is left: with system animations off the zoom finishes at once.
                delay((millis - (SystemClock.elapsedRealtime() - started)).coerceAtLeast(0L))
                val current = shown.pages.indexOfFirst { it.media.key == state.request?.item?.key }
                if (current < 0) continue
                // At either end the show turns round instead of stopping.
                if (current + step !in shown.pages.indices) step = -step
                val target = shown.pages.getOrNull(current + step) ?: continue
                try {
                    if (settings.slideTransition == SlideTransition.SLIDE) {
                        pager.animateScrollToPage(current + step, animationSpec = tween(SLIDE_MOVE_MILLIS))
                    } else {
                        slideAlpha.animateTo(0f, tween(SLIDE_FADE_MILLIS))
                        pager.scrollToPage(current + step)
                    }
                } catch (e: CancellationException) {
                    // A window update may take over the pager; only a stopped slideshow ends the loop.
                    ensureActive()
                    continue
                }
                model.select(target.media)
            }
        }
    }
    LaunchedEffect(chrome) { if (chrome) slideshow = false }
    val stage by lifecycle.currentStateFlow.collectAsState()
    com.samiiino.gallery.design.SlideshowMusic(slideshow && stage.isAtLeast(Lifecycle.State.RESUMED))
    val view = LocalView.current
    DisposableEffect(slideshow) {
        if (slideshow) view.keepScreenOn = true
        onDispose { if (slideshow) view.keepScreenOn = false }
    }
    BackHandler(enabled = slideshow) { slideshow = false; chrome = true }
    // Filled in below, once it is known what this item allows.
    val photoAction = remember { mutableStateOf<(PhotoSwipe) -> Unit>({}) }
    val zoomControl = remember { ViewerZoomControl() }
    val move: (Int) -> Unit = { delta ->
        // A button reports its click while the finger still counts as holding the page, so "held" must not block this.
        if (!swipe.closing && swipe.offset == 0f) {
            val target = (pager.currentPage + delta).coerceIn(0, shown.pages.lastIndex)
            if (target != pager.currentPage) {
                keepChrome = chrome
                scope.launch { pager.animateScrollToPage(target) }
            }
        }
    }
    val toggleLabel = stringResource(if (chrome) R.string.viewer_hide_controls else R.string.viewer_show_controls)
    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black).testTag("media-viewer")
        .semantics { testTagsAsResourceId = true }
        .onPreviewKeyEvent {
            if (it.type != KeyEventType.KeyUp) false else when (it.key) {
                Key.PageDown -> { move(1); true }
                Key.PageUp -> { move(-1); true }
                Key.Spacebar -> {
                    if (request.item.mayAnimate()) model.gif?.togglePlayback() else model.video?.togglePlayback()
                    true
                }
                Key.Escape -> { close(); true }
                else -> {
                    val command = viewerZoomCommand(it.key)
                    if (command != null && request.item.key.kind == MediaKind.IMAGE) {
                        zoomControl.dispatch(command)
                        true
                    } else false
                }
            }
        }) {
        val density = LocalDensity.current
        val width = with(density) { maxWidth.roundToPx() }.coerceAtLeast(1)
        val height = with(density) { maxHeight.roundToPx() }.coerceAtLeast(1)
        val chromeInsets = WindowInsets.systemBarsIgnoringVisibility.union(WindowInsets.displayCutout)
        SideEffect { swipe.extent = height.toFloat() }
        // Neighbouring pages are prepared after the opened item is on screen, not in the same frame.
        var neighbourPages by remember { mutableIntStateOf(0) }
        LaunchedEffect(Unit) {
            delay(350)
            neighbourPages = 1
        }
        val doubleTap: (() -> Unit)? = when (settings.photoDoubleTap) {
            PhotoTap.ZOOM -> null
            PhotoTap.FAVORITE -> { { photoAction.value(PhotoSwipe.FAVORITE) } }
            PhotoTap.DETAILS -> { { photoAction.value(PhotoSwipe.DETAILS) } }
            PhotoTap.CLOSE -> { { photoAction.value(PhotoSwipe.CLOSE) } }
            PhotoTap.NOTHING -> { {} }
        }
        CompositionLocalProvider(LocalViewerDoubleTap provides doubleTap) {
        HorizontalPager(pager, key = { shown.pages[it].media.key.toString() }, beyondViewportPageCount = neighbourPages,
            userScrollEnabled = !swipe.closing && !locked, modifier = Modifier.fillMaxSize().graphicsLayer {
                alpha = slideAlpha.value
                scaleX = slideScale.value
                scaleY = slideScale.value
            }) { index ->
            val shownPage = shown.pages[index]
            val page = if (shownPage.media.key == request.item.key)
                state.pages.firstOrNull { it.media.key == request.item.key } ?: shownPage else shownPage
            val selected = page.media.key == request.item.key
            val retainedStill = selected && page.media.key.kind == MediaKind.IMAGE
            key(page.media.key, page.media.generationModified, page.media.size) {
                val initial = remember(images) { initialFrame?.takeIf { it.matches(page.media) } ?: images.cached(page.media, width, height) }
                val preview = remember(images, scope) { ViewerPreviewSession(images, scope) }
                val previewState by preview.state.collectAsStateWithLifecycle()
                DisposableEffect(preview, width, height, retry, page.availability, exiting, lifecycle, retainedStill) {
                    fun start() {
                        if (page.availability != ViewerPageAvailability.UNAVAILABLE &&
                            page.availability != ViewerPageAvailability.REMOVED && !exiting && !retainedStill)
                            preview.load(page.media, width, height, preview.state.value.frame ?: initial)
                    }
                    val observer = LifecycleEventObserver { _, event ->
                        when (event) {
                            Lifecycle.Event.ON_START -> start()
                            Lifecycle.Event.ON_STOP -> preview.cancel()
                            else -> Unit
                        }
                    }
                    lifecycle.addObserver(observer)
                    if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) start()
                    onDispose { lifecycle.removeObserver(observer); preview.cancel() }
                }
                val ready = if (retainedStill) stillState.frame?.takeIf { (state.confirmed || stillState.ready) && it.matches(page.media) }
                    else previewState.frame ?: initial
                var fitted by remember(page.media.key) { mutableStateOf(false) }
                LaunchedEffect(selected) { if (!selected) fitted = false }
                val swipeReady = rememberUpdatedState(ready != null)
                val swipeable = if (!selected) Modifier else Modifier
                    .swipeToClose(swipe, scope,
                        enabled = { swipeCloseEligible(page.media.key.kind, swipeReady.value, fitted || zoomControl.fitted) &&
                            (page.media.key.kind != MediaKind.IMAGE || settings.swipeDown == PhotoSwipe.CLOSE) &&
                            !locked &&
                            !exiting && !pager.isScrollInProgress },
                        onClose = close)
                    .photoSwipes(
                        up = page.media.key.kind == MediaKind.IMAGE && settings.swipeUp != PhotoSwipe.NOTHING,
                        down = page.media.key.kind == MediaKind.IMAGE && settings.swipeDown != PhotoSwipe.NOTHING &&
                            settings.swipeDown != PhotoSwipe.CLOSE,
                        enabled = { (fitted || zoomControl.fitted) && !locked && !exiting && !pager.isScrollInProgress },
                    ) { up -> photoAction.value(if (up) settings.swipeUp else settings.swipeDown) }
                    .graphicsLayer { translationY = swipe.offset; scaleX = swipe.scale; scaleY = swipe.scale }
                Box(Modifier.fillMaxSize().clipToBounds().then(swipeable).testTag("viewer-page:${page.media.key.mediaStoreId}")) {
                    LaunchedEffect(pager.isScrollInProgress, pager.settledPage, ready) {
                        if (!selected && shown.request?.item?.key == request.item.key &&
                            !pager.isScrollInProgress && pager.settledPage == index) {
                            model.select(page.media, ready)
                        }
                    }
                    when {
                        selected && state.resolvingRemoval -> ViewerLoading()
                        page.availability == ViewerPageAvailability.UNAVAILABLE ->
                            ViewerFailure(R.string.viewer_unavailable, { chrome = !chrome }, toggleLabel, null)
                        page.availability == ViewerPageAvailability.REMOVED -> ViewerLoading()
                        selected && state.failed ->
                            ViewerFailure(R.string.viewer_load_failed, { chrome = !chrome }, toggleLabel,
                                { retry++; model.retry() })
                        page.availability != ViewerPageAvailability.WAITING && retainedStill && stillState.failed ->
                            ViewerFailure(R.string.viewer_load_failed, { chrome = !chrome }, toggleLabel,
                                { retry++; model.retry() })
                        page.media.key.kind == MediaKind.IMAGE && ready == null &&
                            (page.availability == ViewerPageAvailability.WAITING || retainedStill || !previewState.failed) ->
                            ViewerLoading()
                        page.media.key.kind == MediaKind.IMAGE && ready == null ->
                            ViewerFailure(R.string.viewer_load_failed, { chrome = !chrome }, toggleLabel,
                                { retry++; model.retry() })
                        page.media.mayAnimate() -> {
                            val gif = model.gif
                            val playback = gif?.state?.collectAsStateWithLifecycle()?.value ?: ViewerGifState()
                            val duration = if (playback.durationMs > 0) DateUtils.formatElapsedTime(playback.durationMs / 1000)
                                else stringResource(R.string.viewer_duration_unknown)
                            val name = BidiFormatter.getInstance().unicodeWrap(page.media.displayName)
                            val description = if (!page.media.isGif() && playback.animated != true) {
                                stringResource(R.string.viewer_image_description, name, shown.firstOrdinal + index + 1, shown.count)
                            } else stringResource(if (page.media.isGif()) R.string.viewer_gif_description else R.string.viewer_webp_description,
                                name, shown.firstOrdinal + index + 1, shown.count, duration, stringResource(when {
                                    playback.ended -> R.string.viewer_finished
                                    playback.playing -> R.string.viewer_playing
                                    else -> R.string.viewer_paused
                                }))
                            if (selected && playback.animated == false) {
                                CompositionLocalProvider(LocalViewerZoomControl provides zoomControl) {
                                    stills.Still(checkNotNull(ready), Modifier.fillMaxSize(), toggleLabel, description,
                                        settings.doubleTapZoom, settings.doubleTapSteps, onFitted = { fitted = it }) { chrome = !chrome }
                                }
                            } else {
                                val animating = selected && state.confirmed && gif != null && playback.key == page.media.key &&
                                    playback.frameReady && playback.failure == null
                                if (!animating) images.Fit(checkNotNull(ready), Modifier.fillMaxSize())
                                if (selected && state.confirmed && gif != null) {
                                    CompositionLocalProvider(LocalViewerZoomControl provides zoomControl) {
                                        gif.Frame(page.media, width, height, toggleLabel, description,
                                            Modifier.fillMaxSize()) { chrome = !chrome }
                                    }
                                    if (playback.failure != null) GalleryOverlayPill(stringResource(R.string.viewer_animation_unavailable),
                                        Modifier.align(Alignment.Center))
                                    if (playback.animated == true && playback.failure == null && !pager.isScrollInProgress) {
                                        ViewerGifControls(gif, chrome, chromeInsets, Modifier.fillMaxSize(),
                                            webp = !page.media.isGif(), seekStepSeconds = settings.seekStepSeconds)
                                    }
                                }
                            }
                        }
                        page.media.key.kind == MediaKind.IMAGE -> {
                            val description = stringResource(R.string.viewer_image_description,
                                BidiFormatter.getInstance().unicodeWrap(page.media.displayName),
                                shown.firstOrdinal + index + 1, shown.count)
                            if (selected) CompositionLocalProvider(LocalViewerZoomControl provides zoomControl) {
                                stills.Still(checkNotNull(ready), Modifier.fillMaxSize(), toggleLabel, description,
                                    settings.doubleTapZoom, settings.doubleTapSteps, onFitted = { fitted = it }) { chrome = !chrome }
                            } else images.Fit(checkNotNull(ready), Modifier.fillMaxSize())
                        }
                        else -> {
                            val video = model.video
                            val live = video?.state?.collectAsStateWithLifecycle()
                            // Nothing here shows the position, so its updates must not redraw the page.
                            val playback by remember(live) {
                                derivedStateOf { live?.value?.copy(positionMs = 0) ?: ViewerVideoState() }
                            }
                            val posterModifier = Modifier.fillMaxSize().background(Color.Black)
                            val poster: @Composable () -> Unit = {
                                Box(posterModifier) { if (ready != null) images.Fit(ready, Modifier.fillMaxSize()) }
                            }
                            if (selected && state.confirmed && video != null) {
                                KeepScreenOn(settings.keepsScreenOn(playback))
                                video.Surface(Modifier.fillMaxSize(), poster)
                                if (!playback.playbackRequested) poster()
                            } else poster()
                            if (selected) {
                                val duration = if (playback.durationMs > 0) DateUtils.formatElapsedTime(playback.durationMs / 1000)
                                    else stringResource(R.string.viewer_duration_unknown)
                                val description = stringResource(R.string.viewer_video_description,
                                    BidiFormatter.getInstance().unicodeWrap(page.media.displayName), shown.firstOrdinal + index + 1,
                                    shown.count, duration, stringResource(when {
                                        playback.ended -> R.string.viewer_finished
                                        playback.playing -> R.string.viewer_playing
                                        else -> R.string.viewer_paused
                                    }))
                                ViewerVideoGestures(video, settings, description, toggleLabel,
                                    onTap = { chrome = !chrome },
                                    onBrightness = {
                                        brightness = it
                                        context.findActivity()?.setWindowBrightness(it)
                                    },
                                    onToggleMute = model::toggleMute,
                                    modifier = Modifier.fillMaxSize())
                            }
                            if (selected && state.confirmed && video != null && !pager.isScrollInProgress && !locked) {
                                ViewerVideoControls(video, chrome, chromeInsets, onShowControls = { chrome = true },
                                    modifier = Modifier.fillMaxSize(), seekStepSeconds = settings.seekStepSeconds,
                                    onToggleMute = model::toggleMute, extras = extras,
                                    style = VideoPanelStyle(settings.controlsTimeoutSeconds, settings.skipButtons,
                                        settings.remainingTime),
                                    neighbours = VideoNeighbours(
                                        previous = if (index > 0) ({ move(-1) }) else null,
                                        next = if (index < shown.pages.lastIndex) ({ move(1) }) else null,
                                    ),
                                    onHideControls = { chrome = false })
                            }
                            if (selected && locked) {
                                // Swallows every touch so nothing changes until the user unlocks.
                                Box(Modifier.fillMaxSize().pointerInput(Unit) {
                                    awaitPointerEventScope {
                                        while (true) awaitPointerEvent().changes.forEach { it.consume() }
                                    }
                                })
                                FilledTonalButton(onClick = { locked = false; chrome = true },
                                    modifier = Modifier.align(Alignment.BottomCenter).safeDrawingPadding().padding(bottom = 24.dp)) {
                                    Text(stringResource(R.string.viewer_unlock_screen))
                                }
                            }
                            if (previewState.failed && !playback.playbackRequested) {
                                Text(stringResource(R.string.viewer_poster_unavailable), color = Color.White,
                                    style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center,
                                    modifier = Modifier.align(Alignment.BottomCenter).safeDrawingPadding()
                                        .padding(horizontal = 24.dp).padding(bottom = ISLAND_CLEARANCE + 8.dp)
                                        .testTag("viewer-poster-failure"))
                            }
                        }
                    }
                }
            }
        }
        }
        val actionable = state.confirmed && !pager.isScrollInProgress && onSelectedPage &&
            state.pages.any { it.media.key == request.item.key && it.availability == ViewerPageAvailability.AVAILABLE }
        val video = model.video
        val gif = model.gif
        val playing by remember(video, gif, request.item.key) {
            val key = request.item.key
            when {
                video != null && key.kind == MediaKind.VIDEO -> video.state.map { it.plays(key) }
                gif != null && request.item.mayAnimate() -> gif.state.map { it.controls(key) }
                else -> flowOf(false)
            }.distinctUntilChanged()
        }.collectAsStateWithLifecycle(video.plays(request.item.key) || gif.controls(request.item.key))
        val subject = request.item
        val trimmable by produceState(false, subject.key, subject.generationModified, subject.size, onEdit != null) {
            value = try {
                onEdit != null && subject.mayAnimate() && animatedEditable(subject)
            } catch (e: CancellationException) {
                throw e
            } catch (_: RuntimeException) {
                false
            } catch (_: OutOfMemoryError) {
                false
            }
        }
        val commands = viewerCommands(request.collection.membership, onDetails != null, onTransfer != null, playing,
                        edit = onEdit != null && (if (request.item.mayAnimate()) trimmable else editable(request.item)),
                        lock = onLock != null, pinned = pinned.takeIf { onTogglePin != null },
                        wallpaper = onWallpaper != null && request.item.key.kind == MediaKind.IMAGE,
                        favorite = favorite.takeIf { onToggleFavorite != null }, album = onOpenInAlbum != null, slideshow = shown.count > 1,
                        markup = request.item.key.kind == MediaKind.IMAGE && !request.item.mayAnimate(), tags = true)
        SideEffect {
            photoAction.value = { action ->
                val item = request.item
                val allowed = commands.menu
                when (action) {
                    PhotoSwipe.NOTHING -> Unit
                    PhotoSwipe.CLOSE -> close()
                    PhotoSwipe.DETAILS -> if (ViewerCommand.DETAILS in allowed) onDetails?.invoke(item)
                    PhotoSwipe.SHARE -> if (ViewerCommand.SHARE in allowed) onShare(item)
                    PhotoSwipe.EDIT -> if (ViewerCommand.EDIT in allowed) onEdit?.invoke(item)
                    PhotoSwipe.FAVORITE ->
                        if (ViewerCommand.FAVORITE in allowed || ViewerCommand.UNFAVORITE in allowed) onToggleFavorite?.invoke()
                    PhotoSwipe.TRASH -> if (ViewerCommand.TRASH in allowed) {
                        onMutation(com.samiiino.gallery.library.MutationAction.TRASH, item)
                    }
                }
            }
        }
        if (chrome && !locked) {
            val position = stringResource(R.string.viewer_position,
                (shown.firstOrdinal + pager.currentPage + 1).coerceAtLeast(1), shown.count)
            Box(Modifier.matchParentSize().graphicsLayer { alpha = 1f - swipe.fraction }) {
                ViewerChrome(request.item.displayName, position,
                    commands.arranged(settings.menu),
                    actionable, chromeInsets, onClose = close,
                    onPictureInPicture = extras.onPictureInPicture.takeIf { onVideo }) { command ->
                    val item = request.item
                    when (command) {
                        ViewerCommand.SHARE -> onShare(item)
                        ViewerCommand.EDIT -> onEdit?.invoke(item)
                        ViewerCommand.DETAILS -> onDetails?.invoke(item)
                        ViewerCommand.TRASH -> onMutation(com.samiiino.gallery.library.MutationAction.TRASH, item)
                        ViewerCommand.RESTORE -> onMutation(com.samiiino.gallery.library.MutationAction.RESTORE, item)
                        ViewerCommand.DELETE_FOREVER -> onMutation(com.samiiino.gallery.library.MutationAction.PERMANENT_DELETE, item)
                        ViewerCommand.UNHIDE -> model.requestUnhide()
                        ViewerCommand.COPY -> onTransfer?.invoke(com.samiiino.gallery.library.TransferKind.COPY, item)
                        ViewerCommand.MOVE -> onTransfer?.invoke(com.samiiino.gallery.library.TransferKind.MOVE, item)
                        ViewerCommand.HIDE -> guardHide(item) { onHidden -> model.hide(onHidden, item.key) }
                        ViewerCommand.LOCK -> onLock?.invoke(item)
                        ViewerCommand.PIN, ViewerCommand.UNPIN -> onTogglePin?.invoke()
                        ViewerCommand.WALLPAPER -> onWallpaper?.invoke(item)
                        ViewerCommand.TAGS -> context.startActivity(android.content.Intent()
                            .setClassName(context.packageName, "com.samiiino.gallery.TagsActivity")
                            .putParcelableArrayListExtra("uris", arrayListOf(android.content.ContentUris.withAppendedId(
                                if (item.key.kind == MediaKind.VIDEO) {
                                    android.provider.MediaStore.Video.Media.getContentUri(item.key.volumeName)
                                } else android.provider.MediaStore.Images.Media.getContentUri(item.key.volumeName),
                                item.key.mediaStoreId))))
                        // The screen lives in the app module.
                        ViewerCommand.MARKUP -> context.startActivity(android.content.Intent()
                            .setClassName(context.packageName, "com.samiiino.gallery.MarkupActivity")
                            .putParcelableArrayListExtra("uris", arrayListOf(android.content.ContentUris.withAppendedId(
                                android.provider.MediaStore.Images.Media.getContentUri(item.key.volumeName),
                                item.key.mediaStoreId))))
                        ViewerCommand.OPEN_IN_ALBUM -> onOpenInAlbum?.invoke(item)
                        ViewerCommand.SLIDESHOW -> {
                            chrome = false
                            slideshow = true
                        }
                        ViewerCommand.FAVORITE, ViewerCommand.UNFAVORITE -> onToggleFavorite?.invoke()
                    }
                }
            }
        }
        var slideHint by remember { mutableStateOf(false) }
        LaunchedEffect(slideshow) {
            slideHint = slideshow
            delay(SLIDE_HINT_MILLIS)
            slideHint = false
        }
        if (slideHint && slideshow) GalleryOverlayPill(stringResource(R.string.viewer_slideshow_started),
            Modifier.align(Alignment.BottomCenter).windowInsetsPadding(chromeInsets.only(WindowInsetsSides.Bottom))
                .padding(bottom = 24.dp))
        if (snackbar == null) GallerySnackbarHost(ownSnackbar, Modifier.align(Alignment.BottomCenter)
            .windowInsetsPadding(chromeInsets.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
            .padding(bottom = if (chrome && !playing) ISLAND_CLEARANCE else 0.dp))
    }
}

internal fun ViewerGifState.controls(key: com.samiiino.gallery.domain.media.MediaKey) =
    this.key == key && animated == true && failure == null && !awaitingPlay

internal fun swipeCloseEligible(kind: MediaKind, ready: Boolean, fitted: Boolean): Boolean =
    kind == MediaKind.VIDEO || ready && fitted

internal fun viewerZoomCommand(key: Key): ViewerZoomCommand? = when (key) {
    Key.Plus, Key.Equals -> ViewerZoomCommand.ZOOM_IN
    Key.Minus -> ViewerZoomCommand.ZOOM_OUT
    Key.Zero -> ViewerZoomCommand.RESET
    else -> null
}

private fun com.samiiino.gallery.media.AnimatedMediaEngine?.controls(key: com.samiiino.gallery.domain.media.MediaKey) =
    this?.state?.value?.controls(key) == true

private fun ViewerVideoState.plays(key: com.samiiino.gallery.domain.media.MediaKey) =
    key.kind == MediaKind.VIDEO && this.key == key && playbackRequested

private fun com.samiiino.gallery.media.VideoSessionEngine?.plays(key: com.samiiino.gallery.domain.media.MediaKey) =
    this?.state?.value?.plays(key) == true

@Composable
private fun KeepScreenOn(active: Boolean) {
    val view = LocalView.current
    DisposableEffect(view, active) {
        if (active) view.keepScreenOn = true
        onDispose { if (active) view.keepScreenOn = false }
    }
}

@Composable
private fun BoxScope.ViewerLoading() {
    Text(stringResource(R.string.viewer_loading), Modifier.align(Alignment.Center).padding(GallerySpacing.xl),
        color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge,
        textAlign = TextAlign.Center)
}

@Composable
private fun ViewerFailure(
    message: Int,
    onToggleChrome: () -> Unit,
    toggleLabel: String,
    onRetry: (() -> Unit)?,
) {
    BoxWithConstraints(Modifier.fillMaxSize()
        .clickable(interactionSource = null, indication = null, onClickLabel = toggleLabel, onClick = onToggleChrome)
        .safeDrawingPadding()) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = maxHeight).padding(GallerySpacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(GallerySpacing.md, Alignment.CenterVertically)) {
            GalleryShapeIcon(Icons.Rounded.BrokenImage, GalleryShape.SOFT_BURST,
                container = MaterialTheme.colorScheme.errorContainer, content = MaterialTheme.colorScheme.onErrorContainer,
                size = 96.dp, iconSize = 40.dp)
            Text(stringResource(R.string.viewer_load_failed_title), color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.headlineSmallEmphasized, textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() })
            Text(stringResource(message), color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
            if (onRetry != null) Button(onClick = onRetry, shapes = ButtonDefaults.shapes(),
                modifier = Modifier.heightIn(min = GallerySizes.preferredTouchTarget),
                contentPadding = ButtonDefaults.contentPaddingFor(GallerySizes.preferredTouchTarget)) {
                Text(stringResource(R.string.viewer_retry), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

private const val SWIPE_PAUSE_FRACTION = 0.15f

private const val SLIDE_HINT_MILLIS = 2_500L
private const val SLIDE_FADE_MILLIS = 300
private const val SLIDE_MOVE_MILLIS = 600
