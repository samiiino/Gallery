package com.samiiino.gallery.feature.viewer

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class ViewerVideoGesturesTest {
    @Test fun `side drags adjust and everything else is left to the pager and swipe to close`() {
        assertEquals(VideoDrag.BRIGHTNESS, videoDrag(0.1f, 1f, 20f, brightness = true, volume = true, seek = false))
        assertEquals(VideoDrag.VOLUME, videoDrag(0.9f, 1f, -20f, brightness = true, volume = true, seek = false))
        assertNull(videoDrag(0.5f, 1f, 20f, brightness = true, volume = true, seek = false))
        assertNull(videoDrag(0.1f, 1f, 20f, brightness = false, volume = true, seek = false))
        assertNull(videoDrag(0.5f, 20f, 1f, brightness = true, volume = true, seek = false))
        assertEquals(VideoDrag.SEEK, videoDrag(0.5f, 20f, 1f, brightness = true, volume = true, seek = true))
    }

    @Test fun `speeds are written without a needless decimal`() {
        assertEquals("2×", speedText(2f))
        assertEquals("1.25×", speedText(1.25f))
    }

    @Test fun `repeat needs both points in order`() {
        assertEquals(false, RepeatRange(startMs = 10).active)
        assertEquals(true, RepeatRange(10, 900).active)
    }
}
