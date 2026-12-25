package com.samiiino.gallery.integration

import com.samiiino.gallery.design.GalleryPalette
import com.samiiino.gallery.design.GalleryThemeMode
import com.samiiino.gallery.preferences.AppPalette
import com.samiiino.gallery.preferences.AppTheme
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class VisualPreferencesMappingTest {
    @Test
    fun `every persisted theme maps exhaustively to design theme mode`() {
        assertEquals(
            listOf(GalleryThemeMode.SYSTEM, GalleryThemeMode.LIGHT, GalleryThemeMode.DARK),
            AppTheme.entries.map(AppTheme::toGalleryThemeMode),
        )
    }

    @Test
    fun `every persisted palette maps one to one to design palette`() {
        assertEquals(
            listOf(
                GalleryPalette.DYNAMIC,
                GalleryPalette.VIOLET,
                GalleryPalette.INDIGO,
                GalleryPalette.BLUE,
                GalleryPalette.OCEAN,
                GalleryPalette.TEAL,
                GalleryPalette.FOREST,
                GalleryPalette.LIME,
                GalleryPalette.AMBER,
                GalleryPalette.ORANGE,
                GalleryPalette.RED,
                GalleryPalette.ROSE,
            ),
            AppPalette.entries.map(AppPalette::toGalleryPalette),
        )
    }
}
