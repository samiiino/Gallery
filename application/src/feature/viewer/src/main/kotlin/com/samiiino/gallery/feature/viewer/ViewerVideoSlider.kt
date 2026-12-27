package com.samiiino.gallery.feature.viewer

import android.text.format.DateUtils
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/**
 * A thin seek bar. [position] is read while drawing, so playback moving the thumb does not recompose anything.
 */
@Composable
internal fun ViewerVideoSlider(
    position: () -> Long,
    durationMs: Long,
    scrubbing: Long?,
    range: RepeatRange,
    enabled: Boolean,
    description: String,
    onScrub: (Long) -> Unit,
    onFinished: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = MaterialTheme.colorScheme.primary
    val scrub by rememberUpdatedState(onScrub)
    val finish by rememberUpdatedState(onFinished)
    val span = durationMs.coerceAtLeast(1)
    BoxWithConstraints(modifier.fillMaxWidth().height(28.dp)) {
        Canvas(
            Modifier.fillMaxSize()
                .semantics {
                    contentDescription = description
                    progressBarRangeInfo = ProgressBarRangeInfo(position().toFloat().coerceIn(0f, span.toFloat()), 0f..span.toFloat())
                    if (enabled) setProgress { target -> finish(target.toLong()); true }
                }
                .pointerInput(span, enabled) {
                    if (!enabled) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        down.consume()
                        fun at(x: Float) = (((x - THUMB.toPx()) / (size.width - THUMB.toPx() * 2)).coerceIn(0f, 1f) * span).toLong()
                        var target = at(down.position.x)
                        scrub(target)
                        while (true) {
                            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                            change.consume()
                            if (!change.pressed) break
                            target = at(change.position.x)
                            scrub(target)
                        }
                        finish(target)
                    }
                },
        ) {
            val start = THUMB.toPx()
            val length = size.width - start * 2
            val track = TRACK.toPx()
            val top = center.y - track / 2
            val corner = CornerRadius(track / 2)
            fun x(ms: Long) = start + length * (ms.toFloat() / span).coerceIn(0f, 1f)
            val now = x(scrubbing ?: position())
            drawRoundRect(Color.White.copy(alpha = 0.3f), Offset(start, top), Size(length, track), corner)
            drawRoundRect(accent, Offset(start, top), Size(now - start, track), corner)
            if (range.startMs >= 0) {
                val from = x(range.startMs)
                val to = if (range.active) x(range.endMs) else from
                drawRect(Color.White, Offset(from, top - track), Size(2.dp.toPx(), track * 3))
                if (range.active) drawRect(Color.White, Offset(to, top - track), Size(2.dp.toPx(), track * 3))
            }
            drawCircle(Color.White, if (scrubbing != null) start else start * 0.75f, Offset(now, center.y))
        }
        if (scrubbing != null) {
            val fraction = (scrubbing.toFloat() / span).coerceIn(0f, 1f)
            Text(
                DateUtils.formatElapsedTime(scrubbing / 1000),
                Modifier.align(Alignment.TopStart)
                    .offset(x = (maxWidth - BUBBLE) * fraction, y = (-32).dp)
                    .width(BUBBLE)
                    .background(Color.Black.copy(alpha = 0.8f), RoundedCornerShape(8.dp))
                    .padding(vertical = 4.dp),
                color = Color.White,
                style = MaterialTheme.typography.labelLarge,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private val THUMB = 8.dp
private val TRACK = 4.dp
private val BUBBLE = 72.dp
