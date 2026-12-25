package com.samiiino.gallery.design

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class FloatingNavigationMotionTest {
    @Test
    fun `indicator always resolves the latest measured icon bounds`() {
        val timeline = RootIndicatorBounds(8f, 8f, 112f, 64f)
        val albums = RootIndicatorBounds(116f, 8f, 220f, 64f)
        val bounds = mapOf(
            GalleryRootDestination.TIMELINE to timeline,
            GalleryRootDestination.ALBUMS to albums,
        )

        assertEquals(albums, resolveRootIndicatorTarget(GalleryRootDestination.ALBUMS, bounds))
        assertEquals(timeline, resolveRootIndicatorTarget(GalleryRootDestination.TIMELINE, bounds))
        assertNull(resolveRootIndicatorTarget(GalleryRootDestination.TRASH, bounds))
    }
}
