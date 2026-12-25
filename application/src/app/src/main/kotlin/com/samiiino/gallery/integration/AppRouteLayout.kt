package com.samiiino.gallery.integration

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.IntRect
import com.samiiino.gallery.design.GalleryLayoutBounds
import com.samiiino.gallery.design.GalleryNavigationDecision
import com.samiiino.gallery.design.GalleryRootLayoutRegion
import com.samiiino.gallery.navigation.AppNavKey
import com.samiiino.gallery.navigation.FolderKey
import com.samiiino.gallery.navigation.RootKey
import kotlin.math.roundToInt

internal data class AppRouteLayout(
    val sceneBounds: GalleryLayoutBounds,
    val paneBounds: GalleryLayoutBounds,
    val rootRegions: List<GalleryRootLayoutRegion>,
    val folderRegions: List<GalleryRootLayoutRegion>,
) {
    fun boundsFor(route: AppNavKey?): GalleryLayoutBounds =
        if (route is RootKey || route is FolderKey) sceneBounds else paneBounds

    fun localBoundsFor(route: AppNavKey): GalleryLayoutBounds = boundsFor(route).relativeTo(sceneBounds)
}

internal fun resolveAppRouteLayout(decision: GalleryNavigationDecision): AppRouteLayout {
    val regions = decision.contentRegions.map { it.copy(bounds = it.bounds.relativeTo(decision.safeBounds)) }
    return AppRouteLayout(
        sceneBounds = decision.safeBounds,
        paneBounds = decision.paneBounds,
        rootRegions = regions,
        folderRegions = regions.map { it.copy(bottomOverlayClearanceDp = 0f) },
    )
}

private fun GalleryLayoutBounds.contains(other: GalleryLayoutBounds): Boolean =
    other.leftDp >= leftDp && other.topDp >= topDp && other.rightDp <= rightDp && other.bottomDp <= bottomDp

private fun GalleryLayoutBounds.relativeTo(parent: GalleryLayoutBounds): GalleryLayoutBounds {
    require(parent.contains(this)) { "A route region must be inside its host before translation" }
    return GalleryLayoutBounds(leftDp - parent.leftDp, topDp - parent.topDp, rightDp - parent.leftDp, bottomDp - parent.topDp)
}

internal fun GalleryLayoutBounds.toPixels(density: Float): IntRect = IntRect(
    (leftDp * density).roundToInt(), (topDp * density).roundToInt(),
    (rightDp * density).roundToInt(), (bottomDp * density).roundToInt(),
)

internal fun Modifier.clipToRouteRegions(regions: List<IntRect>, translationX: () -> Int = { 0 }): Modifier =
    if (regions.isEmpty()) this else drawWithContent {
        val x = translationX()
        regions.forEach { region ->
            clipRect((region.left - x).toFloat(), region.top.toFloat(), (region.right - x).toFloat(), region.bottom.toFloat()) {
                this@drawWithContent.drawContent()
            }
        }
    }
