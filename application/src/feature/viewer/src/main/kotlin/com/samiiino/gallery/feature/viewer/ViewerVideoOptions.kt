package com.samiiino.gallery.feature.viewer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.samiiino.gallery.media.VideoScaling

internal val PLAYBACK_SPEEDS = listOf(0.25f, 0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f, 3f)
internal val SLEEP_MINUTES = listOf(0, 10, 20, 30, 60)

/** A-B repeat points; -1 means not set. */
internal data class RepeatRange(val startMs: Long = -1, val endMs: Long = -1) {
    val active: Boolean get() = startMs >= 0 && endMs > startMs
}

internal class VideoExtras(
    val range: RepeatRange,
    val sleepMinutes: Int,
    val onRange: (RepeatRange) -> Unit,
    val onSleep: (Int) -> Unit,
    val onRotate: () -> Unit,
    val onLock: () -> Unit,
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun ViewerVideoOptions(
    speed: Float,
    scaling: VideoScaling,
    loop: Boolean,
    positionMs: Long,
    extras: VideoExtras,
    onSpeed: (Float) -> Unit,
    onScaling: (VideoScaling) -> Unit,
    onLoop: (Boolean) -> Unit,
    onStep: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Section(R.string.viewer_speed) {
                PLAYBACK_SPEEDS.forEach { Choice(speedText(it), speed == it) { onSpeed(it) } }
            }
            Section(R.string.viewer_picture) {
                Choice(stringResource(R.string.viewer_fit), scaling == VideoScaling.FIT) { onScaling(VideoScaling.FIT) }
                Choice(stringResource(R.string.viewer_fill), scaling == VideoScaling.FILL) { onScaling(VideoScaling.FILL) }
                Choice(stringResource(R.string.viewer_stretch), scaling == VideoScaling.STRETCH) { onScaling(VideoScaling.STRETCH) }
            }
            Section(R.string.viewer_repeat) {
                Choice(stringResource(R.string.viewer_loop), loop) { onLoop(!loop) }
                Choice(stringResource(R.string.viewer_set_a), extras.range.startMs >= 0) {
                    extras.onRange(RepeatRange(startMs = positionMs))
                }
                Choice(stringResource(R.string.viewer_set_b), extras.range.active) {
                    val start = extras.range.startMs.coerceAtLeast(0)
                    if (positionMs > start + MIN_RANGE_MS) extras.onRange(RepeatRange(start, positionMs))
                }
                if (extras.range.startMs >= 0) {
                    Choice(stringResource(R.string.viewer_clear_ab), false) { extras.onRange(RepeatRange()) }
                }
            }
            Section(R.string.viewer_sleep_timer) {
                SLEEP_MINUTES.forEach { minutes ->
                    Choice(
                        if (minutes == 0) stringResource(R.string.viewer_off) else stringResource(R.string.viewer_minutes, minutes),
                        extras.sleepMinutes == minutes,
                    ) { extras.onSleep(minutes) }
                }
            }
            Section(R.string.viewer_tools) {
                FilledTonalButton(onClick = { onStep(false) }) { Text(stringResource(R.string.viewer_frame_back)) }
                FilledTonalButton(onClick = { onStep(true) }) { Text(stringResource(R.string.viewer_frame_forward)) }
                FilledTonalButton(onClick = { onDismiss(); extras.onRotate() }) { Text(stringResource(R.string.viewer_rotate)) }
                FilledTonalButton(onClick = { onDismiss(); extras.onLock() }) { Text(stringResource(R.string.viewer_lock_screen)) }
            }
        }
    }
}

internal const val MIN_RANGE_MS = 500L

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Section(title: Int, content: @Composable () -> Unit) {
    Text(stringResource(title), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { content() }
}

@Composable
private fun Choice(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(selected = selected, onClick = onClick, label = { Text(label) })
}
