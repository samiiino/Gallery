package com.samiiino.gallery.feature.editor

import android.graphics.Bitmap
import androidx.lifecycle.viewModelScope
import com.samiiino.gallery.media.edit.ToneColor
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val SAMPLE_SIDE = 256

/** One tap: reads the untouched picture and fills the light and colour sliders, which stay adjustable. */
internal fun EditorViewModel.autoEnhance() {
    val recipe = state.value.recipe ?: return
    viewModelScope.launch {
        val sample = lookThumbnails.sample(recipe, SAMPLE_SIDE) ?: return@launch
        val tone = withContext(Dispatchers.Default) { autoTone(sample.pixels()) }
        change { it.copy(tone = tone) }
        finishChange()
    }
}

private fun Bitmap.pixels(): IntArray {
    val readable = if (config == Bitmap.Config.HARDWARE) copy(Bitmap.Config.ARGB_8888, false) else this
    val pixels = IntArray(readable.width * readable.height)
    readable.getPixels(pixels, 0, readable.width, 0, 0, readable.width, readable.height)
    return pixels
}

/** Gentle corrections from the brightness spread, colour strength and colour cast of [pixels] (ARGB). */
internal fun autoTone(pixels: IntArray): ToneColor {
    if (pixels.isEmpty()) return ToneColor.IDENTITY
    val histogram = IntArray(256)
    var saturation = 0.0
    var reds = 0L
    var blues = 0L
    for (pixel in pixels) {
        val red = pixel shr 16 and 0xff
        val green = pixel shr 8 and 0xff
        val blue = pixel and 0xff
        histogram[(red * 299 + green * 587 + blue * 114) / 1000]++
        val high = maxOf(red, green, blue)
        if (high > 0) saturation += (high - minOf(red, green, blue)).toDouble() / high
        reds += red
        blues += blue
    }
    val dark = percentile(histogram, pixels.size, 0.02)
    val middle = percentile(histogram, pixels.size, 0.50)
    val light = percentile(histogram, pixels.size, 0.98)
    val cast = ((blues - reds) / pixels.size.toDouble()).roundToInt()
    return ToneColor(
        exposure = ((118 - middle) * 35 / 118).coerceIn(-20, 30),
        contrast = ((200 - (light - dark)) * 45 / 200).coerceIn(0, 30),
        highlights = if (light > 245) -20 else 0,
        shadows = when {
            dark < 12 && middle < 100 -> 25
            middle < 90 -> 15
            else -> 0
        },
        blackPoint = ((dark - 30) / 3).coerceIn(0, 20),
        vibrance = ((0.45 - saturation / pixels.size) * 60).roundToInt().coerceIn(0, 25),
        warmth = (cast / 4).coerceIn(-12, 12),
    )
}

private fun percentile(histogram: IntArray, total: Int, share: Double): Int {
    var seen = 0
    for (value in histogram.indices) {
        seen += histogram[value]
        if (seen >= total * share) return value
    }
    return histogram.lastIndex
}
