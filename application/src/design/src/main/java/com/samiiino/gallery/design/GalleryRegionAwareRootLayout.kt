package com.samiiino.gallery.design

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp

@Composable
fun GalleryRegionAwareRootLayout(
    layoutRegions: List<GalleryRootLayoutRegion>,
    ready: Boolean,
    modifier: Modifier = Modifier,
    flowAcrossVerticalHinge: Boolean = false,
    header: @Composable () -> Unit,
    body: @Composable (
        regionIndex: Int,
        regionCount: Int,
        bottomOverlayClearanceDp: Float,
        modifier: Modifier,
    ) -> Unit,
) {
    SubcomposeLayout(modifier.fillMaxSize()) { constraints ->
        val regions = layoutRegions.filter { it.bounds.widthDp > 0f && it.bounds.heightDp > 0f }
        val headerBounds = regions.firstOrNull()?.bounds
            ?: GalleryLayoutBounds(0f, 0f, constraints.maxWidth / density, constraints.maxHeight / density)
        val headerPlaceable = subcompose("header") { Box(Modifier.clipToBounds()) { header() } }.single()
            .measure(Constraints(maxWidth = headerBounds.widthDp.dp.roundToPx(),
                minWidth = headerBounds.widthDp.dp.roundToPx(), maxHeight = headerBounds.heightDp.dp.roundToPx()))
        val bodyRegions = if (regions.isEmpty()) {
            listOf(GalleryRootLayoutRegion(
                bounds = headerBounds.copy(topDp = headerPlaceable.height / density),
                bottomOverlayClearanceDp = 0f,
            ))
        } else resolveGalleryBodyRegions(regions, headerPlaceable.height / density, ready)
        val spanned = if (flowAcrossVerticalHinge) resolveGalleryVerticalHingeBody(regions, headerPlaceable.height / density) else null
        val shownRegions = spanned?.first?.let(::listOf) ?: bodyRegions
        val bodies = shownRegions.mapIndexed { index, region ->
            val placeable = subcompose("body:$index") {
                CompositionLocalProvider(LocalGalleryVerticalHinge provides spanned?.second) {
                    Box(Modifier.fillMaxSize().clipToBounds()) {
                        body(index, shownRegions.size, region.bottomOverlayClearanceDp, Modifier.fillMaxSize())
                    }
                }
            }.single().measure(Constraints.fixed(region.bounds.widthDp.dp.roundToPx(), region.bounds.heightDp.dp.roundToPx()))
            region.bounds to placeable
        }
        layout(constraints.maxWidth, constraints.maxHeight) {
            headerPlaceable.place(headerBounds.leftDp.dp.roundToPx(), headerBounds.topDp.dp.roundToPx())
            bodies.forEach { (bounds, placeable) -> placeable.place(bounds.leftDp.dp.roundToPx(), bounds.topDp.dp.roundToPx()) }
        }
    }
}

fun resolveGalleryBodyRegions(
    layoutRegions: List<GalleryRootLayoutRegion>,
    headerHeightDp: Float,
    ready: Boolean,
): List<GalleryRootLayoutRegion> {
    require(headerHeightDp >= 0f)
    val minimumBodyHeightDp = GallerySizes.minimumTouchTarget.value * if (ready) 2f else 1f
    val candidates = layoutRegions
        .filter { it.bounds.widthDp > 0f && it.bounds.heightDp > 0f }
        .mapIndexedNotNull { index, region ->
            val bounds = region.bounds
            val top = if (index == 0) {
                (bounds.topDp + headerHeightDp).coerceAtMost(bounds.bottomDp)
            } else {
                bounds.topDp
            }
            val bodyBounds = GalleryLayoutBounds(bounds.leftDp, top, bounds.rightDp, bounds.bottomDp)
            region.copy(bounds = bodyBounds)
                .takeIf {
                    it.bounds.widthDp >= GallerySizes.minimumTouchTarget.value &&
                        it.bounds.heightDp >= minimumBodyHeightDp
                }
        }
    return if (ready) {
        candidates
    } else {
        candidates.maxByOrNull { it.bounds.widthDp * it.bounds.heightDp }
            ?.let(::listOf)
            .orEmpty()
    }
}

@Immutable
data class GalleryVerticalHinge(val leftDp: Float, val rightDp: Float) {
    init { require(leftDp >= 0f && rightDp >= leftDp) }
}

val LocalGalleryVerticalHinge = staticCompositionLocalOf<GalleryVerticalHinge?> { null }

fun resolveGalleryVerticalHingeBody(
    layoutRegions: List<GalleryRootLayoutRegion>,
    headerHeightDp: Float,
): Pair<GalleryRootLayoutRegion, GalleryVerticalHinge>? {
    val bodies = resolveGalleryBodyRegions(layoutRegions, headerHeightDp, ready = true)
    if (bodies.size != 2) return null
    val (left, right) = bodies.sortedBy { it.bounds.leftDp }
    if (left.bounds.rightDp > right.bounds.leftDp) return null
    val top = maxOf(left.bounds.topDp, right.bounds.topDp)
    val bottom = minOf(left.bounds.bottomDp, right.bounds.bottomDp)
    if (bottom - top < GallerySizes.minimumTouchTarget.value * 2f) return null
    val bounds = GalleryLayoutBounds(left.bounds.leftDp, top, right.bounds.rightDp, bottom)
    return GalleryRootLayoutRegion(bounds, maxOf(left.bottomOverlayClearanceDp, right.bottomOverlayClearanceDp)) to
        GalleryVerticalHinge(left.bounds.rightDp - bounds.leftDp, right.bounds.leftDp - bounds.leftDp)
}
