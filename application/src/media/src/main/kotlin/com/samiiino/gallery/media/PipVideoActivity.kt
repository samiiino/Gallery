package com.samiiino.gallery.media

import android.app.Activity
import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Rational
import android.view.Gravity
import android.view.SurfaceView
import android.view.View
import android.widget.FrameLayout
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer

/**
 * One video in a floating window. It has its own player and task, so the gallery and other apps
 * stay usable behind it.
 */
class PipVideoActivity : Activity() {
    private var player: ExoPlayer? = null
    private lateinit var surface: SurfaceView
    private lateinit var root: FrameLayout
    private var width = 16
    private var height = 9
    private var stopped = false

    private val commands = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            toggle()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        surface = SurfaceView(this)
        root = FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
            addView(surface, FrameLayout.LayoutParams(-1, -1, Gravity.CENTER))
            setOnClickListener { toggle() }
            addOnLayoutChangeListener { _: View, l: Int, t: Int, r: Int, b: Int, ol: Int, ot: Int, or: Int, ob: Int ->
                if (r - l != or - ol || b - t != ob - ot) post { fit() }
            }
        }
        setContentView(root)
        val filter = IntentFilter(ACTION_TOGGLE)
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(commands, filter, Context.RECEIVER_NOT_EXPORTED)
        else registerReceiver(commands, filter)
        play(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        play(intent)
    }

    private fun play(request: Intent) {
        val uri: Uri = request.data ?: return finishAndRemoveTask()
        player?.release()
        player = ExoPlayer.Builder(applicationContext).build().also { created ->
            created.setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(), true)
            created.setHandleAudioBecomingNoisy(true)
            created.repeatMode = if (request.getBooleanExtra(EXTRA_LOOP, false)) Player.REPEAT_MODE_ONE
                else Player.REPEAT_MODE_OFF
            created.addListener(object : Player.Listener {
                override fun onVideoSizeChanged(videoSize: VideoSize) {
                    if (videoSize.width <= 0 || videoSize.height <= 0) return
                    width = (videoSize.width * videoSize.pixelWidthHeightRatio).toInt().coerceAtLeast(1)
                    height = videoSize.height
                    fit()
                    setPictureInPictureParams(params())
                }

                override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                    setPictureInPictureParams(params())
                }
            })
            created.setVideoSurfaceView(surface)
            created.setMediaItem(MediaItem.fromUri(uri))
            created.seekTo(request.getLongExtra(EXTRA_POSITION, 0L))
            created.setPlaybackSpeed(request.getFloatExtra(EXTRA_SPEED, 1f))
            created.prepare()
            created.play()
        }
    }

    private fun toggle() {
        val current = player ?: return
        if (current.playbackState == Player.STATE_ENDED) {
            current.seekTo(0L)
            current.play()
        } else if (current.playWhenReady) current.pause() else current.play()
    }

    private fun fit() {
        val w = root.width
        val h = root.height
        if (w == 0 || h == 0) return
        val scale = minOf(w.toFloat() / width, h.toFloat() / height)
        surface.layoutParams = FrameLayout.LayoutParams((width * scale).toInt(), (height * scale).toInt(), Gravity.CENTER)
    }

    private fun params(): PictureInPictureParams {
        val playing = player?.playWhenReady == true
        val action = RemoteAction(
            Icon.createWithResource(this, if (playing) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play),
            getString(if (playing) R.string.media_pip_pause else R.string.media_pip_play),
            getString(if (playing) R.string.media_pip_pause else R.string.media_pip_play),
            PendingIntent.getBroadcast(this, 0, Intent(ACTION_TOGGLE).setPackage(packageName), PendingIntent.FLAG_IMMUTABLE),
        )
        // The system refuses shapes outside roughly 1:2.39 to 2.39:1.
        val ratio = (width.toFloat() / height).coerceIn(0.42f, 2.38f)
        return PictureInPictureParams.Builder().setAspectRatio(Rational((ratio * 1000).toInt(), 1000))
            .setActions(listOf(action)).build()
    }

    private fun float() {
        if (packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE) && !isInPictureInPictureMode) {
            try {
                enterPictureInPictureMode(params())
            } catch (_: IllegalStateException) {
                // Some devices forbid it; the video then simply plays full screen.
            }
        }
    }

    private var floated = false

    override fun onResume() {
        super.onResume()
        if (!floated) {
            floated = true
            float()
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (player?.playWhenReady == true) float()
    }

    override fun onStart() {
        super.onStart()
        stopped = false
    }

    override fun onStop() {
        super.onStop()
        stopped = true
        player?.pause()
        if (!isInPictureInPictureMode && !isChangingConfigurations) finishAndRemoveTask()
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        // Closing the floating window stops the activity first and reports leaving afterwards.
        if (!isInPictureInPictureMode && stopped) finishAndRemoveTask()
    }

    override fun onDestroy() {
        unregisterReceiver(commands)
        player?.release()
        player = null
        super.onDestroy()
    }

    companion object {
        private const val ACTION_TOGGLE = "com.samiiino.gallery.PIP_TOGGLE"
        private const val EXTRA_POSITION = "position"
        private const val EXTRA_SPEED = "speed"
        private const val EXTRA_LOOP = "loop"

        fun intent(context: Context, video: Uri, positionMs: Long, speed: Float, loop: Boolean): Intent =
            Intent(context, PipVideoActivity::class.java).setData(video)
                .putExtra(EXTRA_POSITION, positionMs).putExtra(EXTRA_SPEED, speed).putExtra(EXTRA_LOOP, loop)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
