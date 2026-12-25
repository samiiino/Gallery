package com.samiiino.gallery.media.edit

import com.samiiino.gallery.media.edit.gif.AndroidGifEditEngine
import com.samiiino.gallery.media.edit.webp.AndroidWebpEditEngine
import java.io.File

private val STAGING_FOLDERS = listOf(
    StillEditCore.STAGING,
    VideoEditCore.STAGING,
    VideoFrameExport.STAGING,
    AndroidGifEditEngine.STAGING,
    AndroidWebpEditEngine.STAGING,
)

fun sweepEditStaging(root: File, startedMillis: Long = System.currentTimeMillis()) {
    for (name in STAGING_FOLDERS) {
        File(root, name).listFiles()?.forEach { if (it.lastModified() < startedMillis) it.deleteRecursively() }
    }
}
