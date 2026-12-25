package com.samiiino.gallery.design

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class AdaptiveRootNavigationFocusTest {
    @Test
    fun `focus leaving the strip clears keyboard restoration`() {
        val initial = StripKeyboardFocus(focusedDestination = null, restoreSelected = true)
        assertEquals(
            initial,
            nextStripKeyboardFocus(initial, GalleryRootDestination.ALBUMS, isFocused = false, keyboard = true),
        )

        val focused = nextStripKeyboardFocus(initial, GalleryRootDestination.ALBUMS, isFocused = true, keyboard = true)
        assertEquals(StripKeyboardFocus(GalleryRootDestination.ALBUMS, true), focused)

        val otherLost = nextStripKeyboardFocus(focused, GalleryRootDestination.TIMELINE, isFocused = false, keyboard = true)
        assertEquals(focused, otherLost)

        val left = nextStripKeyboardFocus(focused, GalleryRootDestination.ALBUMS, isFocused = false, keyboard = true)
        assertEquals(StripKeyboardFocus(focusedDestination = null, restoreSelected = false), left)
    }

    @Test
    fun `touch focus does not arm keyboard restoration`() {
        val touched = nextStripKeyboardFocus(
            StripKeyboardFocus(focusedDestination = null, restoreSelected = false),
            GalleryRootDestination.ALBUMS,
            isFocused = true,
            keyboard = false,
        )
        assertEquals(StripKeyboardFocus(GalleryRootDestination.ALBUMS, false), touched)
    }
}
