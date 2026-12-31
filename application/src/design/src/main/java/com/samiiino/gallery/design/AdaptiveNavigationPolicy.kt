package com.samiiino.gallery.design

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.LayoutDirection

enum class GalleryWindowWidthClass {
    COMPACT,
    MEDIUM,
    EXPANDED,
}


fun resolveGalleryWindowWidthClass(widthDp: Float): GalleryWindowWidthClass {
    require(widthDp > 0f)
    return when {
        widthDp < 600f -> GalleryWindowWidthClass.COMPACT
        widthDp < 840f -> GalleryWindowWidthClass.MEDIUM
        else -> GalleryWindowWidthClass.EXPANDED
    }
}

enum class GalleryNavigationLayout { BOTTOM_ROW, BOTTOM_REFLOW }

@Immutable
data class GalleryLayoutBounds(
    val leftDp: Float,
    val topDp: Float,
    val rightDp: Float,
    val bottomDp: Float,
) {
    init {
        require(leftDp >= 0f && topDp >= 0f)
        require(rightDp >= leftDp && bottomDp >= topDp)
    }

    val widthDp: Float get() = rightDp - leftDp
    val heightDp: Float get() = bottomDp - topDp
}

@Immutable
data class GalleryRootLayoutRegion(
    val bounds: GalleryLayoutBounds,
    val bottomOverlayClearanceDp: Float,
) {
    init {
        require(bottomOverlayClearanceDp >= 0f)
    }
}

@Immutable
data class GalleryNavigationDecision(
    val windowWidthClass: GalleryWindowWidthClass,
    val layout: GalleryNavigationLayout,
    val safeBounds: GalleryLayoutBounds,
    val paneBounds: GalleryLayoutBounds,
    val navigationBounds: GalleryLayoutBounds,
    val contentBounds: GalleryLayoutBounds,
    val contentRegions: List<GalleryRootLayoutRegion>,
    val navigationItemHeightDp: Float,
)

fun resolveGalleryNavigationLayout(
    widthDp: Float,
    heightDp: Float,
    fontScale: Float,
    layoutDirection: LayoutDirection,
    safeInsets: GallerySafeInsets,
    hinge: GallerySeparatingHinge?,
    minimumItemHeightDp: Float = 0f,
): GalleryNavigationDecision {
    require(widthDp > 0f && heightDp > 0f && fontScale > 0f)
    val safeLeft = if (layoutDirection == LayoutDirection.Ltr) safeInsets.startDp else safeInsets.endDp
    val safeRight = widthDp - if (layoutDirection == LayoutDirection.Ltr) safeInsets.endDp else safeInsets.startDp
    val safeBounds = GalleryLayoutBounds(
        leftDp = safeLeft.coerceAtMost(widthDp),
        topDp = safeInsets.topDp.coerceAtMost(heightDp),
        rightDp = safeRight.coerceIn(safeLeft.coerceAtMost(widthDp), widthDp),
        bottomDp = (heightDp - safeInsets.bottomDp).coerceIn(safeInsets.topDp.coerceAtMost(heightDp), heightDp),
    )
    val hingeSafeRegions = splitHingeSafeRegions(safeBounds, hinge, layoutDirection)
    val pane = selectNavigationPane(hingeSafeRegions, hinge)
    val itemHeight = maxOf(
        GallerySizes.minimumTouchTarget.value,
        minimumItemHeightDp,
        GallerySizes.navigationItemVerticalPadding.value * 2f +
            GallerySizes.navigationIcon.value +
            GallerySizes.navigationLabelGap.value +
            GallerySizes.navigationLabelLineHeight.value * fontScale,
    )
    val margin = GallerySizes.navigationOuterMargin.value
    val horizontalMargin = GallerySizes.navigationHorizontalMargin.value
    val maximumNavigationWidth = GallerySizes.navigationMaximumWidth.value
    val availableNavigationWidth = (pane.widthDp - horizontalMargin * 2f).coerceAtLeast(0f)
    val cappedNavigationWidth = minOf(availableNavigationWidth, maximumNavigationWidth)
    val destinationCount = GalleryDisplayOptions.tabs.size
    val oneRowWidth = GallerySizes.navigationLabelMinimumWidth.value * fontScale * destinationCount +
        GallerySizes.navigationVerticalPadding.value * 2f + GallerySizes.navigationItemGap.value * (destinationCount - 1)
    val layout = if (fontScale >= 1.8f || pane.widthDp < 360f || oneRowWidth > cappedNavigationWidth) {
        GalleryNavigationLayout.BOTTOM_REFLOW
    } else {
        GalleryNavigationLayout.BOTTOM_ROW
    }
    val navigationWidth = cappedNavigationWidth
    val navigationLeft = pane.leftDp + (pane.widthDp - navigationWidth) / 2f
    val rowCount = if (layout == GalleryNavigationLayout.BOTTOM_REFLOW && destinationCount > 3) 2 else 1
    val navigationHeight =
        itemHeight * rowCount +
            GallerySizes.navigationItemGap.value * (rowCount - 1) +
            GallerySizes.navigationVerticalPadding.value * 2f
    val navigationTop = (pane.bottomDp - margin - navigationHeight).coerceAtLeast(pane.topDp)
    val navigation = GalleryLayoutBounds(
        leftDp = navigationLeft,
        topDp = navigationTop,
        rightDp = navigationLeft + navigationWidth,
        bottomDp = (navigationTop + navigationHeight).coerceAtMost(pane.bottomDp),
    )
    val content = GalleryLayoutBounds(
        leftDp = pane.leftDp,
        topDp = pane.topDp,
        rightDp = pane.rightDp,
        bottomDp = (navigation.topDp - margin).coerceAtLeast(pane.topDp),
    )
    val contentRegions = hingeSafeRegions.map { region ->
        GalleryRootLayoutRegion(
            bounds = region,
            bottomOverlayClearanceDp = if (region == pane) {
                region.bottomDp - navigation.topDp + GallerySpacing.sm.value
            } else {
                0f
            },
        )
    }
    return GalleryNavigationDecision(
        windowWidthClass = resolveGalleryWindowWidthClass(widthDp),
        layout = layout,
        safeBounds = safeBounds,
        paneBounds = pane,
        navigationBounds = navigation,
        contentBounds = content,
        contentRegions = contentRegions,
        navigationItemHeightDp = itemHeight,
    )
}

private fun splitHingeSafeRegions(
    safeBounds: GalleryLayoutBounds,
    hinge: GallerySeparatingHinge?,
    layoutDirection: LayoutDirection,
): List<GalleryLayoutBounds> {
    if (hinge == null) return listOf(safeBounds)
    return when (hinge.orientation) {
        GalleryHingeOrientation.VERTICAL -> {
            if (hinge.endDp <= safeBounds.leftDp || hinge.startDp >= safeBounds.rightDp) {
                return listOf(safeBounds)
            }
            val left = GalleryLayoutBounds(
                safeBounds.leftDp,
                safeBounds.topDp,
                hinge.startDp.coerceIn(safeBounds.leftDp, safeBounds.rightDp),
                safeBounds.bottomDp,
            )
            val right = GalleryLayoutBounds(
                hinge.endDp.coerceIn(safeBounds.leftDp, safeBounds.rightDp),
                safeBounds.topDp,
                safeBounds.rightDp,
                safeBounds.bottomDp,
            )
            if (layoutDirection == LayoutDirection.Ltr) listOf(left, right) else listOf(right, left)
        }
        GalleryHingeOrientation.HORIZONTAL -> {
            if (hinge.endDp <= safeBounds.topDp || hinge.startDp >= safeBounds.bottomDp) {
                return listOf(safeBounds)
            }
            listOf(
                GalleryLayoutBounds(
                    safeBounds.leftDp,
                    safeBounds.topDp,
                    safeBounds.rightDp,
                    hinge.startDp.coerceIn(safeBounds.topDp, safeBounds.bottomDp),
                ),
                GalleryLayoutBounds(
                    safeBounds.leftDp,
                    hinge.endDp.coerceIn(safeBounds.topDp, safeBounds.bottomDp),
                    safeBounds.rightDp,
                    safeBounds.bottomDp,
                ),
            )
        }
    }
}

private fun selectNavigationPane(
    regions: List<GalleryLayoutBounds>,
    hinge: GallerySeparatingHinge?,
): GalleryLayoutBounds {
    if (regions.size == 1) return regions.single()
    if (hinge?.orientation == GalleryHingeOrientation.HORIZONTAL) return regions.last()
    val first = regions.first()
    val second = regions.last()
    return if (first.widthDp >= second.widthDp) first else second
}
