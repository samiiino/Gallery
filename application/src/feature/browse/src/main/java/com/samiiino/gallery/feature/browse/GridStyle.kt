package com.samiiino.gallery.feature.browse

import com.samiiino.gallery.preferences.DayRadius
import com.samiiino.gallery.preferences.CheckPosition
import com.samiiino.gallery.preferences.DateAlignment
import com.samiiino.gallery.preferences.DragScrollSpeed
import com.samiiino.gallery.preferences.DayHeaderSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp
import com.samiiino.gallery.preferences.AppPreferences
import com.samiiino.gallery.preferences.AppToggle
import com.samiiino.gallery.preferences.GridSpacing
import com.samiiino.gallery.preferences.SelectionStyle
import com.samiiino.gallery.preferences.TileCorners

/** How the photo grids look and select, as chosen in settings. */
data class GridStyle(
    val spacing: GridSpacing = GridSpacing.THIN,
    val corners: TileCorners = TileCorners.SOFT,
    val selection: SelectionStyle = SelectionStyle.SHRINK,
    val dayGroupCorners: Boolean = true,
    val dragSelect: Boolean = true,
    val headerSize: DayHeaderSize = DayHeaderSize.NORMAL,
    val fileNames: Boolean = false,
    val haptics: Boolean = true,
    val scrollSpeed: DragScrollSpeed = DragScrollSpeed.NORMAL,
    val dateAlignment: DateAlignment = DateAlignment.START,
    val checkPosition: CheckPosition = CheckPosition.TOP_END,
    val dayRadius: DayRadius = DayRadius.MEDIUM,
    val tileBorder: Boolean = false,
) {
    val gapDp: Float get() = spacing.dp
    val tileShape = RoundedCornerShape(corners.dp.dp)
}

val LocalGridStyle = staticCompositionLocalOf { GridStyle() }

fun AppPreferences.gridStyle() = GridStyle(gridSpacing, tileCorners, selectionStyle,
    isOn(AppToggle.DAY_GROUP_CORNERS), isOn(AppToggle.DRAG_SELECT),
    dayHeaderSize, isOn(AppToggle.FILE_NAMES), isOn(AppToggle.SELECTION_HAPTICS), dragScrollSpeed,
    dateAlignment, checkPosition, dayGroupRadius, isOn(AppToggle.TILE_BORDER))
