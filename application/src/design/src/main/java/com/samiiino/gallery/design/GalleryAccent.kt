package com.samiiino.gallery.design

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import kotlin.math.abs

/**
 * Re-hues a reviewed scheme towards a colour the user picked. Every role keeps the relative
 * luminance it had, so the contrast between any two roles stays what it was reviewed at.
 */
internal fun accentScheme(base: ColorScheme, argb: Int): ColorScheme {
    val (hue, saturation, _) = toHsl(Color(argb))
    val strength = (saturation / 0.75f).coerceIn(0f, 1.25f)
    fun Color.turn(): Color {
        val own = toHsl(this).second
        return withLuminance(hue, (own * strength).coerceIn(0f, 1f), luminance(), alpha)
    }
    return base.copy(
        primary = base.primary.turn(), onPrimary = base.onPrimary.turn(),
        primaryContainer = base.primaryContainer.turn(), onPrimaryContainer = base.onPrimaryContainer.turn(),
        inversePrimary = base.inversePrimary.turn(), surfaceTint = base.surfaceTint.turn(),
        secondary = base.secondary.turn(), onSecondary = base.onSecondary.turn(),
        secondaryContainer = base.secondaryContainer.turn(), onSecondaryContainer = base.onSecondaryContainer.turn(),
        tertiary = base.tertiary.turn(), onTertiary = base.onTertiary.turn(),
        tertiaryContainer = base.tertiaryContainer.turn(), onTertiaryContainer = base.onTertiaryContainer.turn(),
        background = base.background.turn(), onBackground = base.onBackground.turn(),
        surface = base.surface.turn(), onSurface = base.onSurface.turn(),
        surfaceVariant = base.surfaceVariant.turn(), onSurfaceVariant = base.onSurfaceVariant.turn(),
        surfaceBright = base.surfaceBright.turn(), surfaceDim = base.surfaceDim.turn(),
        surfaceContainerLowest = base.surfaceContainerLowest.turn(), surfaceContainerLow = base.surfaceContainerLow.turn(),
        surfaceContainer = base.surfaceContainer.turn(), surfaceContainerHigh = base.surfaceContainerHigh.turn(),
        surfaceContainerHighest = base.surfaceContainerHighest.turn(),
        outline = base.outline.turn(), outlineVariant = base.outlineVariant.turn(),
        inverseSurface = base.inverseSurface.turn(), inverseOnSurface = base.inverseOnSurface.turn(),
    )
}

/** Hue in degrees, saturation and lightness from 0 to 1. */
private fun toHsl(color: Color): Triple<Float, Float, Float> {
    val max = maxOf(color.red, color.green, color.blue)
    val min = minOf(color.red, color.green, color.blue)
    val lightness = (max + min) / 2f
    val range = max - min
    if (range == 0f) return Triple(0f, 0f, lightness)
    val saturation = (range / (1f - abs(2f * lightness - 1f))).coerceIn(0f, 1f)
    val hue = 60f * when (max) {
        color.red -> ((color.green - color.blue) / range).mod(6f)
        color.green -> (color.blue - color.red) / range + 2f
        else -> (color.red - color.green) / range + 4f
    }
    return Triple(hue, saturation, lightness)
}

private fun withLuminance(hue: Float, saturation: Float, target: Float, alpha: Float): Color {
    var low = 0f
    var high = 1f
    repeat(14) {
        val middle = (low + high) / 2f
        if (Color.hsl(hue, saturation, middle).luminance() < target) low = middle else high = middle
    }
    return Color.hsl(hue, saturation, (low + high) / 2f, alpha)
}
