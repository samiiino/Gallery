package com.samiiino.gallery.design

import androidx.compose.ui.unit.LayoutDirection
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class AdaptiveNavigationPolicyTest {
    @Test fun `measured label height keeps both reflow rows inside the navigation surface`() {
        val result = resolveGalleryNavigationLayout(392f, 800f, 1.5f, LayoutDirection.Rtl, GallerySafeInsets(), null,
            minimumItemHeightDp = 72f)
        assertEquals(72f, result.navigationItemHeightDp)
        assertTrue(result.navigationBounds.heightDp >= 72f * 2f)
        assertTrue(result.contentRegions.first().bottomOverlayClearanceDp >= result.navigationBounds.heightDp)
    }
    @Test
    fun `zero-width vertical hinge does not change whole-window width class`() {
        assertEquals(
            GalleryWindowWidthClass.MEDIUM,
            decision(
                width = 700f,
                startInset = 80f,
                endInset = 80f,
                hinge = GallerySeparatingHinge(GalleryHingeOrientation.VERTICAL, 350f, 350f),
            ).windowWidthClass,
        )
    }

    @Test
    fun `whole-window width class uses standard boundaries`() {
        assertEquals(GalleryWindowWidthClass.COMPACT, resolveGalleryWindowWidthClass(599.99f))
        assertEquals(GalleryWindowWidthClass.MEDIUM, resolveGalleryWindowWidthClass(600f))
        assertEquals(GalleryWindowWidthClass.MEDIUM, resolveGalleryWindowWidthClass(839.99f))
        assertEquals(GalleryWindowWidthClass.EXPANDED, resolveGalleryWindowWidthClass(840f))
    }

    @Test
    fun `insets and hinges do not change whole-window width class`() {
        assertEquals(
            GalleryWindowWidthClass.MEDIUM,
            decision(
                width = 700f,
                startInset = 80f,
                endInset = 80f,
                hinge = GallerySeparatingHinge(GalleryHingeOrientation.VERTICAL, 340f, 360f),
            ).windowWidthClass,
        )
        assertEquals(
            GalleryWindowWidthClass.EXPANDED,
            decision(
                width = 1000f,
                topInset = 40f,
                bottomInset = 40f,
                hinge = GallerySeparatingHinge(GalleryHingeOrientation.HORIZONTAL, 480f, 520f),
            ).windowWidthClass,
        )
    }

    @Test
    fun `phone floating strip uses compact capped geometry`() {
        val decision = decision(width = 392f)

        assertEquals(GalleryNavigationLayout.BOTTOM_ROW, decision.layout)
        assertEquals(GalleryLayoutBounds(0f, 0f, 392f, 800f), decision.paneBounds)
        assertEquals(GalleryLayoutBounds(16f, 727f, 376f, 788f), decision.navigationBounds)
        assertEquals(GalleryLayoutBounds(0f, 0f, 392f, 715f), decision.contentBounds)
        assertEquals(
            listOf(GalleryRootLayoutRegion(GalleryLayoutBounds(0f, 0f, 392f, 800f), 85f)),
            decision.contentRegions,
        )
        assertNavigationInsidePane(decision)
    }

    @Test
    fun `panes narrower than a phone reflow the compact floating strip`() {
        val decision = decision(width = 359f)

        assertEquals(GalleryNavigationLayout.BOTTOM_REFLOW, decision.layout)
        assertEquals(GalleryLayoutBounds(16f, 676f, 343f, 788f), decision.navigationBounds)
        assertEquals(GalleryLayoutBounds(0f, 0f, 359f, 664f), decision.contentBounds)
        assertEquals(
            listOf(GalleryRootLayoutRegion(GalleryLayoutBounds(0f, 0f, 359f, 800f), 136f)),
            decision.contentRegions,
        )
        assertNavigationInsidePane(decision)
    }

    @Test
    fun `one-line label budget scales with the supported font scale`() {
        assertEquals(
            GalleryNavigationLayout.BOTTOM_REFLOW,
            decision(width = 415f, fontScale = 1.3f).layout,
        )
        assertEquals(
            GalleryNavigationLayout.BOTTOM_ROW,
            decision(width = 417f, fontScale = 1.3f).layout,
        )
    }

    @Test
    fun `one-point-three font keeps a single expanded bottom row`() {
        val decision = decision(width = 1200f, height = 900f, fontScale = 1.3f)

        assertEquals(GalleryNavigationLayout.BOTTOM_ROW, decision.layout)
        assertEquals(52.9f, decision.navigationItemHeightDp, 0.001f)
        assertBounds(GalleryLayoutBounds(390f, 823.1f, 810f, 888f), decision.navigationBounds)
        assertBounds(GalleryLayoutBounds(0f, 0f, 1200f, 811.1f), decision.contentBounds)
        assertNavigationInsidePane(decision)
    }

    @Test
    fun `one-point-five font on a wide pane reflows instead of widening past the strip cap`() {
        val decision = decision(width = 1200f, height = 900f, fontScale = 1.5f)

        assertEquals(GalleryNavigationLayout.BOTTOM_REFLOW, decision.layout)
        assertBounds(GalleryLayoutBounds(390f, 763f, 810f, 888f), decision.navigationBounds)
        assertBounds(GalleryLayoutBounds(0f, 0f, 1200f, 751f), decision.contentBounds)
        assertTrue(decision.navigationBounds.widthDp <= GallerySizes.navigationMaximumWidth.value)
        assertNavigationInsidePane(decision)
    }

    @Test
    fun `one-point-seven font on a wide pane reflows instead of widening past the strip cap`() {
        val decision = decision(width = 1200f, height = 900f, fontScale = 1.7f)

        assertEquals(GalleryNavigationLayout.BOTTOM_REFLOW, decision.layout)
        assertBounds(GalleryLayoutBounds(390f, 757.8f, 810f, 888f), decision.navigationBounds)
        assertBounds(GalleryLayoutBounds(0f, 0f, 1200f, 745.8f), decision.contentBounds)
        assertTrue(decision.navigationBounds.widthDp <= GallerySizes.navigationMaximumWidth.value)
        assertNavigationInsidePane(decision)
    }

    @Test
    fun `two-point-zero font uses exact expanded bottom reflow bounds`() {
        val decision = decision(width = 1000f, height = 900f, fontScale = 2f)

        assertEquals(GalleryNavigationLayout.BOTTOM_REFLOW, decision.layout)
        assertEquals(62f, decision.navigationItemHeightDp)
        assertEquals(GalleryLayoutBounds(290f, 750f, 710f, 888f), decision.navigationBounds)
        assertEquals(GalleryLayoutBounds(0f, 0f, 1000f, 738f), decision.contentBounds)
        assertNavigationInsidePane(decision)
    }

    @Test
    fun `expanded ltr centers the capped floating strip`() {
        val decision = decision(width = 840f, height = 900f, startInset = 16f)

        assertEquals(GalleryNavigationLayout.BOTTOM_ROW, decision.layout)
        assertEquals(GalleryLayoutBounds(16f, 0f, 840f, 900f), decision.paneBounds)
        assertEquals(GalleryLayoutBounds(218f, 827f, 638f, 888f), decision.navigationBounds)
        assertEquals(GalleryLayoutBounds(16f, 0f, 840f, 815f), decision.contentBounds)
        assertNavigationInsidePane(decision)
    }

    @Test
    fun `expanded rtl centers the capped floating strip within logical insets`() {
        val decision = decision(
            width = 1000f,
            height = 900f,
            direction = LayoutDirection.Rtl,
            startInset = 20f,
            endInset = 8f,
        )

        assertEquals(GalleryNavigationLayout.BOTTOM_ROW, decision.layout)
        assertEquals(GalleryLayoutBounds(8f, 0f, 980f, 900f), decision.paneBounds)
        assertEquals(GalleryLayoutBounds(284f, 827f, 704f, 888f), decision.navigationBounds)
        assertEquals(GalleryLayoutBounds(8f, 0f, 980f, 815f), decision.contentBounds)
        assertNavigationInsidePane(decision)
    }

    @Test
    fun `vertical hinge constrains compact strip to logical-start ltr pane`() {
        val decision = decision(
            width = 700f,
            hinge = GallerySeparatingHinge(GalleryHingeOrientation.VERTICAL, 340f, 360f),
        )

        assertEquals(GalleryNavigationLayout.BOTTOM_REFLOW, decision.layout)
        assertEquals(GalleryLayoutBounds(0f, 0f, 340f, 800f), decision.paneBounds)
        assertEquals(GalleryLayoutBounds(16f, 676f, 324f, 788f), decision.navigationBounds)
        assertEquals(GalleryLayoutBounds(0f, 0f, 340f, 664f), decision.contentBounds)
        assertEquals(
            listOf(
                GalleryRootLayoutRegion(GalleryLayoutBounds(0f, 0f, 340f, 800f), 136f),
                GalleryRootLayoutRegion(GalleryLayoutBounds(360f, 0f, 700f, 800f), 0f),
            ),
            decision.contentRegions,
        )
        assertNavigationInsidePane(decision)
    }

    @Test
    fun `zero-width vertical hinge constrains compact strip to logical-start ltr pane`() {
        val decision = decision(
            width = 700f,
            hinge = GallerySeparatingHinge(GalleryHingeOrientation.VERTICAL, 350f, 350f),
        )

        assertEquals(GalleryNavigationLayout.BOTTOM_REFLOW, decision.layout)
        assertEquals(GalleryLayoutBounds(0f, 0f, 350f, 800f), decision.paneBounds)
        assertEquals(GalleryLayoutBounds(16f, 676f, 334f, 788f), decision.navigationBounds)
        assertEquals(GalleryLayoutBounds(0f, 0f, 350f, 664f), decision.contentBounds)
        assertEquals(
            listOf(
                GalleryRootLayoutRegion(GalleryLayoutBounds(0f, 0f, 350f, 800f), 136f),
                GalleryRootLayoutRegion(GalleryLayoutBounds(350f, 0f, 700f, 800f), 0f),
            ),
            decision.contentRegions,
        )
        assertNavigationInsidePane(decision)
    }

    @Test
    fun `vertical hinge tie selects logical-start rtl pane for compact strip`() {
        val decision = decision(
            width = 700f,
            direction = LayoutDirection.Rtl,
            hinge = GallerySeparatingHinge(GalleryHingeOrientation.VERTICAL, 340f, 360f),
        )

        assertEquals(GalleryNavigationLayout.BOTTOM_REFLOW, decision.layout)
        assertEquals(GalleryLayoutBounds(360f, 0f, 700f, 800f), decision.paneBounds)
        assertEquals(GalleryLayoutBounds(376f, 676f, 684f, 788f), decision.navigationBounds)
        assertEquals(
            listOf(
                GalleryRootLayoutRegion(GalleryLayoutBounds(360f, 0f, 700f, 800f), 136f),
                GalleryRootLayoutRegion(GalleryLayoutBounds(0f, 0f, 340f, 800f), 0f),
            ),
            decision.contentRegions,
        )
        assertNavigationInsidePane(decision)
    }

    @Test
    fun `zero-width vertical hinge tie selects logical-start rtl pane for compact strip`() {
        val decision = decision(
            width = 700f,
            direction = LayoutDirection.Rtl,
            hinge = GallerySeparatingHinge(GalleryHingeOrientation.VERTICAL, 350f, 350f),
        )

        assertEquals(GalleryNavigationLayout.BOTTOM_REFLOW, decision.layout)
        assertEquals(GalleryLayoutBounds(350f, 0f, 700f, 800f), decision.paneBounds)
        assertEquals(GalleryLayoutBounds(366f, 676f, 684f, 788f), decision.navigationBounds)
        assertEquals(
            listOf(
                GalleryRootLayoutRegion(GalleryLayoutBounds(350f, 0f, 700f, 800f), 136f),
                GalleryRootLayoutRegion(GalleryLayoutBounds(0f, 0f, 350f, 800f), 0f),
            ),
            decision.contentRegions,
        )
        assertNavigationInsidePane(decision)
    }

    @Test
    fun `vertical hinge centers expanded compact strip in one pane`() {
        val decision = decision(
            width = 1800f,
            height = 1000f,
            hinge = GallerySeparatingHinge(GalleryHingeOrientation.VERTICAL, 880f, 920f),
        )

        assertEquals(GalleryNavigationLayout.BOTTOM_ROW, decision.layout)
        assertEquals(GalleryLayoutBounds(0f, 0f, 880f, 1000f), decision.paneBounds)
        assertEquals(GalleryLayoutBounds(230f, 927f, 650f, 988f), decision.navigationBounds)
        assertEquals(GalleryLayoutBounds(0f, 0f, 880f, 915f), decision.contentBounds)
        assertNavigationInsidePane(decision)
    }

    @Test
    fun `zero-width vertical hinge centers expanded compact strip in one pane`() {
        val decision = decision(
            width = 1800f,
            height = 1000f,
            hinge = GallerySeparatingHinge(GalleryHingeOrientation.VERTICAL, 900f, 900f),
        )

        assertEquals(GalleryNavigationLayout.BOTTOM_ROW, decision.layout)
        assertEquals(GalleryLayoutBounds(0f, 0f, 900f, 1000f), decision.paneBounds)
        assertEquals(GalleryLayoutBounds(240f, 927f, 660f, 988f), decision.navigationBounds)
        assertEquals(GalleryLayoutBounds(0f, 0f, 900f, 915f), decision.contentBounds)
        assertNavigationInsidePane(decision)
    }

    @Test
    fun `horizontal hinge centers compact strip in safe lower band`() {
        val decision = decision(
            width = 600f,
            height = 800f,
            bottomInset = 20f,
            hinge = GallerySeparatingHinge(GalleryHingeOrientation.HORIZONTAL, 620f, 640f),
        )

        assertEquals(GalleryNavigationLayout.BOTTOM_ROW, decision.layout)
        assertEquals(GalleryLayoutBounds(0f, 640f, 600f, 780f), decision.paneBounds)
        assertEquals(GalleryLayoutBounds(90f, 707f, 510f, 768f), decision.navigationBounds)
        assertEquals(GalleryLayoutBounds(0f, 640f, 600f, 695f), decision.contentBounds)
        assertEquals(
            listOf(
                GalleryRootLayoutRegion(GalleryLayoutBounds(0f, 0f, 600f, 620f), 0f),
                GalleryRootLayoutRegion(GalleryLayoutBounds(0f, 640f, 600f, 780f), 85f),
            ),
            decision.contentRegions,
        )
        assertTrue(decision.contentRegions.none {
            it.bounds.topDp < 640f && it.bounds.bottomDp > 620f
        })
        assertTrue(decision.navigationBounds.topDp >= 640f)
        assertNavigationInsidePane(decision)
    }

    @Test
    fun `horizontal hinge keeps high-font compact reflow below hinge and inset`() {
        val decision = decision(
            width = 1000f,
            height = 1000f,
            fontScale = 2f,
            topInset = 40f,
            bottomInset = 24f,
            hinge = GallerySeparatingHinge(GalleryHingeOrientation.HORIZONTAL, 300f, 320f),
        )

        assertEquals(GalleryNavigationLayout.BOTTOM_REFLOW, decision.layout)
        assertEquals(GalleryLayoutBounds(0f, 320f, 1000f, 976f), decision.paneBounds)
        assertEquals(GalleryLayoutBounds(290f, 826f, 710f, 964f), decision.navigationBounds)
        assertEquals(GalleryLayoutBounds(0f, 320f, 1000f, 814f), decision.contentBounds)
        assertTrue(decision.navigationBounds.topDp >= 320f)
        assertNavigationInsidePane(decision)
    }

    @Test
    fun `rtl safe drawing insets center compact strip and content`() {
        val decision = decision(
            width = 500f,
            height = 800f,
            direction = LayoutDirection.Rtl,
            startInset = 16f,
            topInset = 24f,
            endInset = 20f,
            bottomInset = 32f,
        )

        assertEquals(GalleryLayoutBounds(20f, 24f, 484f, 768f), decision.paneBounds)
        assertBounds(GalleryLayoutBounds(42f, 695f, 462f, 756f), decision.navigationBounds)
        assertEquals(GalleryLayoutBounds(20f, 24f, 484f, 683f), decision.contentBounds)
        assertNavigationInsidePane(decision)
    }

    @Test
    fun `horizontal hinge keeps full ready regions and exact overlay clearance`() {
        val decision = decision(
            width = 600f,
            height = 800f,
            bottomInset = 20f,
            hinge = GallerySeparatingHinge(GalleryHingeOrientation.HORIZONTAL, 620f, 640f),
        )

        val bodies = resolveGalleryBodyRegions(
            layoutRegions = decision.contentRegions,
            headerHeightDp = 104f,
            ready = true,
        )

        assertEquals(
            listOf(
                GalleryRootLayoutRegion(GalleryLayoutBounds(0f, 104f, 600f, 620f), 0f),
                GalleryRootLayoutRegion(GalleryLayoutBounds(0f, 640f, 600f, 780f), 85f),
            ),
            bodies,
        )
        assertTrue(bodies.first().bounds.heightDp > 4 * GallerySizes.minimumTouchTarget.value)
    }

    @Test
    fun `vertical hinge gives ready body both full safe regions with one overlay clearance`() {
        val decision = decision(
            width = 700f,
            hinge = GallerySeparatingHinge(GalleryHingeOrientation.VERTICAL, 340f, 360f),
        )

        val bodies = resolveGalleryBodyRegions(
            layoutRegions = decision.contentRegions,
            headerHeightDp = 144f,
            ready = true,
        )

        assertEquals(
            listOf(
                GalleryRootLayoutRegion(GalleryLayoutBounds(0f, 144f, 340f, 800f), 136f),
                GalleryRootLayoutRegion(GalleryLayoutBounds(360f, 0f, 700f, 800f), 0f),
            ),
            bodies,
        )
        assertTrue(bodies.none { it.bounds.leftDp < 360f && it.bounds.rightDp > 340f })
    }

    @Test
    fun `zero-width vertical hinge gives ready body both touching safe regions with one overlay clearance`() {
        val decision = decision(
            width = 700f,
            hinge = GallerySeparatingHinge(GalleryHingeOrientation.VERTICAL, 350f, 350f),
        )

        val bodies = resolveGalleryBodyRegions(
            layoutRegions = decision.contentRegions,
            headerHeightDp = 144f,
            ready = true,
        )

        assertEquals(
            listOf(
                GalleryRootLayoutRegion(GalleryLayoutBounds(0f, 144f, 350f, 800f), 136f),
                GalleryRootLayoutRegion(GalleryLayoutBounds(350f, 0f, 700f, 800f), 0f),
            ),
            bodies,
        )
        assertTrue(bodies.none { it.bounds.leftDp < 350f && it.bounds.rightDp > 350f })
    }

    @Test
    fun `vertical hinge body spans two regions across a separating hinge`() {
        val result = resolveGalleryVerticalHingeBody(
            layoutRegions = listOf(
                GalleryRootLayoutRegion(GalleryLayoutBounds(0f, 0f, 340f, 800f), 136f),
                GalleryRootLayoutRegion(GalleryLayoutBounds(360f, 0f, 700f, 800f), 0f),
            ),
            headerHeightDp = 144f,
        )

        assertEquals(
            GalleryRootLayoutRegion(GalleryLayoutBounds(0f, 144f, 700f, 800f), 136f) to GalleryVerticalHinge(340f, 360f),
            result,
        )
    }

    @Test
    fun `zero-width vertical hinge body spans touching regions`() {
        val result = resolveGalleryVerticalHingeBody(
            layoutRegions = listOf(
                GalleryRootLayoutRegion(GalleryLayoutBounds(0f, 0f, 350f, 800f), 136f),
                GalleryRootLayoutRegion(GalleryLayoutBounds(350f, 0f, 700f, 800f), 0f),
            ),
            headerHeightDp = 144f,
        )

        assertEquals(
            GalleryRootLayoutRegion(GalleryLayoutBounds(0f, 144f, 700f, 800f), 136f) to GalleryVerticalHinge(350f, 350f),
            result,
        )
    }

    @Test
    fun `vertical hinge body rejects overlapping regions`() {
        val result = resolveGalleryVerticalHingeBody(
            layoutRegions = listOf(
                GalleryRootLayoutRegion(GalleryLayoutBounds(0f, 0f, 360f, 800f), 0f),
                GalleryRootLayoutRegion(GalleryLayoutBounds(350f, 0f, 700f, 800f), 0f),
            ),
            headerHeightDp = 0f,
        )

        assertEquals(null, result)
    }

    @Test
    fun `vertical hinge rejects inverted bounds`() {
        assertThrows<IllegalArgumentException> { GalleryVerticalHinge(360f, 340f) }
    }

    @Test
    fun `body resolver filters regions shorter than the minimum height`() {
        val bodies = resolveGalleryBodyRegions(
            layoutRegions = listOf(
                GalleryRootLayoutRegion(GalleryLayoutBounds(0f, 0f, 340f, 184f), 0f),
                GalleryRootLayoutRegion(GalleryLayoutBounds(0f, 184f, 340f, 280f), 0f),
                GalleryRootLayoutRegion(GalleryLayoutBounds(0f, 280f, 700f, 800f), 0f),
            ),
            headerHeightDp = 104f,
            ready = true,
        )

        assertEquals(
            listOf(
                GalleryRootLayoutRegion(GalleryLayoutBounds(0f, 184f, 340f, 280f), 0f),
                GalleryRootLayoutRegion(GalleryLayoutBounds(0f, 280f, 700f, 800f), 0f),
            ),
            bodies,
        )
    }

    @Test
    fun `non-ready body selects one region that can retain a touch target`() {
        val bodies = resolveGalleryBodyRegions(
            layoutRegions = listOf(
                GalleryRootLayoutRegion(GalleryLayoutBounds(0f, 0f, 340f, 628f), 152f),
                GalleryRootLayoutRegion(GalleryLayoutBounds(360f, 0f, 700f, 800f), 0f),
            ),
            headerHeightDp = 144f,
            ready = false,
        )

        assertEquals(
            listOf(GalleryRootLayoutRegion(GalleryLayoutBounds(360f, 0f, 700f, 800f), 0f)),
            bodies,
        )
        assertTrue(bodies.single().bounds.heightDp >= GallerySizes.minimumTouchTarget.value)
        assertTrue(bodies.single().bounds.widthDp >= GallerySizes.minimumTouchTarget.value)
    }

    @Test
    fun `non-ready body picks one of two touching regions`() {
        val bodies = resolveGalleryBodyRegions(
            layoutRegions = listOf(
                GalleryRootLayoutRegion(GalleryLayoutBounds(0f, 0f, 350f, 628f), 152f),
                GalleryRootLayoutRegion(GalleryLayoutBounds(350f, 0f, 700f, 800f), 0f),
            ),
            headerHeightDp = 144f,
            ready = false,
        )

        assertEquals(
            listOf(GalleryRootLayoutRegion(GalleryLayoutBounds(350f, 0f, 700f, 800f), 0f)),
            bodies,
        )
    }

    private fun GalleryLayoutBounds.overlaps(other: GalleryLayoutBounds): Boolean =
        leftDp < other.rightDp &&
            rightDp > other.leftDp &&
            topDp < other.bottomDp &&
            bottomDp > other.topDp

    private fun assertNavigationInsidePane(decision: GalleryNavigationDecision) {
        assertTrue(decision.navigationBounds.leftDp >= decision.paneBounds.leftDp)
        assertTrue(decision.navigationBounds.topDp >= decision.paneBounds.topDp)
        assertTrue(decision.navigationBounds.rightDp <= decision.paneBounds.rightDp)
        assertTrue(decision.navigationBounds.bottomDp <= decision.paneBounds.bottomDp)
    }


    private fun assertBounds(expected: GalleryLayoutBounds, actual: GalleryLayoutBounds) {
        assertEquals(expected.leftDp, actual.leftDp, 0.001f)
        assertEquals(expected.topDp, actual.topDp, 0.001f)
        assertEquals(expected.rightDp, actual.rightDp, 0.001f)
        assertEquals(expected.bottomDp, actual.bottomDp, 0.001f)
    }

    private fun decision(
        width: Float,
        height: Float = 800f,
        fontScale: Float = 1f,
        direction: LayoutDirection = LayoutDirection.Ltr,
        startInset: Float = 0f,
        topInset: Float = 0f,
        endInset: Float = 0f,
        bottomInset: Float = 0f,
        hinge: GallerySeparatingHinge? = null,
    ) = resolveGalleryNavigationLayout(
        widthDp = width,
        heightDp = height,
        fontScale = fontScale,
        layoutDirection = direction,
        safeInsets = GallerySafeInsets(startInset, topInset, endInset, bottomInset),
        hinge = hinge,
    )
}
