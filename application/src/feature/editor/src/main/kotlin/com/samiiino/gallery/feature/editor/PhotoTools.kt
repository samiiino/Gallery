package com.samiiino.gallery.feature.editor

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import com.samiiino.gallery.media.edit.EditCrop
import com.samiiino.gallery.media.edit.PixelSize

internal class PhotoTool(
    val tool: EditorTool,
    val icon: ImageVector,
    @StringRes val label: Int,
    val controller: @Composable (state: EditorState, model: EditorViewModel) -> PhotoToolController,
)

internal interface PhotoToolController {
    val wholePicture: Boolean

    @Composable
    fun Panel()

    @Composable
    fun Overlay(display: PixelSize, crop: EditCrop)
}

internal val photoTools: List<PhotoTool> = listOf(
    cropTool,
    looksTool,
    adjustTool,
    markupTool,
    hideTool,
)
