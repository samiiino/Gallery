package com.samiiino.gallery.design

import android.content.Context
import android.media.MediaPlayer
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import java.io.IOException

/** The song chosen for slideshows and memories, shared with the screen that picks it. */
object MusicChoice {
    private fun stored(context: Context) = context.getSharedPreferences("gallery_music", Context.MODE_PRIVATE)

    fun song(context: Context): Uri? = stored(context).getString("song", null)?.let(Uri::parse)

    fun name(context: Context): String? = stored(context).getString("name", null)

    fun set(context: Context, song: Uri?, name: String?) {
        stored(context).edit().putString("song", song?.toString()).putString("name", name).apply()
    }
}

/** Plays the chosen song on repeat while [playing]. It picks up where it paused. */
@Composable
fun SlideshowMusic(playing: Boolean) {
    val context = LocalContext.current
    val player = remember { MusicPlayer() }
    DisposableEffect(playing) {
        if (playing) player.play(context)
        onDispose { player.pause() }
    }
    DisposableEffect(Unit) { onDispose { player.release() } }
}

private class MusicPlayer {
    private var player: MediaPlayer? = null

    fun play(context: Context) {
        val existing = player
        if (existing != null) {
            existing.start()
            return
        }
        val song = MusicChoice.song(context) ?: return
        val next = MediaPlayer()
        try {
            next.setDataSource(context, song)
            next.isLooping = true
            next.setVolume(0.7f, 0.7f)
            next.prepare()
            next.start()
            player = next
        } catch (_: IOException) {
            // The song was moved or deleted; the slideshow goes on in silence.
            next.release()
        } catch (_: SecurityException) {
            next.release()
        } catch (_: IllegalStateException) {
            next.release()
        }
    }

    fun pause() {
        player?.takeIf { it.isPlaying }?.pause()
    }

    fun release() {
        player?.release()
        player = null
    }
}
