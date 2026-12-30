package com.samiiino.gallery.feature.viewer

import android.text.format.DateUtils
import android.view.accessibility.AccessibilityManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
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
    val live = video.state.collectAsStateWithLifecycle()
    // The position changes ten times a second; only the slider and the clock read it.
    val state by remember(live) { derivedStateOf { live.value.copy(positionMs = 0) } }
    val position = remember(live) { { live.value.positionMs } }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var menu by rememberSaveable { mutableStateOf<VideoMenu?>(null) }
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
    LaunchedEffect(visible, state.playing, menu, scrub != null, touches, style.autoHideSeconds) {
        // Screen reader users need the controls to stay where they are.
        if (visible && state.playing && menu == null && scrub == null && style.autoHideSeconds > 0 &&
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
                    PlayButton(state.playing, state.ended, toggle)
                }
            }
            AnimatedVisibility(visible && !initial && menu == null, Modifier.align(Alignment.Center), enter = fadeIn(), exit = fadeOut()) {
                Row(
                    Modifier.windowInsetsPadding(insets.only(WindowInsetsSides.Horizontal)),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (style.skipButtons) {
                        PlayerButton(Icons.Rounded.SkipPrevious, stringResource(R.string.viewer_previous),
                            enabled = neighbours.previous != null) { neighbours.previous?.invoke() }
                    }
                    PlayerButton(seekIcon(seekStepSeconds, forward = false),
                        pluralStringResource(R.plurals.viewer_rewind, seekStepSeconds, seekStepSeconds),
                        enabled = seekable, size = 34.dp) {
                        used { video.seek(seekTarget(position(), seekStepSeconds, forward = false)) }
                    }
                    PlayButton(state.playing, state.ended, toggle)
                    PlayerButton(seekIcon(seekStepSeconds, forward = true),
                        pluralStringResource(R.plurals.viewer_forward, seekStepSeconds, seekStepSeconds),
                        enabled = seekable, size = 34.dp) {
                        used { video.seek(seekTarget(position(), seekStepSeconds, forward = true)) }
                    }
                    if (style.skipButtons) {
                        PlayerButton(Icons.Rounded.SkipNext, stringResource(R.string.viewer_next),
                            enabled = neighbours.next != null) { neighbours.next?.invoke() }
                    }
                }
            }
            AnimatedVisibility(visible && !initial, Modifier.align(Alignment.BottomCenter), enter = fadeIn(), exit = fadeOut()) {
                Column(
                    Modifier.fillMaxWidth().background(BAR_SCRIM)
                        .windowInsetsPadding(insets.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
                        .padding(start = 8.dp, end = 8.dp, top = 40.dp, bottom = 4.dp),
                ) {
                    if (state.failed) Failure()
                    ViewerVideoSlider(
                        position = position,
                        durationMs = state.durationMs,
                        scrubbing = scrub,
                        range = extras?.range ?: RepeatRange(),
                        enabled = seekable,
                        description = stringResource(R.string.viewer_seek),
                        onScrub = { scrub = it },
                        onFinished = { used { video.seek(it); video.sample(); scrub = null } },
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        PlayerButton(
                            if (state.muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                            stringResource(if (state.muted) R.string.viewer_unmute else R.string.viewer_mute),
                        ) { used(onToggleMute) }
                        Clock(position, scrub, state.durationMs, remaining) { used { remaining = !remaining } }
                        Spacer(Modifier.weight(1f))
                        if (extras != null) {
                            PlayerButton(Icons.Rounded.Lock, stringResource(R.string.viewer_lock_screen)) { extras.onLock() }
                            extras.onPictureInPicture?.let { float ->
                                PlayerButton(Icons.Rounded.PictureInPictureAlt, stringResource(R.string.viewer_pip)) { float() }
                            }
                            PlayerButton(Icons.Rounded.ScreenRotation, stringResource(R.string.viewer_rotate)) { used(extras.onRotate) }
                            PlayerButton(Icons.Rounded.Settings, stringResource(R.string.viewer_settings)) {
                                video.sample()
                                menu = if (menu == null) VideoMenu.MAIN else null
                                onShowControls()
                            }
                        }
                    }
                }
            }
            val page = menu
            // Keeps the submenu on screen while the menu fades out.
            var lastPage by remember { mutableStateOf(VideoMenu.MAIN) }
            if (page != null) lastPage = page
            if (page != null && extras != null) {
                // Touches outside the menu close it and go no further.
                Box(Modifier.fillMaxSize().pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val changes = awaitPointerEvent().changes
                            val released = changes.any { it.previousPressed && !it.pressed }
                            changes.forEach { it.consume() }
                            if (released) menu = null
                        }
                    }
                })
            }
            AnimatedVisibility(
                page != null && extras != null,
                Modifier.align(Alignment.BottomEnd)
                    .windowInsetsPadding(insets.only(WindowInsetsSides.Vertical + WindowInsetsSides.Horizontal))
                    .padding(start = 12.dp, end = 12.dp, top = 64.dp, bottom = 84.dp),
                enter = fadeIn() + scaleIn(initialScale = 0.92f, transformOrigin = TransformOrigin(1f, 1f)),
                exit = fadeOut() + scaleOut(targetScale = 0.92f, transformOrigin = TransformOrigin(1f, 1f)),
            ) {
                if (extras != null) {
                    ViewerVideoSettings(
                        page = lastPage,
                        open = page != null,
                        speed = state.speed,
                        scaling = state.scaling,
                        loop = state.loop,
                        extras = extras,
                        position = position,
                        onPage = { menu = it },
                        onSpeed = video::setSpeed,
                        onScaling = video::setScaling,
                        onLoop = video::setLoop,
                        onStep = { forward ->
                            video.pause()
                            video.sample()
                            video.seek(video.state.value.positionMs + if (forward) FRAME_MS else -FRAME_MS)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun Clock(position: () -> Long, scrub: Long?, durationMs: Long, remaining: Boolean, onClick: () -> Unit) {
    // Only recomposes when the shown second changes.
    val shown by remember(position, scrub) { derivedStateOf { (scrub ?: position()) / 1000 } }
    val elapsed = DateUtils.formatElapsedTime(shown)
    val end = if (remaining) "−" + DateUtils.formatElapsedTime((durationMs / 1000 - shown).coerceAtLeast(0))
        else DateUtils.formatElapsedTime(durationMs / 1000)
    Text(
        "$elapsed / $end",
        Modifier.clip(CircleShape).clickable(onClick = onClick).padding(horizontal = 6.dp, vertical = 8.dp),
        color = Color.White,
        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum", textDirection = TextDirection.Ltr),
        maxLines = 1,
    )
}

@Composable
private fun PlayButton(playing: Boolean, ended: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(72.dp),
        colors = IconButtonDefaults.iconButtonColors(containerColor = Color.Black.copy(alpha = 0.45f), contentColor = Color.White)) {
        Icon(
            when {
                ended -> Icons.Rounded.Replay
                playing -> Icons.Rounded.Pause
                else -> Icons.Rounded.PlayArrow
            },
            stringResource(when {
                ended -> R.string.viewer_replay
                playing -> R.string.viewer_pause
                else -> R.string.viewer_play
            }),
            Modifier.size(44.dp),
        )
    }
}

@Composable
private fun PlayerButton(icon: ImageVector, label: String, enabled: Boolean = true, size: Dp = 24.dp, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.widthIn(min = 44.dp).size(48.dp),
        colors = IconButtonDefaults.iconButtonColors(contentColor = Color.White,
            disabledContentColor = Color.White.copy(alpha = 0.3f))) {
        Icon(icon, label, Modifier.size(size))
    }
}

@Composable
private fun Failure() {
    Text(stringResource(R.string.viewer_load_failed), color = Color.White, style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.padding(bottom = 8.dp))
}

private const val FRAME_MS = 33L
private val BAR_SCRIM = Brush.verticalGradient(0f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.75f))
