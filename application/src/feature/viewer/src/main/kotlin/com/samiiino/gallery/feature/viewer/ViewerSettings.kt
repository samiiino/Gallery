package com.samiiino.gallery.feature.viewer

import com.samiiino.gallery.media.VideoResumePolicy
import com.samiiino.gallery.media.VideoScaling
import com.samiiino.gallery.media.ViewerVideoState
import com.samiiino.gallery.preferences.AppPreferences
import com.samiiino.gallery.preferences.AppToggle
import com.samiiino.gallery.preferences.PhotoSwipe
import com.samiiino.gallery.preferences.PhotoTap
import com.samiiino.gallery.preferences.SlideTransition
import com.samiiino.gallery.preferences.VideoPicture
import com.samiiino.gallery.preferences.VideoResume
import com.samiiino.gallery.preferences.VideoSide
import com.samiiino.gallery.preferences.VideoTapAction
import com.samiiino.gallery.preferences.VideoStart

data class ViewerSettings(
    val videoStart: VideoStart = VideoStart.TAP,
    val videoResume: VideoResumePolicy = VideoResumePolicy.UNTIL_EXIT,
    val seekStepSeconds: Int = 5,
    val keepScreenOn: Boolean = true,
    val doubleTapZoom: Float = 2f,
    val doubleTapSteps: Boolean = true,
    val animatedAutoplay: Boolean = true,
    val keepSystemBars: Boolean = false,
    val gestureBrightness: Boolean = true,
    val gestureVolume: Boolean = true,
    val doubleTapSeek: Boolean = true,
    val swipeSeek: Boolean = false,
    val holdSpeed: Boolean = true,
    val holdRate: Float = 2f,
    val videoLoop: Boolean = false,
    val videoSpeed: Float = 1f,
    val videoScaling: VideoScaling = VideoScaling.FIT,
    val controlsTimeoutSeconds: Int = 4,
    val gestureSpan: Float = 0.7f,
    val skipButtons: Boolean = true,
    val remainingTime: Boolean = false,
    val autoRotate: Boolean = false,
    val photoDoubleTap: PhotoTap = PhotoTap.ZOOM,
    val swipeUp: PhotoSwipe = PhotoSwipe.NOTHING,
    val swipeDown: PhotoSwipe = PhotoSwipe.CLOSE,
    val slideSeconds: Int = 4,
    val slideTransition: SlideTransition = SlideTransition.SLIDE,
    val menu: List<String> = emptyList(),
    val leftSwipe: VideoSide = VideoSide.BRIGHTNESS,
    val rightSwipe: VideoSide = VideoSide.VOLUME,
    val leftTap: VideoTapAction = VideoTapAction.REWIND,
    val middleTap: VideoTapAction = VideoTapAction.PLAY_PAUSE,
    val rightTap: VideoTapAction = VideoTapAction.FORWARD,
) {
    fun statusBarVisible(chrome: Boolean): Boolean = chrome || keepSystemBars

    fun keepsScreenOn(video: ViewerVideoState): Boolean =
        keepScreenOn && !video.ended && !video.failed && (video.playing || video.playWhenReady)
}

fun AppPreferences.viewerSettings() = ViewerSettings(
    videoStart = videoStart,
    photoDoubleTap = photoDoubleTap,
    swipeUp = photoSwipeUp,
    swipeDown = photoSwipeDown,
    slideSeconds = slideTime.seconds,
    slideTransition = slideTransition,
    menu = viewerMenu.split(',').filter { it.isNotEmpty() },
    leftSwipe = videoLeftSwipe,
    rightSwipe = videoRightSwipe,
    leftTap = videoLeftTap,
    middleTap = videoMiddleTap,
    rightTap = videoRightTap,
    videoResume = when (videoResume) {
        VideoResume.UNTIL_EXIT -> VideoResumePolicy.UNTIL_EXIT
        VideoResume.RESTART -> VideoResumePolicy.RESTART
        VideoResume.REMEMBER -> VideoResumePolicy.REMEMBER
    },
    seekStepSeconds = seekStep.seconds,
    keepScreenOn = isOn(AppToggle.VIDEO_KEEP_SCREEN_ON),
    doubleTapZoom = doubleTapZoom.scale,
    doubleTapSteps = isOn(AppToggle.DOUBLE_TAP_STEPS),
    animatedAutoplay = isOn(AppToggle.ANIMATED_AUTOPLAY),
    keepSystemBars = isOn(AppToggle.VIEWER_SYSTEM_BARS),
    gestureBrightness = isOn(AppToggle.VIDEO_GESTURE_BRIGHTNESS),
    gestureVolume = isOn(AppToggle.VIDEO_GESTURE_VOLUME),
    doubleTapSeek = isOn(AppToggle.VIDEO_DOUBLE_TAP_SEEK),
    swipeSeek = isOn(AppToggle.VIDEO_SWIPE_SEEK),
    holdSpeed = isOn(AppToggle.VIDEO_HOLD_SPEED),
    holdRate = videoHoldRate.speed,
    controlsTimeoutSeconds = videoControlsTimeout.seconds,
    gestureSpan = videoGestureSensitivity.span,
    skipButtons = isOn(AppToggle.VIDEO_SKIP_BUTTONS),
    remainingTime = isOn(AppToggle.VIDEO_REMAINING_TIME),
    autoRotate = isOn(AppToggle.VIDEO_AUTO_ROTATE),
    videoLoop = isOn(AppToggle.VIDEO_LOOP),
    videoSpeed = videoSpeed.speed,
    videoScaling = when (videoPicture) {
        VideoPicture.FIT -> VideoScaling.FIT
        VideoPicture.FILL -> VideoScaling.FILL
        VideoPicture.STRETCH -> VideoScaling.STRETCH
    },
)
