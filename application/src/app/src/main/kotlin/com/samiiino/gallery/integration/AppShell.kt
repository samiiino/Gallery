package com.samiiino.gallery.integration

import com.samiiino.gallery.feature.browse.gridStyle
import com.samiiino.gallery.feature.browse.LocalGridStyle
import com.samiiino.gallery.feature.browse.DragSelectHost
import android.text.BidiFormatter
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import androidx.window.layout.FoldingFeature
import arrow.core.Either
import com.samiiino.gallery.R
import com.samiiino.gallery.design.AdaptiveRootNavigation
import com.samiiino.gallery.design.MessageLength
import com.samiiino.gallery.design.GalleryErrorState
import com.samiiino.gallery.design.GalleryTheme
import com.samiiino.gallery.design.GalleryLayoutBounds
import com.samiiino.gallery.design.GalleryPalette
import com.samiiino.gallery.design.GalleryRootDestination
import com.samiiino.gallery.design.GallerySnackbarHost
import com.samiiino.gallery.design.GalleryThemeMode
import com.samiiino.gallery.design.show
import com.samiiino.gallery.diagnostics.PROCESS_SUMMARY_MINIMUM_ATTEMPT_INTERVAL_MILLIS
import com.samiiino.gallery.diagnostics.ProcessSummaryController
import com.samiiino.gallery.diagnostics.ProcessSummaryUpdate
import com.samiiino.gallery.domain.media.FolderId
import com.samiiino.gallery.domain.navigation.RootDestination
import com.samiiino.gallery.feature.browse.LocalLastViewedMedia
import com.samiiino.gallery.feature.browse.LocalMediaTypeBadges
import com.samiiino.gallery.navigation.FolderKey
import com.samiiino.gallery.library.LibraryCoordinator
import com.samiiino.gallery.library.LibraryState
import com.samiiino.gallery.library.MediaAccessKind
import com.samiiino.gallery.library.RefreshTrigger
import com.samiiino.gallery.library.permissionsForMediaAccessRequest
import com.samiiino.gallery.media.PreviewPrefetchLifecycle
import com.samiiino.gallery.media.PreviewRenderer
import com.samiiino.gallery.preferences.AppPalette
import com.samiiino.gallery.preferences.AppPreferences
import com.samiiino.gallery.preferences.AppTheme
import com.samiiino.gallery.preferences.AppToggle
import com.samiiino.gallery.preferences.PreferenceLoadState
import com.samiiino.gallery.preferences.PreferenceStore
import com.samiiino.gallery.preferences.LastViewedMediaStore
import com.samiiino.gallery.preferences.LastViewedMediaState
import com.samiiino.gallery.navigation.AppNavKey
import com.samiiino.gallery.navigation.HiddenKey
import com.samiiino.gallery.navigation.RootKey
import com.samiiino.gallery.openLocked
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException

@Composable
internal fun AppShell(
    activity: AppCompatActivity,
    hiltViewModelFactory: ViewModelProvider.Factory,
    initialPreferences: AppPreferences,
    freshLaunch: Boolean = false,
    preferences: AppPreferences,
    preferenceLoadState: PreferenceLoadState,
    preferenceStore: PreferenceStore,
    lastViewed: LastViewedMediaStore? = null,
    processSummaryController: ProcessSummaryController,
    libraryCoordinator: LibraryCoordinator,
    previewRenderer: PreviewRenderer,
    previewPrefetchLifecycle: PreviewPrefetchLifecycle,
    hiddenAccess: HiddenAccess,
    shareLocking: ShareLocking? = null,
    foldingFeature: FoldingFeature? = rememberFoldingFeature(activity),
    startupWarmup: @Composable (preferences: AppPreferences, rootWidthPx: Int, rootHeightPx: Int) -> Unit = { _, _, _ -> },
) {
    val readFailure = preferenceLoadState as? PreferenceLoadState.Failed
    if (readFailure != null) {
        GalleryTheme(
            themeMode = preferences.theme.toGalleryThemeMode(),
            palette = preferences.palette.toGalleryPalette(),
        ) {
            GalleryErrorState(
                message = activity.getString(
                    R.string.gallery_preference_load_failed,
                    BidiFormatter.getInstance().unicodeWrap(readFailure.failure.diagnosticId.value),
                ),
                onRetry = activity::recreate,
            )
        }
        return
    }

    val initialNavigationKeys = remember(
        initialPreferences.selectedRoot,
        initialPreferences.secondaryRoutes,
        initialPreferences.startPage,
        freshLaunch,
    ) {
        initialPreferences.launchNavigationKeys(freshLaunch).toTypedArray()
    }
    val backStack = rememberNavBackStack(*initialNavigationKeys)
    var navigationReconciled by remember(backStack, initialNavigationKeys) {
        mutableStateOf(
            sameSavedNavigation(backStack, initialNavigationKeys.asList()) &&
                (HiddenKey !in backStack || hiddenAccess.unlocked.value),
        )
    }
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val correctionsSnackbar = remember { SnackbarHostState() }
    LaunchedEffect(backStack, initialPreferences) {
        backStack.dropLockedHidden(hiddenAccess)
        val restored = reconcileRestoredNavigation(backStack, initialPreferences)
        var reconcileFailed = false
        if (restored != null) {
            when (preferenceStore.updateNavigation(restored.selectedRoot, restored.savedRoutes)) {
                is Either.Left -> reconcileFailed = true
                is Either.Right -> Unit
            }
        }
        navigationReconciled = true
        if (reconcileFailed) {
            snackbar.show(activity.getString(R.string.gallery_preference_update_failed), MessageLength.MEDIUM)
        }
    }
    if (!navigationReconciled) return
    val lastViewedState = (lastViewed?.state ?: NoLastViewed).collectAsStateWithLifecycle(LastViewedMediaState.Loading)
    val lastViewedKey = remember(lastViewedState, preferences.isOn(AppToggle.LAST_VIEWED_LABEL)) {
        derivedStateOf { preferences.lastViewedLabelKey(lastViewedState.value) }
    }
    var lastViewedWrite by remember { mutableStateOf<Job?>(null) }
    val favoriting: com.samiiino.gallery.feature.browse.MediaFavoriteViewModel =
        androidx.lifecycle.viewmodel.compose.viewModel(viewModelStoreOwner = activity, factory = hiltViewModelFactory)
    val albumFocus: AlbumFocusViewModel =
        androidx.lifecycle.viewmodel.compose.viewModel(viewModelStoreOwner = activity, factory = hiltViewModelFactory)
    val viewer = rememberViewerNavigation(activity, hiltViewModelFactory, favoriting::openFavorites,
        onOpenAlbum = { albumFocus.request(it.album, it.position) }) { key ->
        lastViewedWrite?.cancel()
        lastViewedWrite = scope.launch {
            val store = lastViewed ?: return@launch
            while (store.record(key) is Either.Left) {
                val retry = snackbar.show(activity.getString(R.string.gallery_preference_update_failed), MessageLength.LONG,
                    actionLabel = activity.getString(com.samiiino.gallery.design.R.string.design_retry))
                if (retry != SnackbarResult.ActionPerformed) break
            }
        }
    }
    LaunchedEffect(lastViewedState.value) {
        val failed = lastViewedState.value as? LastViewedMediaState.Failed ?: return@LaunchedEffect
        val retry = snackbar.show(activity.getString(R.string.gallery_preference_load_failed,
            BidiFormatter.getInstance().unicodeWrap(failed.failure.diagnosticId.value)), MessageLength.LONG,
            actionLabel = activity.getString(com.samiiino.gallery.design.R.string.design_retry))
        if (retry == SnackbarResult.ActionPerformed) lastViewed?.retryRead()
    }
    val navigationChanges = remember(preferenceStore) {
        LatestNavigationCoordinator { request ->
            preferenceStore.updateNavigation(request.selectedRoot, request.savedRoutes) is Either.Right
        }
    }
    fun applyNavigation(request: NavigationRequest) {
        viewer.cancelPending()
        val desired = request.stack
        var sharedCount = backStack.indices
            .takeWhile { it < desired.size && backStack[it] == desired[it] }
            .count()
        if (sharedCount == 0) {
            backStack[0] = desired[0]
            sharedCount = 1
        }
        while (backStack.size > sharedCount) backStack.removeLastOrNull()
        desired.drop(sharedCount).forEach(backStack::add)
    }
    val navigation = remember(backStack, navigationChanges) {
        lateinit var owner: NavigationTransitionOwner
        owner = NavigationTransitionOwner(backStack.map { it as AppNavKey }) { request, completed ->
            viewer.cancelPending()
            navigationChanges.request(request, completed)?.let { first ->
                scope.launch {
                    val result = navigationChanges.persist(first) { accepted ->
                        applyNavigation(accepted)
                        owner.accept(accepted.stack)
                    }
                    if (result.latestWriteFailed) {
                        snackbar.show(activity.getString(R.string.gallery_preference_update_failed), MessageLength.MEDIUM)
                    }
                }
            }
        }
        owner
    }
    val motion = remember(navigation) { RouteMotionState(navigation) }
    SideEffect { motion.animated = preferences.navigationAnimations }
    val navigate: (AppNavKey) -> Unit = navigation::push
    fun resolveFolder(folder: FolderId?, completed: (Boolean) -> Unit) {
        val index = navigation.state.shown.folderResolutionIndex(folder)
        if (index < 0) completed(false) else navigation.popTo(index, completed)
    }
    fun pop(onCompleted: ((Boolean) -> Unit)? = null) {
        navigation.popTo(navigation.state.shown.size - 2, onCompleted)
    }
    var selectionOwner by remember { mutableStateOf<AppNavKey?>(null) }
    var searchOwner by remember { mutableStateOf<AppNavKey?>(null) }
    val current = backStack.lastOrNull() as? AppNavKey
    val selecting = selectionOwner != null && selectionOwner == current
    val searchActive = searchOwner != null && searchOwner == current
    val mutations: com.samiiino.gallery.feature.browse.MediaMutationViewModel =
        androidx.lifecycle.viewmodel.compose.viewModel(viewModelStoreOwner = activity, factory = hiltViewModelFactory)
    val sharing: com.samiiino.gallery.feature.browse.MediaShareViewModel =
        androidx.lifecycle.viewmodel.compose.viewModel(factory = hiltViewModelFactory)
    val details: com.samiiino.gallery.feature.browse.MediaDetailsViewModel =
        androidx.lifecycle.viewmodel.compose.viewModel(factory = hiltViewModelFactory)
    val pinGuard: com.samiiino.gallery.feature.browse.PinGuardViewModel =
        androidx.lifecycle.viewmodel.compose.viewModel(viewModelStoreOwner = activity, factory = hiltViewModelFactory)
    val hiding: com.samiiino.gallery.feature.browse.MediaHideViewModel =
        androidx.lifecycle.viewmodel.compose.viewModel(viewModelStoreOwner = activity, factory = hiltViewModelFactory)
    val hiddenEntry = remember { HiddenEntryTaps(com.samiiino.gallery.preferences.HIDDEN_ENTRY_TAP_COUNT) }
    val hiddenUnlocked = hiddenGate(hiddenAccess, activity, navigation, backStack, onClosed = sharing::dismiss)
    val transfers = rememberTransferIntegration(activity, hiltViewModelFactory, current)
    val dateCorrections: com.samiiino.gallery.feature.browse.DateCorrectionsViewModel =
        androidx.lifecycle.viewmodel.compose.viewModel(viewModelStoreOwner = activity, factory = hiltViewModelFactory)
    var transferBarHeight by remember { mutableStateOf(0) }
    LaunchedEffect(transfers.operation?.id) { if (transfers.operation == null) transferBarHeight = 0 }
    val folderToOpen by transfers.model.folderToOpen.collectAsState()
    LaunchedEffect(folderToOpen) {
        val folder = folderToOpen ?: return@LaunchedEffect
        transfers.model.folderOpened()
        navigation.push(FolderKey(folder))
    }
    val albumToOpen by albumFocus.opening.collectAsState()
    LaunchedEffect(albumToOpen) {
        val album = albumToOpen ?: return@LaunchedEffect
        albumFocus.opened()
        navigation.openAlbum(album)
    }
    val favoritesToOpen by favoriting.favoritesToOpen.collectAsState()
    LaunchedEffect(favoritesToOpen) {
        if (!favoritesToOpen) return@LaunchedEffect
        favoriting.favoritesOpened()
        navigation.openFavorites()
    }
    LaunchedEffect(current, viewer.returned.value) { viewer.routeChanged(current) }
    LaunchedEffect(current, processSummaryController) {
        val route = current ?: return@LaunchedEffect
        when (val publication = processSummaryController.updateProcessSummary(route.toStageZeroProcessSummary())) {
            is Either.Left -> {
                delay(PROCESS_SUMMARY_MINIMUM_ATTEMPT_INTERVAL_MILLIS)
                processSummaryController.refreshPendingProcessSummary()
            }
            is Either.Right -> {
                val throttled = publication.value as? ProcessSummaryUpdate.Throttled
                if (throttled != null) {
                    delay(throttled.remainingMillis)
                    processSummaryController.refreshPendingProcessSummary()
                }
            }
        }
    }

    var backGesture by remember { mutableStateOf(false) }
    PredictiveBackHandler(enabled = backGesture || backStack.size > 1 && !selecting) { events ->
        backGesture = true
        try {
            val id = navigation.beginPredictive()
            if (id == null) {
                events.collect {}
                return@PredictiveBackHandler
            }
            try {
                motion.prepare(id)
                events.collect { if (navigation.isCurrent(id)) motion.progress.snapTo(it.progress) }
                navigation.endPredictive(id, committed = true)
            } catch (cancelled: CancellationException) {
                navigation.endPredictive(id, committed = false)
                throw cancelled
            }
        } finally {
            backGesture = false
        }
    }
    val libraryState by libraryCoordinator.state.collectAsStateWithLifecycle()
    val deferredMediaAccessAvailable = when (val state = libraryState) {
        is LibraryState.Denied -> false
        is LibraryState.Ready -> !state.scope.bothDenied
        LibraryState.Bootstrapping, is LibraryState.Unavailable -> true
    }
    val deferredAccessLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        libraryCoordinator.requestRefresh(RefreshTrigger.PERMISSION_RESULT)
    }
    val requestDeferredMediaAccess = {
        val permissions = permissionsForMediaAccessRequest(
            android.os.Build.VERSION.SDK_INT,
            setOf(MediaAccessKind.IMAGE, MediaAccessKind.VIDEO),
        )
        if (permissions.isNotEmpty()) deferredAccessLauncher.launch(permissions)
    }
    GalleryTheme(
        themeMode = preferences.theme.toGalleryThemeMode(),
        palette = preferences.palette.toGalleryPalette(),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize().then(viewer.returnPlacement),
            color = MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.onBackground,
        ) {
            DragSelectHost(Modifier.fillMaxSize()) {
            BoxWithConstraints(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = AbsoluteAlignment.TopLeft,
            ) {
                val density = LocalDensity.current
                val layoutDirection = LocalLayoutDirection.current
                val safeInsets = windowSafeInsets()
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(safeInsets.topDp.dp)
                        .background(MaterialTheme.colorScheme.surface),
                )
            val separatingHinge = foldingFeature?.asSeparatingHinge(density.density)
            val decision = resolveAppWindowLayout(
                widthDp = maxWidth.value,
                heightDp = maxHeight.value,
                fontScale = LocalConfiguration.current.fontScale,
                layoutDirection = layoutDirection,
                safeInsets = safeInsets,
                hinge = separatingHinge,
                transferBarHeightDp = transferBarHeight / density.density,
                minimumItemHeightDp = com.samiiino.gallery.design.measuredRootNavigationItemHeightDp(),
            )
            val routeLayout = remember(decision) { resolveAppRouteLayout(decision) }
            val routeBounds = routeLayout.boundsFor(current)
            val rootLayoutRegions = routeLayout.rootRegions
            val rootBounds = rootLayoutRegions.firstOrNull()?.bounds
            with(LocalDensity.current) {
                startupWarmup(preferences, rootBounds?.widthDp?.dp?.roundToPx() ?: 0, rootBounds?.heightDp?.dp?.roundToPx() ?: 0)
            }
            val decoratedEntries = appRouteEntries(backStack.map { it as AppNavKey }, AppRouteInputs(
                activity = activity,
                factory = hiltViewModelFactory,
                initialPreferences = preferences,
                preferences = preferenceStore,
                preview = previewRenderer,
                prefetch = previewPrefetchLifecycle,
                viewer = viewer,
                hiddenUnlocked = hiddenUnlocked,
                rootRegions = rootLayoutRegions,
                folderRegions = routeLayout.folderRegions,
                deferredMediaAccessAvailable = deferredMediaAccessAvailable,
                requestDeferredMediaAccess = requestDeferredMediaAccess,
                navigate = navigate,
                pop = ::pop,
                resolveFolder = ::resolveFolder,
                visible = { backStack.lastOrNull() == it },
                onSelectionChanged = { owner, active ->
                    if (active && owner == current) selectionOwner = owner
                    else if (!active && selectionOwner == owner) selectionOwner = null
                },
                onSearchActiveChanged = { owner, active ->
                    if (active) searchOwner = owner
                    else if (!active && searchOwner == owner) searchOwner = null
                },
                onShare = { items -> sharing.review(items, hiddenAccess.unlocked.takeIf { it.value }) },
                onMutation = { action, items -> if (!pinGuard.busy) mutations.review(action, items) },
                onTransfer = { kind, items, accepted -> transfers.model.begin(kind, items) { accepted() } },
                onHide = { items, done -> pinGuard.items(items.map { it.key }, items.singleOrNull()?.displayName) { removal ->
                    hiding.hide(items) { hidden ->
                        done()
                        (removal as? com.samiiino.gallery.feature.browse.PinRemoval.Items)?.limitedTo(hidden)?.let(pinGuard::removePins)
                    }
                } },
                onHideAlbum = { album, removal -> hiding.hideAlbum(album) { removal?.let(pinGuard::removePins) } },
                onDetails = details::show,
                onFavorite = favoriting::set,
                onLock = shareLocking?.let { locking -> { lock ->
                    scope.launch {
                        val refused = locking.lock(lock)
                        if (refused == null) activity.openLocked() else snackbar.show(activity.getString(refused), MessageLength.MEDIUM)
                    }
                } },
                proposedFolder = transfers.operation?.browsing,
                newFolderAction = { parent ->
                    if (transfers.operation?.phase == com.samiiino.gallery.library.TransferPhase.PICKING) {
                        com.samiiino.gallery.feature.browse.NewTransferFolderAction(parent) { folder ->
                            transfers.model.proposeFolder(folder)
                        }
                    }
                },
            ))
            val entryBounds = remember(backStack.toList(), routeLayout, density) {
                val routes = RootDestination.entries.map(::RootKey) + backStack.map { it as AppNavKey }
                routes.associate { navContentKey(it) to routeLayout.localBoundsFor(it).toPixels(density.density) }
            }
            val sceneRegions = remember(routeLayout, density) {
                routeLayout.rootRegions.map { it.bounds.toPixels(density.density) }
            }
            val windowRegions = remember(decision, density) {
                decision.contentRegions.map { it.bounds.toPixels(density.density) }
            }
            CompositionLocalProvider(LocalLastViewedMedia provides lastViewedKey,
                LocalMediaTypeBadges provides preferences.isOn(AppToggle.MEDIA_BADGES),
                LocalGridStyle provides remember(preferences.toggles, preferences.choices) { preferences.gridStyle() }) {
                NavDisplay(
                    entries = decoratedEntries,
                    sceneStrategies = listOf(rememberBrowseRetentionStrategy(current, decoratedEntries.last().contentKey,
                        backStack.map { it as AppNavKey }, motion, swipesEnabled = preferences.rootSwipesEnabled(selecting, searchActive),
                        entryBounds = entryBounds, clipRegions = sceneRegions)),
                    onBack = { pop() },
                    modifier = Modifier.layoutBounds(routeLayout.sceneBounds),
                )
            }
            val stripShown = current.showsRootNavigation(selecting, searchActive, motion.displayed, motion.outgoing)
            if (stripShown) {
                val sceneLeft = with(density) { routeLayout.sceneBounds.leftDp.dp.toPx() }
                val sceneTop = with(density) { routeLayout.sceneBounds.topDp.dp.toPx() }
                val routeWidth = with(density) { routeLayout.sceneBounds.widthDp.dp.roundToPx() }
                AdaptiveRootNavigation(
                    selected = GalleryRootDestination.valueOf((rootOfContent(motion.displayed) ?: (backStack.first() as RootKey).destination).name),
                    onSelect = { selected ->
                        val root = selected.toRootDestination()
                        navigation.selectRoot(root)
                        if (hiddenEntry.tap(root == RootDestination.TRASH, android.os.SystemClock.uptimeMillis())) {
                            hiddenAccess.requestOpen(activity)
                        }
                    },
                    decision = decision,
                    swipeProgress = { if (routeWidth == 0) 0f else -motion.swipeOffset / routeWidth },
                    animated = preferences.navigationAnimations,
                    modifier = Modifier.width(maxWidth).height(maxHeight)
                        .clipToRouteRegions(windowRegions)
                        .drawWithContent {
                            val frame = motion.rootChromeFrame(entryBounds)
                            val cover = frame.cover
                            if (cover == null) drawContent()
                            else {
                                val area = Rect(sceneLeft + cover.left, sceneTop + cover.top, sceneLeft + cover.right, sceneTop + cover.bottom)
                                clipRect(area.left, area.top, area.right, area.bottom, ClipOp.Difference) { this@drawWithContent.drawContent() }
                                if (frame.coverAlpha < 1f) clipRect(area.left, area.top, area.right, area.bottom) {
                                    drawContext.canvas.saveLayer(area, Paint().apply { alpha = 1f - frame.coverAlpha })
                                    this@drawWithContent.drawContent()
                                    drawContext.canvas.restore()
                                }
                            }
                        },
                )
            }
            val snackbarBounds = if (current is RootKey && stripShown) decision.contentBounds else routeBounds
            Box(modifier = Modifier.layoutBounds(snackbarBounds)) {
                SnackbarHosts(snackbar, correctionsSnackbar, Modifier.align(Alignment.BottomCenter))
            }
            if (transfers.operation != null) {
                val region = rootLayoutRegions.first()
                com.samiiino.gallery.feature.browse.MediaTransferBar(transfers.model, transfers.destination,
                    Modifier.align(AbsoluteAlignment.BottomLeft)
                        .absoluteOffset(x = (decision.safeBounds.leftDp + region.bounds.leftDp).dp)
                        .width(region.bounds.widthDp.dp).heightIn(max = maxHeight / 2).onSizeChanged { transferBarHeight = it.height })
            }
        }
        }
            }
        viewer.opening()
        com.samiiino.gallery.feature.browse.MediaShareDialogs(sharing)
        com.samiiino.gallery.feature.browse.MediaDetailsSheet(details)
        com.samiiino.gallery.feature.browse.PinGuardDialog(pinGuard, snackbar)
        com.samiiino.gallery.feature.browse.UnpinAfterTrash(pinGuard, mutations)
        com.samiiino.gallery.feature.browse.MediaMutationDialogs(mutations, previewRenderer)
        com.samiiino.gallery.feature.browse.MediaTransferFeedback(transfers.model, snackbar = snackbar)
        com.samiiino.gallery.feature.browse.DateCorrectionsPrompt(dateCorrections, correctionsSnackbar)
        com.samiiino.gallery.feature.browse.MediaHideFeedback(hiding, snackbar)
        com.samiiino.gallery.feature.browse.MediaFavoriteFeedback(favoriting, snackbar)
        com.samiiino.gallery.feature.settings.WhatsNewAfterUpdate(initialPreferences.whatsNewShown,
            com.samiiino.gallery.BuildConfig.VERSION_NAME, preferenceStore::recordWhatsNewShown)
        com.samiiino.gallery.feature.editor.EditRecoveryHost(
            androidx.lifecycle.viewmodel.compose.viewModel(viewModelStoreOwner = activity, factory = hiltViewModelFactory))
    }
}
@Composable
private fun SnackbarHosts(messages: SnackbarHostState, corrections: SnackbarHostState, modifier: Modifier) {
    val actionBar = with(LocalDensity.current) {
        com.samiiino.gallery.design.LocalGalleryActionBarObstruction.current.heightPx.toDp()
    }
    Column(modifier.padding(bottom = actionBar), horizontalAlignment = Alignment.CenterHorizontally) {
        GallerySnackbarHost(messages)
        GallerySnackbarHost(corrections)
    }
}

internal fun AppNavKey?.showsRootNavigation(
    selecting: Boolean = false,
    searchActive: Boolean = false,
    displayed: Any? = null,
    outgoing: Any? = null,
): Boolean = !selecting && !searchActive &&
    (this is RootKey || isRootContent(displayed) || isRootContent(outgoing))


private val NoLastViewed = flowOf<LastViewedMediaState>(LastViewedMediaState.Ready(null))

private fun Modifier.layoutBounds(bounds: GalleryLayoutBounds): Modifier = this
    .absoluteOffset(bounds.leftDp.dp, bounds.topDp.dp)
    .width(bounds.widthDp.dp)
    .height(bounds.heightDp.dp)

internal fun AppTheme.toGalleryThemeMode(): GalleryThemeMode = when (this) {
    AppTheme.SYSTEM -> GalleryThemeMode.SYSTEM
    AppTheme.LIGHT -> GalleryThemeMode.LIGHT
    AppTheme.DARK -> GalleryThemeMode.DARK
}

internal fun AppPalette.toGalleryPalette(): GalleryPalette = when (this) {
    AppPalette.DYNAMIC -> GalleryPalette.DYNAMIC
    AppPalette.VIOLET -> GalleryPalette.VIOLET
    AppPalette.INDIGO -> GalleryPalette.INDIGO
    AppPalette.BLUE -> GalleryPalette.BLUE
    AppPalette.OCEAN -> GalleryPalette.OCEAN
    AppPalette.TEAL -> GalleryPalette.TEAL
    AppPalette.FOREST -> GalleryPalette.FOREST
    AppPalette.LIME -> GalleryPalette.LIME
    AppPalette.AMBER -> GalleryPalette.AMBER
    AppPalette.ORANGE -> GalleryPalette.ORANGE
    AppPalette.RED -> GalleryPalette.RED
    AppPalette.ROSE -> GalleryPalette.ROSE
}
