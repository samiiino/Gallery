package com.samiiino.gallery.tools

import android.graphics.Bitmap

/**
 * A 64-bit sketch of a picture: whether each spot is brighter than its right-hand neighbour.
 * Near-identical pictures differ in only a few bits. Null for plain pictures, which all look alike.
 */
internal fun sketch(picture: Bitmap): Long? {
    val small = Bitmap.createScaledBitmap(picture, 9, 8, true)
    var bits = 0L
    var bit = 0
    for (y in 0 until 8) {
        var left = brightness(small.getPixel(0, y))
        for (x in 1 until 9) {
            val right = brightness(small.getPixel(x, y))
            if (left > right) bits = bits or (1L shl bit)
            left = right
            bit++
        }
    }
    return bits.takeIf { java.lang.Long.bitCount(it) in 6..58 }
}

private fun brightness(color: Int) = ((color shr 16 and 255) * 3 + (color shr 8 and 255) * 6 + (color and 255)) / 10

/** Sets of two or more whose sketches are within [distance] bits of the first one in the set. */
internal fun <T> similarGroups(items: List<Pair<T, Long>>, distance: Int): List<List<T>> {
    val taken = BooleanArray(items.size)
    val groups = mutableListOf<List<T>>()
    for (first in items.indices) {
        if (taken[first]) continue
        val group = mutableListOf(items[first].first)
        for (other in first + 1 until items.size) {
            if (!taken[other] && java.lang.Long.bitCount(items[first].second xor items[other].second) <= distance) {
                taken[other] = true
                group += items[other].first
            }
        }
        if (group.size > 1) groups += group
    }
    return groups
}
