package com.samiiino.gallery.tools

import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.media.ExifInterface
import android.net.Uri
import android.provider.MediaStore
import java.io.File
import java.io.IOException
import java.io.OutputStream

/** A whole picture, no longer than [maxEdge] on its long side, ready to draw on. */
internal fun decodeImage(context: Context, uri: Uri, maxEdge: Int): Bitmap? = try {
    ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        val longest = maxOf(info.size.width, info.size.height)
        if (longest > maxEdge) {
            val scale = maxEdge.toFloat() / longest
            decoder.setTargetSize((info.size.width * scale).toInt().coerceAtLeast(1),
                (info.size.height * scale).toInt().coerceAtLeast(1))
        }
    }
} catch (_: IOException) {
    null
} catch (_: SecurityException) {
    null
} catch (_: OutOfMemoryError) {
    null
}

/** Adds a new file to the shared library. Nothing is left behind if writing fails. */
internal fun publish(context: Context, collection: Uri, folder: String, name: String, mime: String,
    write: (OutputStream) -> Boolean): Uri? {
    val resolver = context.contentResolver
    val values = ContentValues().apply {
        put(MediaStore.MediaColumns.DISPLAY_NAME, name)
        put(MediaStore.MediaColumns.MIME_TYPE, mime)
        put(MediaStore.MediaColumns.RELATIVE_PATH, folder)
        put(MediaStore.MediaColumns.IS_PENDING, 1)
    }
    return try {
        val uri = resolver.insert(collection, values) ?: return null
        val written = try {
            resolver.openOutputStream(uri)?.use(write) == true
        } catch (_: IOException) {
            false
        } catch (_: IllegalStateException) {
            // Also a cancelled job: the half-written file must still go.
            false
        }
        if (written) {
            resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
            uri
        } else {
            resolver.delete(uri, null, null)
            null
        }
    } catch (_: IllegalArgumentException) {
        null
    } catch (_: IllegalStateException) {
        null
    } catch (_: SecurityException) {
        null
    }
}

/** Saves a picture as JPEG, or PNG when [png]. The time it was taken is copied from [source]. */
@SuppressLint("ExifInterface")
internal fun saveImage(context: Context, bitmap: Bitmap, folder: String, name: String, png: Boolean = false,
    quality: Int = 94, source: Uri? = null): Uri? {
    val uri = publish(context, MediaStore.Images.Media.EXTERNAL_CONTENT_URI, folder,
        name + if (png) ".png" else ".jpg", if (png) "image/png" else "image/jpeg") {
        bitmap.compress(if (png) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG, quality, it)
    } ?: return null
    if (source != null && !png) try {
        val taken = context.contentResolver.openInputStream(source)?.use {
            ExifInterface(it).getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
        }
        if (taken != null) context.contentResolver.openFileDescriptor(uri, "rw")?.use {
            ExifInterface(it.fileDescriptor).apply {
                setAttribute(ExifInterface.TAG_DATETIME_ORIGINAL, taken)
                saveAttributes()
            }
        }
    } catch (_: IOException) {
        // The picture is saved; it only keeps today's date.
    } catch (_: SecurityException) {
        // The same.
    }
    return uri
}

/** Copies a finished work file into the library and removes it. */
internal fun publishFile(context: Context, file: File, collection: Uri, folder: String, name: String, mime: String): Uri? =
    try {
        publish(context, collection, folder, name, mime) { out -> file.inputStream().use { it.copyTo(out) }; true }
    } finally {
        file.delete()
    }

internal fun displayName(context: Context, uri: Uri): String? = try {
    context.contentResolver.query(uri, arrayOf(MediaStore.MediaColumns.DISPLAY_NAME), null, null, null)?.use {
        if (it.moveToFirst()) it.getString(0) else null
    }
} catch (_: SecurityException) {
    null
}
