package com.samiiino.gallery.feature.viewer

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.media.AudioManager
import android.provider.Settings
import android.text.format.DateUtils
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.samiiino.gallery.design.GalleryOverlayPill
import com.samiiino.gallery.preferences.VideoSide
import com.samiiino.gallery.preferences.VideoTapAction
import com.samiiino.gallery.media.VideoSessionEngine
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

private const val SIDE_ZONE = 0.35f
private const val SWIPE_SEEK_SPAN_MS = 90_000L
private const val HUD_MILLIS = 800L

/** Same value as WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE. */
internal const val NO_BRIGHTNESS_OVERRIDE = -1f

internal enum class VideoDrag { BRIGHTNESS, VOLUME, SEEK }

/** Which drag a movement starts, or null to leave it to the pager and swipe-to-close. */
internal fun videoDrag(
    startFraction: Float, dx: Float, dy: Float, brightness: Boolean, volume: Boolean, seek: Boolean,
    left: VideoSide = VideoSide.BRIGHTNESS, right: VideoSide = VideoSide.VOLUME,
): VideoDrag? =
    if (abs(dy) > abs(dx)) {
        val side = when {
            startFraction < SIDE_ZONE -> left
            startFraction > 1f - SIDE_ZONE -> right
            else -> VideoSide.NOTHING
        }
        when {
            side == VideoSide.BRIGHTNESS && brightness -> VideoDrag.BRIGHTNESS
            side == VideoSide.VOLUME && volume -> VideoDrag.VOLUME
            else -> null
        }
    } else VideoDrag.SEEK.takeIf { seek }

internal tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

internal fun Activity.windowBrightness(): Float {
    val own = window.attributes.screenBrightness
    if (own >= 0f) return own
    return (Settings.System.getInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128) / 255f).coerceIn(0f, 1f)
}

internal fun Activity.setWindowBrightness(value: Float) {
    window.attributes = window.attributes.apply { screenBrightness = value }
}

@Composable
internal fun ViewerVideoGestures(
    video: VideoSessionEngine?,
    settings: ViewerSettings,
    description: String,
    toggleLabel: String,
    onTap: () -> Unit,
    onBrightness: (Float) -> Unit,
    onToggleMute: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val currentSettings by rememberUpdatedState(settings)
    val currentTap by rememberUpdatedState(onTap)
    val currentBrightness by rememberUpdatedState(onBrightness)
    val currentMute by rememberUpdatedState(onToggleMute)
    var hud by remember { mutableStateOf<String?>(null) }
    var hudSerial by remember { mutableStateOf(0) }
    var holding by remember { mutableStateOf(false) }
    fun show(text: String) {
        hud = text
        hudSerial++
    }
    LaunchedEffect(hudSerial, holding) {
        if (!holding) {
            delay(HUD_MILLIS)
            hud = null
        }
    }
    val brightnessLabel = stringResource(R.string.viewer_brightness_level)
    val volumeLabel = stringResource(R.string.viewer_volume_level)
    var restoreSpeed by remember(video) { mutableStateOf<Float?>(null) }
    fun endHold() {
        restoreSpeed?.let { video?.setSpeed(it) }
        restoreSpeed = null
        holding = false
    }
    DisposableEffect(video) { onDispose { endHold() } }

    Box(
        modifier
            .semantics {
                contentDescription = description
                onClick(toggleLabel) { currentTap(); true }
            }
            .pointerInput(video) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val slop = viewConfiguration.touchSlop
                    var kind: VideoDrag? = null
                    while (kind == null) {
                        val change = awaitPointerEvent().changes.singleOrNull()
                        if (change == null || change.id != down.id || !change.pressed || change.isConsumed) return@awaitEachGesture
                        val delta = change.position - down.position
                        if (delta.getDistance() > slop) {
                            val now = currentSettings
                            kind = videoDrag(down.position.x / size.width, delta.x, delta.y,
                                now.gestureBrightness, now.gestureVolume, now.swipeSeek && video != null,
                                now.leftSwipe, now.rightSwipe)
                                ?: return@awaitEachGesture
                            change.consume()
                        }
                    }
                    val activity = context.findActivity()
                    val audio = context.getSystemService(AudioManager::class.java)
                    val maximum = audio?.getStreamMaxVolume(AudioManager.STREAM_MUSIC)?.coerceAtLeast(1) ?: 1
                    video?.sample()
                    val startPosition = video?.state?.value?.positionMs ?: 0L
                    val duration = video?.state?.value?.durationMs ?: 0L
                    var level = when (kind) {
                        VideoDrag.BRIGHTNESS -> activity?.windowBrightness() ?: 0.5f
                        VideoDrag.VOLUME -> (audio?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 0) / maximum.toFloat()
                        VideoDrag.SEEK -> 0f
                    }
                    var target = startPosition
                    var last = down.position
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        val step = change.position - last
                        last = change.position
                        change.consume()
                        when (kind) {
                            VideoDrag.BRIGHTNESS -> {
                                level = (level - step.y / (size.height * currentSettings.gestureSpan)).coerceIn(0.01f, 1f)
                                currentBrightness(level)
                                show(brightnessLabel.format((level * 100).roundToInt()))
                            }
                            VideoDrag.VOLUME -> {
                                level = (level - step.y / (size.height * currentSettings.gestureSpan)).coerceIn(0f, 1f)
                                try {
                                    audio?.setStreamVolume(AudioManager.STREAM_MUSIC, (level * maximum).roundToInt(), 0)
                                } catch (_: SecurityException) {
                                    // Do Not Disturb can refuse volume changes.
                                }
                                if (step.y < 0f && video?.state?.value?.muted == true) currentMute()
                                show(volumeLabel.format((level * 100).roundToInt()))
                            }
                            VideoDrag.SEEK -> if (duration > 0) {
                                val span = minOf(duration, SWIPE_SEEK_SPAN_MS)
                                target = (startPosition + ((change.position.x - down.position.x) / size.width * span).toLong())
                                    .coerceIn(0L, duration)
                                show("${DateUtils.formatElapsedTime(target / 1000)} / ${DateUtils.formatElapsedTime(duration / 1000)}")
                            }
                        }
                    }
                    if (kind == VideoDrag.SEEK && duration > 0) video?.seek(target)
                }
            }
            .pointerInput(video, settings.doubleTapSeek, settings.holdSpeed, settings.holdRate, settings.seekStepSeconds,
                settings.leftTap, settings.middleTap, settings.rightTap) {
                detectTapGestures(
                    onTap = { currentTap() },
                    onDoubleTap = if (!settings.doubleTapSeek || video == null) null else { offset ->
                        val fraction = offset.x / size.width
                        val action = when {
                            fraction < SIDE_ZONE -> settings.leftTap
                            fraction > 1f - SIDE_ZONE -> settings.rightTap
                            else -> settings.middleTap
                        }
                        when (action) {
                            VideoTapAction.REWIND, VideoTapAction.FORWARD -> {
                                val forward = action == VideoTapAction.FORWARD
                                video.sample()
                                video.seek(seekTarget(video.state.value.positionMs, settings.seekStepSeconds, forward))
                                show((if (forward) "+" else "−") + "${settings.seekStepSeconds}s")
                            }
                            VideoTapAction.PLAY_PAUSE -> video.togglePlayback()
                            VideoTapAction.MUTE -> currentMute()
                            VideoTapAction.NOTHING -> Unit
                        }
                    },
                    onLongPress = if (!settings.holdSpeed || video == null) null else { _ ->
                        if (video.state.value.playing) {
                            restoreSpeed = video.state.value.speed
                            holding = true
                            video.setSpeed(settings.holdRate)
                            show(speedText(settings.holdRate))
                        }
                    },
                    onPress = {
                        try {
                            tryAwaitRelease()
                        } finally {
                            endHold()
                        }
                    },
                )
            },
    ) {
        hud?.let { GalleryOverlayPill(it, Modifier.align(Alignment.TopCenter).padding(top = 96.dp)) }
    }
}

internal fun speedText(speed: Float): String =
    (if (speed % 1f == 0f) speed.toInt().toString() else speed.toString()) + "×"
