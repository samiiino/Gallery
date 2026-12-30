package com.samiiino.gallery.feature.viewer

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.samiiino.gallery.media.VideoScaling

internal val PLAYBACK_SPEEDS = listOf(0.25f, 0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f, 3f)
internal val SLEEP_MINUTES = listOf(0, 10, 20, 30, 60)
internal const val MIN_RANGE_MS = 500L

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
    val onPictureInPicture: (() -> Unit)? = null,
)

internal enum class VideoMenu { MAIN, SPEED, PICTURE, REPEAT, SLEEP }

@Composable
internal fun ViewerVideoSettings(
    page: VideoMenu,
    open: Boolean,
    speed: Float,
    scaling: VideoScaling,
    loop: Boolean,
    extras: VideoExtras,
    position: () -> Long,
    onPage: (VideoMenu?) -> Unit,
    onSpeed: (Float) -> Unit,
    onScaling: (VideoScaling) -> Unit,
    onLoop: (Boolean) -> Unit,
    onStep: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(enabled = open) { onPage(if (page == VideoMenu.MAIN) null else VideoMenu.MAIN) }
    val normal = stringResource(R.string.viewer_normal)
    val off = stringResource(R.string.viewer_off)
    AnimatedContent(
        page,
        modifier.widthIn(max = 300.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MENU_COLOR),
        label = "video-menu",
    ) { shown ->
        Column(Modifier.verticalScroll(rememberScrollState()).padding(vertical = 6.dp)) {
            if (shown != VideoMenu.MAIN) {
                Entry(stringResource(title(shown)), leading = Icons.AutoMirrored.Rounded.ArrowBack) { onPage(VideoMenu.MAIN) }
            }
            when (shown) {
                VideoMenu.MAIN -> {
                    Entry(stringResource(R.string.viewer_speed), Icons.Rounded.Speed,
                        value = if (speed == 1f) normal else speedText(speed), opens = true) { onPage(VideoMenu.SPEED) }
                    Entry(stringResource(R.string.viewer_picture), Icons.Rounded.AspectRatio,
                        value = stringResource(label(scaling)), opens = true) { onPage(VideoMenu.PICTURE) }
                    Entry(stringResource(R.string.viewer_repeat), Icons.Rounded.Repeat, value = when {
                        extras.range.active -> stringResource(R.string.viewer_ab)
                        loop -> stringResource(R.string.viewer_loop_short)
                        else -> off
                    }, opens = true) { onPage(VideoMenu.REPEAT) }
                    Entry(stringResource(R.string.viewer_sleep_timer), Icons.Rounded.Bedtime,
                        value = if (extras.sleepMinutes == 0) off
                            else stringResource(R.string.viewer_minutes, extras.sleepMinutes), opens = true) { onPage(VideoMenu.SLEEP) }
                    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { onStep(false) }) {
                            Icon(Icons.Rounded.SkipPrevious, stringResource(R.string.viewer_frame_back), tint = Color.White)
                        }
                        Text(stringResource(R.string.viewer_frame_step), Modifier.weight(1f), color = Color.White,
                            style = MaterialTheme.typography.bodyMedium)
                        IconButton(onClick = { onStep(true) }) {
                            Icon(Icons.Rounded.SkipNext, stringResource(R.string.viewer_frame_forward), tint = Color.White)
                        }
                    }
                }
                VideoMenu.SPEED -> PLAYBACK_SPEEDS.forEach {
                    Entry(if (it == 1f) normal else speedText(it), checked = it == speed) { onSpeed(it) }
                }
                VideoMenu.PICTURE -> VideoScaling.entries.forEach {
                    Entry(stringResource(label(it)), checked = it == scaling) { onScaling(it) }
                }
                VideoMenu.REPEAT -> {
                    Entry(off, checked = !loop && extras.range.startMs < 0) { onLoop(false); extras.onRange(RepeatRange()) }
                    Entry(stringResource(R.string.viewer_loop), checked = loop && extras.range.startMs < 0) {
                        onLoop(true)
                        extras.onRange(RepeatRange())
                    }
                    Entry(
                        stringResource(when {
                            extras.range.startMs < 0 -> R.string.viewer_set_a
                            !extras.range.active -> R.string.viewer_set_b
                            else -> R.string.viewer_clear_ab
                        }),
                        checked = extras.range.active,
                    ) { extras.onRange(nextRange(extras.range, position())) }
                }
                VideoMenu.SLEEP -> SLEEP_MINUTES.forEach { minutes ->
                    Entry(if (minutes == 0) off else stringResource(R.string.viewer_minutes, minutes),
                        checked = extras.sleepMinutes == minutes) { extras.onSleep(minutes) }
                }
            }
        }
    }
}

/** One button or menu row that walks through setting A, setting B and clearing both. */
internal fun nextRange(range: RepeatRange, positionMs: Long): RepeatRange = when {
    range.startMs < 0 -> RepeatRange(startMs = positionMs)
    range.active -> RepeatRange()
    positionMs > range.startMs + MIN_RANGE_MS -> RepeatRange(range.startMs, positionMs)
    else -> range
}

private fun title(page: VideoMenu): Int = when (page) {
    VideoMenu.MAIN -> R.string.viewer_settings
    VideoMenu.SPEED -> R.string.viewer_speed
    VideoMenu.PICTURE -> R.string.viewer_picture
    VideoMenu.REPEAT -> R.string.viewer_repeat
    VideoMenu.SLEEP -> R.string.viewer_sleep_timer
}

private fun label(scaling: VideoScaling): Int = when (scaling) {
    VideoScaling.FIT -> R.string.viewer_fit
    VideoScaling.FILL -> R.string.viewer_fill
    VideoScaling.STRETCH -> R.string.viewer_stretch
}

@Composable
private fun Entry(
    text: String,
    leading: ImageVector? = null,
    value: String? = null,
    opens: Boolean = false,
    checked: Boolean? = null,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (checked != null) {
            if (checked) Icon(Icons.Rounded.Check, null, Modifier.size(20.dp), tint = Color.White)
            else Spacer(Modifier.width(20.dp))
        }
        if (leading != null) Icon(leading, null, Modifier.size(20.dp), tint = Color.White)
        Text(text, Modifier.weight(1f), color = Color.White, style = MaterialTheme.typography.bodyMedium)
        if (value != null) Text(value, color = Color.White.copy(alpha = 0.6f), style = MaterialTheme.typography.bodyMedium)
        if (opens) Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, Modifier.size(20.dp), tint = Color.White.copy(alpha = 0.6f))
    }
}

private val MENU_COLOR = Color(0xF2161618)
