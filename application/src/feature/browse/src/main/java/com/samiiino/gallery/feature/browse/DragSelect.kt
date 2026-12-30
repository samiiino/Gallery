package com.samiiino.gallery.feature.browse

import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.samiiino.gallery.domain.media.MediaKey
import com.samiiino.gallery.domain.media.MediaTile
import com.samiiino.gallery.library.MediaSelectionScope
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** A selectable tile that is currently composed inside a [DragSelectArea]. */
internal class DragSelectTile {
    var tile: MediaTile? = null
    var model: MediaSelectionViewModel? = null
    var scope: MediaSelectionScope? = null
    var coordinates: LayoutCoordinates? = null
}

internal class DragSelectRegistry {
    val tiles = mutableSetOf<DragSelectTile>()
    var coordinates: LayoutCoordinates? = null
    var dragging = false
    var scrollable: ScrollableState? = null
    var enabled = true
    var vibrate = true
    var scrollFactor = 1f
    var rtl = false

    /** Attached tiles with their bounds in the host's space, in reading order. */
    fun visible(host: LayoutCoordinates): List<Pair<DragSelectTile, Rect>> {
        val area = coordinates?.takeIf { it.isAttached } ?: return emptyList()
        return tiles.mapNotNull { entry ->
            val own = entry.coordinates?.takeIf { it.isAttached } ?: return@mapNotNull null
            if (entry.tile == null) return@mapNotNull null
            // Not clipped, so partly hidden rows stay in order; then moved into the host's space.
            val local = area.localBoundingBoxOf(own, clipBounds = false)
            if (local.width <= 0f || local.height <= 0f) null
            else entry to local.translate(host.localPositionOf(area, Offset.Zero))
        }.sortedWith(compareBy<Pair<DragSelectTile, Rect>> { it.second.top.roundToInt() }
            .thenBy { if (rtl) -it.second.left else it.second.left })
    }
}

internal class DragSelectHostState {
    var coordinates: LayoutCoordinates? = null

    /** The area under the current press. Only areas that are really on screen receive the press. */
    var pressed: DragSelectRegistry? = null
    val areas = mutableSetOf<DragSelectRegistry>()

    /** The pressed area, or the one that replaced it if the screen was rebuilt during the drag. */
    fun live(pressed: DragSelectRegistry, finger: Offset): DragSelectRegistry? {
        if (pressed.coordinates?.isAttached == true) return pressed
        val root = coordinates?.takeIf { it.isAttached } ?: return null
        return areas.lastOrNull { area ->
            val own = area.coordinates?.takeIf { it.isAttached }
            own != null && root.localBoundingBoxOf(own, clipBounds = true).contains(finger)
        }
    }
}

internal val LocalDragSelect = staticCompositionLocalOf<DragSelectRegistry?> { null }
private val LocalDragSelectHost = staticCompositionLocalOf<DragSelectHostState?> { null }

/**
 * Follows swipe selection for every [DragSelectArea] below it. It sits above navigation on purpose:
 * starting a selection rearranges the screen, and a gesture owned by something inside it can be lost.
 */
@Composable
fun DragSelectHost(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val host = remember { DragSelectHostState() }
    val haptics = LocalHapticFeedback.current
    val coroutines = rememberCoroutineScope()
    Box(modifier
        .onGloballyPositioned { host.coordinates = it }
        .pointerInput(host) {
            val edge = EDGE_SCROLL_ZONE.toPx()
            val speed = EDGE_SCROLL_SPEED.toPx()
            awaitEachGesture {
                // The final pass runs after the pressed area has noted itself.
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Final)
                val registry = host.pressed ?: return@awaitEachGesture
                host.pressed = null
                val root = host.coordinates?.takeIf { it.isAttached } ?: return@awaitEachGesture
                if (!registry.enabled) return@awaitEachGesture
                val (anchor, _) = registry.visible(root).firstOrNull { it.second.contains(down.position) }
                    ?: return@awaitEachGesture
                val anchorTile = anchor.tile ?: return@awaitEachGesture
                val model = anchor.model ?: return@awaitEachGesture
                val scope = anchor.scope ?: return@awaitEachGesture
                // Read before the long press is due, so the tile reacting to it first cannot flip the drag to deselecting.
                val before = model.state.value.items.keys.toSet()
                val selecting = before.isNotEmpty()
                // Null means the press was held long enough.
                val started = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                    var result: Boolean? = null
                    while (result == null) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change == null || !change.pressed || event.changes.count { it.pressed } > 1) {
                            result = false
                        } else {
                            val moved = change.position - down.position
                            if (moved.getDistance() > viewConfiguration.touchSlop) {
                                result = selecting && abs(moved.x) > abs(moved.y) * 1.5f
                            }
                        }
                    }
                    result
                } ?: true
                if (!started) return@awaitEachGesture

                val drag = DragSelection(model, scope, anchorTile, before)
                var finger: Offset = down.position
                var scrolling: Job? = null
                fun extend() {
                    val area = host.coordinates?.takeIf { it.isAttached } ?: return
                    val visible = (host.live(registry, finger) ?: return).visible(area).filter { it.first.model === model && it.first.scope == scope }
                    val under = visible.firstOrNull { it.second.contains(finger) }?.first?.tile
                    if (drag.update(visible.mapNotNull { it.first.tile }, under)) {
                        if (registry.vibrate) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                }
                if (registry.vibrate) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                registry.dragging = true
                try {
                    drag.start()
                    scrolling = coroutines.launch {
                        var last = withFrameNanos { it }
                        while (true) {
                            val now = withFrameNanos { it }
                            val seconds = ((now - last) / 1_000_000_000f).coerceAtMost(0.05f)
                            last = now
                            val current = host.live(registry, finger)
                            val own = current?.coordinates?.takeIf { it.isAttached }
                            val frame = host.coordinates?.takeIf { it.isAttached }
                            if (own == null || frame == null) continue
                            val bounds = frame.localBoundingBoxOf(own, clipBounds = true)
                            val pull = when {
                                finger.y < bounds.top + edge -> -((bounds.top + edge - finger.y) / edge).coerceIn(0f, 1f)
                                finger.y > bounds.bottom - edge -> ((finger.y - (bounds.bottom - edge)) / edge).coerceIn(0f, 1f)
                                else -> 0f
                            }
                            // Only scroll once the finger has moved, so holding a tile near an edge stays still.
                            if (pull != 0f && (finger - down.position).getDistance() > viewConfiguration.touchSlop) {
                                drag.forward = pull > 0f
                                current.scrollable?.dispatchRawDelta(pull * speed * current.scrollFactor * seconds)
                            }
                            extend()
                        }
                    }
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        event.changes.forEach { it.consume() }
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        drag.forward = change.position.y >= finger.y
                        finger = change.position
                        extend()
                    }
                } finally {
                    registry.dragging = false
                    scrolling?.cancel()
                }
            }
        }, propagateMinConstraints = true) {
        CompositionLocalProvider(LocalDragSelectHost provides host, content = content)
    }
}

/**
 * Adds swipe selection to a lazy grid: press and hold a tile then drag to select everything in between,
 * or, once selecting, swipe sideways across tiles. Dragging near the top or bottom edge scrolls.
 */
@Composable
internal fun DragSelectArea(state: ScrollableState, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    if (LocalDragSelectHost.current == null) {
        // Screens outside the main shell, such as the picker, bring their own host.
        DragSelectHost(modifier) { DragSelectArea(state, Modifier, content) }
        return
    }
    val host = requireNotNull(LocalDragSelectHost.current)
    val registry = remember { DragSelectRegistry() }
    val style = LocalGridStyle.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    SideEffect {
        registry.scrollable = state
        registry.enabled = style.dragSelect
        registry.vibrate = style.haptics
        registry.scrollFactor = style.scrollSpeed.factor
        registry.rtl = rtl
    }
    DisposableEffect(host, registry) {
        host.areas.add(registry)
        onDispose { host.areas.remove(registry) }
    }
    Box(modifier
        .onGloballyPositioned { registry.coordinates = it }
        .pointerInput(registry, host) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                host.pressed = registry
            }
        }, propagateMinConstraints = true) {
        CompositionLocalProvider(LocalDragSelect provides registry, content = content)
    }
}

/** The range between the tile first pressed and the one under the finger, across scrolled-off rows. */
private class DragSelection(
    private val model: MediaSelectionViewModel,
    private val scope: MediaSelectionScope,
    private val anchor: MediaTile,
    private val before: Set<MediaKey>,
) {
    // With a single item selected, dragging from it extends the selection instead of clearing it.
    private val selecting = anchor.key !in before || before.size == 1
    private val order = mutableListOf<MediaKey>(anchor.key)
    private val known = mutableMapOf(anchor.key to anchor)
    private val touched = mutableSetOf(anchor.key)
    private var end = anchor.key
    private var range = setOf(anchor.key)
    var forward = true

    fun start() = apply()

    fun update(visible: List<MediaTile>, under: MediaTile?): Boolean {
        merge(visible)
        if (under != null) end = under.key
        val from = order.indexOf(anchor.key)
        val to = order.indexOf(end)
        if (from < 0 || to < 0) return false
        val next = order.subList(minOf(from, to), maxOf(from, to) + 1).toSet()
        if (next == range) return false
        range = next
        touched += next
        apply()
        return true
    }

    /** Stitches the tiles on screen into the order seen so far. */
    private fun merge(visible: List<MediaTile>) {
        visible.forEach { known[it.key] = it }
        val keys = visible.map { it.key }.distinct()
        val shared = keys.indexOfFirst { it in order }
        if (shared < 0) {
            if (forward) order.addAll(keys) else order.addAll(0, keys)
            return
        }
        order.addAll(order.indexOf(keys[shared]), keys.subList(0, shared))
        var cursor = order.indexOf(keys[shared])
        for (key in keys.drop(shared + 1)) {
            val at = order.indexOf(key)
            if (at >= 0) cursor = at else order.add(++cursor, key)
        }
    }

    private fun apply() {
        val (on, off) = touched.partition { if (it in range) selecting else it in before }
        model.select(on.mapNotNull(known::get), scope)
        model.deselect(off, scope)
    }
}

private val EDGE_SCROLL_ZONE = 88.dp
private val EDGE_SCROLL_SPEED = 1100.dp
