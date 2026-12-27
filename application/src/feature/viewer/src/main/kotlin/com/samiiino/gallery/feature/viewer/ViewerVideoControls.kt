package com.samiiino.gallery.feature.viewer

import android.text.format.DateUtils
import android.view.accessibility.AccessibilityManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.samiiino.gallery.design.GalleryPlayPauseButton
import com.samiiino.gallery.design.GallerySeekBar
import com.samiiino.gallery.design.GallerySeekScrimTrackInactiveAlpha
import com.samiiino.gallery.media.VideoScaling
import com.samiiino.gallery.media.VideoSessionEngine
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

/** How the video control panel looks and behaves, taken from the viewer settings. */
internal data class VideoPanelStyle(
    val autoHideSeconds: Int = 4,
    val skipButtons: Boolean = true,
    val remainingTime: Boolean = false,
)

/** Moves to the neighbouring item; null when there is none on that side. */
internal class VideoNeighbours(val previous: (() -> Unit)? = null, val next: (() -> Unit)? = null)

@Composable
internal fun ViewerVideoControls(
    video: VideoSessionEngine,
    visible: Boolean,
    insets: WindowInsets,
    onShowControls: () -> Unit,
    modifier: Modifier = Modifier,
    seekStepSeconds: Int = 5,
    onToggleMute: () -> Unit = video::toggleMute,
    extras: VideoExtras? = null,
    style: VideoPanelStyle = VideoPanelStyle(),
    neighbours: VideoNeighbours = VideoNeighbours(),
    onHideControls: () -> Unit = {},
) {
    val state by video.state.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var options by rememberSaveable { mutableStateOf(false) }
    var scrub by remember(state.key, visible) { mutableStateOf<Long?>(null) }
    var remaining by rememberSaveable(style.remainingTime) { mutableStateOf(style.remainingTime) }
    var touches by remember { mutableIntStateOf(0) }
    LaunchedEffect(state.key, state.playing, visible, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            if (visible) video.sample()
            if (visible && state.playing) while (isActive) {
                video.sample()
                delay(100)
            }
        }
    }
    val accessibility = LocalContext.current.getSystemService(AccessibilityManager::class.java)
    val hide by rememberUpdatedState(onHideControls)
    LaunchedEffect(visible, state.playing, options, scrub != null, touches, style.autoHideSeconds) {
        // Screen reader users need the controls to stay where they are.
        if (visible && state.playing && !options && scrub == null && style.autoHideSeconds > 0 &&
            accessibility?.isTouchExplorationEnabled != true) {
            delay(style.autoHideSeconds * 1_000L)
            hide()
        }
    }
    fun used(action: () -> Unit) {
        touches++
        action()
    }
    val initial = !state.playbackRequested
    val seekable = state.durationMs > 0 && !state.failed
    val toggle = { used { video.togglePlayback(); onShowControls() } }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(modifier) {
            if (initial || (state.failed && !visible)) {
                Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (state.failed) Failure()
                    PlayButton(state.playing, state.ended, 88, toggle)
                }
            }
            AnimatedVisibility(visible && !initial, Modifier.fillMaxSize(), enter = fadeIn(), exit = fadeOut()) {
                Box(Modifier.fillMaxSize()) {
                    Row(
                        Modifier.align(Alignment.Center).windowInsetsPadding(insets.only(WindowInsetsSides.Horizontal)),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (style.skipButtons) {
                            RoundButton(Icons.Rounded.SkipPrevious, stringResource(R.string.viewer_previous),
                                enabled = neighbours.previous != null) { neighbours.previous?.invoke() }
                        }
                        RoundButton(seekIcon(seekStepSeconds, forward = false),
                            pluralStringResource(R.plurals.viewer_rewind, seekStepSeconds, seekStepSeconds), enabled = seekable) {
                            used { video.seek(seekTarget(state.positionMs, seekStepSeconds, forward = false)) }
                        }
                        PlayButton(state.playing, state.ended, 76, toggle)
                        RoundButton(seekIcon(seekStepSeconds, forward = true),
                            pluralStringResource(R.plurals.viewer_forward, seekStepSeconds, seekStepSeconds), enabled = seekable) {
                            used { video.seek(seekTarget(state.positionMs, seekStepSeconds, forward = true)) }
                        }
                        if (style.skipButtons) {
                            RoundButton(Icons.Rounded.SkipNext, stringResource(R.string.viewer_next),
                                enabled = neighbours.next != null) { neighbours.next?.invoke() }
                        }
                    }
                }
            }
            AnimatedVisibility(
                visible && !initial,
                Modifier.align(Alignment.BottomCenter),
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 },
            ) {
                Column(
                    Modifier.fillMaxWidth().background(PANEL_SCRIM)
                        .windowInsetsPadding(insets.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
                        .padding(start = 12.dp, end = 12.dp, top = 32.dp, bottom = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Column(
                        Modifier.widthIn(max = 720.dp).fillMaxWidth().clip(RoundedCornerShape(28.dp))
                            .background(PANEL_COLOR).padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (state.failed) Failure()
                        val shownMs = scrub ?: state.positionMs
                        val elapsed = DateUtils.formatElapsedTime(shownMs / 1000)
                        val total = DateUtils.formatElapsedTime(state.durationMs / 1000)
                        val end = if (remaining) "−" + DateUtils.formatElapsedTime((state.durationMs - shownMs).coerceAtLeast(0) / 1000)
                            else total
                        val time = stringResource(R.string.viewer_playback_time, elapsed, total)
                        val seekLabel = stringResource(R.string.viewer_seek)
                        val timeStyle = MaterialTheme.typography.labelLarge.copy(
                            fontFeatureSettings = "tnum", textDirection = TextDirection.Ltr)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(elapsed, color = Color.White, style = timeStyle)
                            GallerySeekBar(
                                positionMs = shownMs,
                                durationMs = state.durationMs,
                                onScrub = { scrub = it },
                                onScrubFinished = { used { scrub?.let(video::seek); scrub = null } },
                                modifier = Modifier.weight(1f).semantics { contentDescription = seekLabel; stateDescription = time },
                                playing = state.playing && !state.ended,
                                enabled = seekable,
                                inactive = Color.White.copy(alpha = GallerySeekScrimTrackInactiveAlpha),
                            )
                            Text(end, color = Color.White, style = timeStyle,
                                modifier = Modifier.clip(CircleShape).clickable { used { remaining = !remaining } }.padding(4.dp))
                        }
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            if (extras != null) {
                                Action(Icons.Rounded.ScreenRotation, stringResource(R.string.viewer_rotate)) { used(extras.onRotate) }
                                Action(Icons.Rounded.Lock, stringResource(R.string.viewer_lock_short)) { extras.onLock() }
                                Action(Icons.Rounded.Speed, speedText(state.speed), active = state.speed != 1f) { options = true }
                            }
                            Action(
                                Icons.Rounded.AspectRatio,
                                stringResource(when (state.scaling) {
                                    VideoScaling.FIT -> R.string.viewer_fit
                                    VideoScaling.FILL -> R.string.viewer_fill
                                    VideoScaling.STRETCH -> R.string.viewer_stretch
                                }),
                                active = state.scaling != VideoScaling.FIT,
                            ) { used { video.setScaling(VideoScaling.entries[(state.scaling.ordinal + 1) % VideoScaling.entries.size]) } }
                            Action(if (state.loop) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                                stringResource(R.string.viewer_loop_short), active = state.loop) { used { video.setLoop(!state.loop) } }
                            if (extras != null) {
                                val range = extras.range
                                Action(
                                    Icons.Rounded.Repeat,
                                    stringResource(when {
                                        range.startMs < 0 -> R.string.viewer_set_a
                                        !range.active -> R.string.viewer_set_b
                                        else -> R.string.viewer_clear_ab
                                    }),
                                    active = range.startMs >= 0,
                                ) { used { extras.onRange(nextRange(range, state.positionMs)) } }
                            }
                            Action(
                                if (state.muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                stringResource(if (state.muted) R.string.viewer_unmute else R.string.viewer_mute),
                                active = state.muted,
                            ) { used(onToggleMute) }
                            if (extras != null) {
                                Action(
                                    Icons.Rounded.Bedtime,
                                    if (extras.sleepMinutes > 0) stringResource(R.string.viewer_minutes, extras.sleepMinutes)
                                        else stringResource(R.string.viewer_sleep_short),
                                    active = extras.sleepMinutes > 0,
                                ) { options = true }
                                Action(Icons.Rounded.MoreHoriz, stringResource(R.string.viewer_more)) { options = true }
                            }
                        }
                    }
                }
            }
        }
    }
    if (options && extras != null) {
        ViewerVideoOptions(
            speed = state.speed,
            scaling = state.scaling,
            loop = state.loop,
            positionMs = state.positionMs,
            extras = extras,
            onSpeed = video::setSpeed,
            onScaling = video::setScaling,
            onLoop = video::setLoop,
            onStep = { forward ->
                video.pause()
                video.sample()
                video.seek(video.state.value.positionMs + if (forward) FRAME_MS else -FRAME_MS)
            },
            onDismiss = { options = false },
        )
    }
}

/** One button that walks through setting A, setting B and clearing both. */
internal fun nextRange(range: RepeatRange, positionMs: Long): RepeatRange = when {
    range.startMs < 0 -> RepeatRange(startMs = positionMs)
    range.active -> RepeatRange()
    positionMs > range.startMs + MIN_RANGE_MS -> RepeatRange(range.startMs, positionMs)
    else -> range
}

@Composable
private fun PlayButton(playing: Boolean, ended: Boolean, size: Int, onClick: () -> Unit) {
    GalleryPlayPauseButton(
        playing = playing && !ended,
        onClick = onClick,
        contentDescription = stringResource(when {
            ended -> R.string.viewer_replay
            playing -> R.string.viewer_pause
            else -> R.string.viewer_play
        }),
        size = size.dp,
        icon = when {
            ended -> Icons.Rounded.Replay
            playing -> Icons.Rounded.Pause
            else -> Icons.Rounded.PlayArrow
        },
    )
}

@Composable
private fun RoundButton(icon: ImageVector, label: String, enabled: Boolean = true, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(48.dp),
        colors = IconButtonDefaults.iconButtonColors(
            containerColor = PANEL_COLOR, contentColor = Color.White,
            disabledContainerColor = PANEL_COLOR.copy(alpha = 0.2f), disabledContentColor = Color.White.copy(alpha = 0.3f)),
    ) {
        Icon(icon, label)
    }
}

@Composable
private fun Action(icon: ImageVector, label: String, active: Boolean = false, onClick: () -> Unit) {
    val tint = if (active) MaterialTheme.colorScheme.primary else Color.White
    Column(
        Modifier.clip(RoundedCornerShape(16.dp)).clickable(role = Role.Button, onClick = onClick)
            .widthIn(min = 60.dp).padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        Text(label, color = tint, style = MaterialTheme.typography.labelSmall, maxLines = 1)
    }
}

@Composable
private fun Failure() {
    Text(stringResource(R.string.viewer_load_failed), color = Color.White, style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.padding(bottom = 8.dp))
}

private const val FRAME_MS = 33L
private val PANEL_COLOR = Color.Black.copy(alpha = 0.6f)
private val PANEL_SCRIM = Brush.verticalGradient(0f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.6f))
