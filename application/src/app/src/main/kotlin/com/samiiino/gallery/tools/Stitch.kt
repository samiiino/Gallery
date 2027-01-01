package com.samiiino.gallery.tools

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import kotlin.math.abs

private const val SAMPLES = 24
private const val SAME = 6
private const val MIN_OVERLAP = 48

/** A few brightness readings across each row, enough to tell rows apart. */
private fun rows(bitmap: Bitmap): Array<IntArray> {
    val line = IntArray(bitmap.width)
    return Array(bitmap.height) { y ->
        bitmap.getPixels(line, 0, bitmap.width, 0, y, bitmap.width, 1)
        // The right edge is left out, where a scroll bar may sit.
        IntArray(SAMPLES) {
            val color = line[(it * (bitmap.width * 0.95f) / SAMPLES).toInt()]
            ((color shr 16 and 255) * 3 + (color shr 8 and 255) * 6 + (color and 255)) / 10
        }
    }
}

private fun same(a: IntArray, b: IntArray): Boolean {
    var difference = 0
    for (index in a.indices) difference += abs(a[index] - b[index])
    return difference <= SAME * a.size
}

private fun flat(row: IntArray) = row.all { abs(it - row[0]) <= SAME }

/**
 * Stacks pictures of one width from top to bottom. With [trim], what two neighbouring screenshots
 * share (fixed bars and the scrolled overlap) is kept only once.
 */
internal fun stitch(pictures: List<Bitmap>, trim: Boolean): Bitmap? {
    val width = pictures.first().width
    val parts = pictures.map { arrayOf(0, it.height) }
    if (trim) {
        var previous = rows(pictures.first())
        for (index in 1 until pictures.size) {
            val next = rows(pictures[index])
            val limit = minOf(previous.size, next.size)
            var header = 0
            while (header < limit && same(previous[header], next[header])) header++
            var footer = 0
            while (footer < limit - header && same(previous[previous.size - 1 - footer], next[next.size - 1 - footer])) footer++
            val end = previous.size - footer
            val longest = minOf(end - header, next.size - footer - header)
            // Identical pictures would otherwise be all header.
            if (header < limit) {
                val found = (longest downTo MIN_OVERLAP).firstOrNull { length ->
                    var detail = 0
                    var matches = true
                    for (row in 0 until length) {
                        val above = previous[end - length + row]
                        if (!same(above, next[header + row])) {
                            matches = false
                            break
                        }
                        if (!flat(above)) detail++
                    }
                    // Blank space matches anything, so the overlap needs something in it.
                    matches && detail > MIN_OVERLAP / 4
                }
                if (found != null) {
                    parts[index - 1][1] = end
                    parts[index][0] = header + found
                }
            }
            previous = next
        }
    }
    val height = parts.sumOf { (it[1] - it[0]).coerceAtLeast(0) }
    if (height <= 0 || height > 40_000) return null
    val result = try {
        Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    } catch (_: OutOfMemoryError) {
        return null
    }
    val canvas = Canvas(result)
    var top = 0
    pictures.forEachIndexed { index, picture ->
        val (from, to) = parts[index]
        if (to > from) {
            canvas.drawBitmap(picture, Rect(0, from, width, to), Rect(0, top, width, top + to - from), null)
            top += to - from
        }
    }
    return result
}
