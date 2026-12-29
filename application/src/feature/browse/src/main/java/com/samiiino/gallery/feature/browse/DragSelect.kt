package com.samiiino.gallery.feature.browse

import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.getValue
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

    /** Attached tiles with their bounds in the area's space, in reading order. */
    fun visible(rtl: Boolean): List<Pair<DragSelectTile, Rect>> {
        val area = coordinates?.takeIf { it.isAttached } ?: return emptyList()
        return tiles.mapNotNull { entry ->
            val own = entry.coordinates?.takeIf { it.isAttached } ?: return@mapNotNull null
            if (entry.tile == null) return@mapNotNull null
            val bounds = area.localBoundingBoxOf(own, clipBounds = false)
            if (bounds.width <= 0f || bounds.height <= 0f) null else entry to bounds
        }.sortedWith(compareBy<Pair<DragSelectTile, Rect>> { it.second.top.roundToInt() }
            .thenBy { if (rtl) -it.second.left else it.second.left })
    }
}

internal val LocalDragSelect = staticCompositionLocalOf<DragSelectRegistry?> { null }

/**
 * Adds swipe selection to a lazy grid: press and hold a tile then drag to select everything in between,
 * or, once selecting, swipe sideways across tiles. Dragging near the top or bottom edge scrolls.
 */
@Composable
internal fun DragSelectArea(state: ScrollableState, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val registry = remember { DragSelectRegistry() }
    val enabled by rememberUpdatedState(LocalGridStyle.current.dragSelect)
    val rtl by rememberUpdatedState(LocalLayoutDirection.current == LayoutDirection.Rtl)
    val haptics = LocalHapticFeedback.current
    val vibrate by rememberUpdatedState(LocalGridStyle.current.haptics)
    val scrollFactor by rememberUpdatedState(LocalGridStyle.current.scrollSpeed.factor)
    val coroutines = rememberCoroutineScope()
    Box(modifier
        .onGloballyPositioned { registry.coordinates = it }
        .pointerInput(registry, state) {
            val edge = EDGE_SCROLL_ZONE.toPx()
            val speed = EDGE_SCROLL_SPEED.toPx()
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                if (!enabled) return@awaitEachGesture
                val (anchor, _) = registry.visible(rtl).firstOrNull { it.second.contains(down.position) }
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
                    val visible = registry.visible(rtl).filter { it.first.model === model && it.first.scope == scope }
                    val under = visible.firstOrNull { it.second.contains(finger) }?.first?.tile
                    if (drag.update(visible.mapNotNull { it.first.tile }, under)) {
                        if (vibrate) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                }
                if (vibrate) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                registry.dragging = true
                try {
                    drag.start()
                    scrolling = coroutines.launch {
                        var last = withFrameNanos { it }
                        while (true) {
                            val now = withFrameNanos { it }
                            val seconds = ((now - last) / 1_000_000_000f).coerceAtMost(0.05f)
                            last = now
                            val height = size.height.toFloat()
                            val pull = when {
                                finger.y < edge -> -((edge - finger.y) / edge).coerceIn(0f, 1f)
                                finger.y > height - edge -> ((finger.y - (height - edge)) / edge).coerceIn(0f, 1f)
                                else -> 0f
                            }
                            // Only scroll once the finger has moved, so holding a tile near an edge stays still.
                            if (pull != 0f && (finger - down.position).getDistance() > viewConfiguration.touchSlop) {
                                drag.forward = pull > 0f
                                state.dispatchRawDelta(pull * speed * scrollFactor * seconds)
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
    private val selecting = anchor.key !in before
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
