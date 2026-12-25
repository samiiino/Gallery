package com.samiiino.gallery.design

import androidx.compose.material3.ColorScheme

internal class ReviewedColorSchemePair(
    val light: ColorScheme,
    val dark: ColorScheme,
) {
    fun resolve(dark: Boolean): ColorScheme = if (dark) this.dark else light
}

internal val ReviewedNamedColorSchemes = linkedMapOf(
    GalleryPalette.VIOLET to ReviewedColorSchemePair(VioletLightColorScheme, VioletDarkColorScheme),
    GalleryPalette.INDIGO to ReviewedColorSchemePair(IndigoLightColorScheme, IndigoDarkColorScheme),
    GalleryPalette.BLUE to ReviewedColorSchemePair(BlueLightColorScheme, BlueDarkColorScheme),
    GalleryPalette.OCEAN to ReviewedColorSchemePair(OceanLightColorScheme, OceanDarkColorScheme),
    GalleryPalette.TEAL to ReviewedColorSchemePair(TealLightColorScheme, TealDarkColorScheme),
    GalleryPalette.FOREST to ReviewedColorSchemePair(ForestLightColorScheme, ForestDarkColorScheme),
    GalleryPalette.LIME to ReviewedColorSchemePair(LimeLightColorScheme, LimeDarkColorScheme),
    GalleryPalette.AMBER to ReviewedColorSchemePair(AmberLightColorScheme, AmberDarkColorScheme),
    GalleryPalette.ORANGE to ReviewedColorSchemePair(OrangeLightColorScheme, OrangeDarkColorScheme),
    GalleryPalette.RED to ReviewedColorSchemePair(RedLightColorScheme, RedDarkColorScheme),
    GalleryPalette.ROSE to ReviewedColorSchemePair(RoseLightColorScheme, RoseDarkColorScheme),
)
