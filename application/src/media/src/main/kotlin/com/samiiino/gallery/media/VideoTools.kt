package com.samiiino.gallery.media

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import java.io.File
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/** Whole-file video jobs. Each writes a new file and answers whether it worked. */
@OptIn(UnstableApi::class)
object VideoTools {
    /** Plays the videos one after another, every one fitted into the shape of the first. */
    suspend fun join(context: Context, videos: List<Uri>, output: File): Boolean {
        val (width, height) = withContext(Dispatchers.IO) { size(context, videos.first()) } ?: return false
        val fit = Presentation.createForWidthAndHeight(width, height, Presentation.LAYOUT_SCALE_TO_FIT)
        val items = videos.map {
            EditedMediaItem.Builder(MediaItem.fromUri(it)).setEffects(Effects(emptyList(), listOf(fit))).build()
        }
        val sequence = EditedMediaItemSequence.Builder(setOf(C.TRACK_TYPE_AUDIO, C.TRACK_TYPE_VIDEO)).addItems(items).build()
        return export(context, output) { it.start(Composition.Builder(sequence).build(), output.path) }
    }

    suspend fun mute(context: Context, video: Uri, output: File): Boolean = export(context, output) {
        it.start(EditedMediaItem.Builder(MediaItem.fromUri(video)).setRemoveAudio(true).build(), output.path)
    }

    /** Saves the sound alone as an m4a file. Fails when the video has none. */
    suspend fun audio(context: Context, video: Uri, output: File): Boolean = export(context, output, MimeTypes.AUDIO_AAC) {
        it.start(EditedMediaItem.Builder(MediaItem.fromUri(video)).setRemoveVideo(true).build(), output.path)
    }

    /** A portrait video showing each picture in turn, with [music] repeating under them. */
    suspend fun slideshow(context: Context, pictures: List<Uri>, music: Uri?, millisEach: Long, output: File): Boolean {
        if (pictures.isEmpty()) return false
        val fit = Presentation.createForWidthAndHeight(720, 1280, Presentation.LAYOUT_SCALE_TO_FIT)
        val items = pictures.map {
            EditedMediaItem.Builder(MediaItem.Builder().setUri(it).setImageDurationMs(millisEach).build())
                .setDurationUs(millisEach * 1000)
                .setFrameRate(30)
                .setEffects(Effects(emptyList(), listOf(fit)))
                .build()
        }
        val sequences = mutableListOf(
            EditedMediaItemSequence.Builder(setOf(C.TRACK_TYPE_VIDEO)).addItems(items).build())
        if (music != null) {
            val song = EditedMediaItem.Builder(MediaItem.fromUri(music)).setRemoveVideo(true).build()
            sequences += EditedMediaItemSequence.Builder(setOf(C.TRACK_TYPE_AUDIO)).addItems(listOf(song))
                .setIsLooping(true).build()
        }
        return export(context, output) { it.start(Composition.Builder(sequences).build(), output.path) }
    }

    private fun size(context: Context, video: Uri): Pair<Int, Int>? {
        val reader = MediaMetadataRetriever()
        return try {
            reader.setDataSource(context, video)
            fun number(key: Int) = reader.extractMetadata(key)?.toIntOrNull()
            val width = number(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH) ?: return null
            val height = number(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT) ?: return null
            val turned = (number(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION) ?: 0) % 180 != 0
            // Encoders want even sides.
            val even = { side: Int -> side and 1.inv() }
            if (turned) even(height) to even(width) else even(width) to even(height)
        } catch (_: RuntimeException) {
            null
        } finally {
            reader.release()
        }
    }

    private suspend fun export(context: Context, output: File, audioType: String? = null, start: (Transformer) -> Unit): Boolean =
        withContext(Dispatchers.Main) {
            suspendCancellableCoroutine { done ->
                val transformer = Transformer.Builder(context)
                    .apply { audioType?.let(::setAudioMimeType) }
                    .addListener(object : Transformer.Listener {
                        override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                            if (done.isActive) done.resume(true)
                        }

                        override fun onError(composition: Composition, exportResult: ExportResult,
                            exportException: ExportException) {
                            output.delete()
                            if (done.isActive) done.resume(false)
                        }
                    })
                    .build()
                try {
                    start(transformer)
                    done.invokeOnCancellation { context.mainExecutor.execute { transformer.cancel() } }
                } catch (_: RuntimeException) {
                    done.resume(false)
                }
            }
        }
}
