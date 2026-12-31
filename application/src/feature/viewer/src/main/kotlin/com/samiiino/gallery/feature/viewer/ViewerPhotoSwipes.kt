package com.samiiino.gallery.feature.viewer

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/** One finger swipes up or down on a fitted photo that the user gave an action to. */
internal fun Modifier.photoSwipes(
    up: Boolean,
    down: Boolean,
    enabled: () -> Boolean,
    onSwipe: (up: Boolean) -> Unit,
): Modifier = if (!up && !down) this else pointerInput(up, down) {
    val distance = 72.dp.toPx()
    awaitEachGesture {
        val first = awaitFirstDown(requireUnconsumed = false)
        if (!enabled()) return@awaitEachGesture
        var taken = false
        while (true) {
            val change = awaitPointerEvent().changes.singleOrNull()?.takeIf { it.id == first.id } ?: break
            if (!taken && change.isConsumed) break
            val delta = change.position - first.position
            if (!taken && delta.getDistance() > viewConfiguration.touchSlop) {
                val wanted = abs(delta.y) > abs(delta.x) && (if (delta.y < 0) up else down)
                if (!wanted) break
                taken = true
            }
            if (taken) change.consume()
            if (!change.pressed) {
                if (taken && abs(delta.y) > distance) onSwipe(delta.y < 0)
                break
            }
        }
    }
}
