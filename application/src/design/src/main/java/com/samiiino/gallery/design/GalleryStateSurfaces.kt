package com.samiiino.gallery.design

import androidx.compose.foundation.background
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PermMedia
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

internal const val GALLERY_LOADING_REVEAL_DELAY_MS = 400L

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun GalleryLoadingState(
    status: String,
    modifier: Modifier = Modifier,
    progress: Float? = null,
    onCancel: (() -> Unit)? = null,
    title: String? = stringResource(R.string.design_loading_title),
) {
    var revealed by remember { mutableStateOf(progress != null || onCancel != null) }
    LaunchedEffect(Unit) {
        delay(GALLERY_LOADING_REVEAL_DELAY_MS)
        revealed = true
    }
    if (!revealed) {
        Box(modifier.fillMaxSize())
        return
    }
    GalleryStateSurface(
        title = title,
        message = status,
        modifier = modifier,
        symbol = null,
        body = {
            if (progress == null) {
                ContainedLoadingIndicator(
                    modifier = Modifier
                        .size(72.dp)
                        .semantics { progressBarRangeInfo = androidx.compose.ui.semantics.ProgressBarRangeInfo.Indeterminate },
                )
            } else {
                LinearWavyProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        actionLabel = onCancel?.let { stringResource(R.string.design_loading_cancel) },
        onAction = onCancel,
        primaryAction = false,
    )
}

@Composable
fun GalleryEmptyState(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    GalleryStateSurface(title, message, modifier, GalleryStateSymbol.EMPTY, actionLabel = actionLabel, onAction = onAction)
}

enum class GalleryPermissionScope { IMAGES, VIDEOS, IMAGES_AND_VIDEOS }

@Composable
fun GalleryPermissionState(
    scope: GalleryPermissionScope,
    onRequestAccess: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val message = when (scope) {
        GalleryPermissionScope.IMAGES -> stringResource(R.string.design_permission_images)
        GalleryPermissionScope.VIDEOS -> stringResource(R.string.design_permission_videos)
        GalleryPermissionScope.IMAGES_AND_VIDEOS -> stringResource(R.string.design_permission_both)
    }
    GalleryStateSurface(
        title = stringResource(R.string.design_permission_title),
        message = message,
        modifier = modifier,
        symbol = GalleryStateSymbol.PERMISSION,
        actionLabel = stringResource(R.string.design_permission_action),
        onAction = onRequestAccess,
    )
}

@Composable
fun GalleryErrorState(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    title: String = stringResource(R.string.design_error_title),
) {
    GalleryStateSurface(
        title = title,
        message = message,
        modifier = modifier,
        symbol = GalleryStateSymbol.ERROR,
        actionLabel = stringResource(R.string.design_retry),
        onAction = onRetry,
    )
}

private enum class GalleryStateSymbol { EMPTY, PERMISSION, ERROR }

@Composable
private fun GalleryStateSurface(
    title: String?,
    message: String,
    modifier: Modifier,
    symbol: GalleryStateSymbol?,
    body: (@Composable () -> Unit)? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    primaryAction: Boolean = true,
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight)
                .padding(GallerySpacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(GallerySpacing.md, Alignment.CenterVertically),
        ) {
            symbol?.let { StateArt(it) }
            title?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.headlineSmallEmphasized,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.semantics { heading() },
                )
            }
            Text(
                text = message,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            body?.invoke()
            if (actionLabel != null && onAction != null) {
                if (primaryAction) {
                    Button(
                        onClick = onAction,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.heightIn(min = GallerySizes.preferredTouchTarget),
                        contentPadding = ButtonDefaults.contentPaddingFor(GallerySizes.preferredTouchTarget),
                    ) {
                        Text(actionLabel, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                    }
                } else {
                    OutlinedButton(
                        onClick = onAction,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.heightIn(min = GallerySizes.minimumTouchTarget),
                    ) {
                        Text(actionLabel, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}

@Composable
private fun StateArt(symbol: GalleryStateSymbol) {
    val scheme = MaterialTheme.colorScheme
    val error = symbol == GalleryStateSymbol.ERROR
    val base = when (symbol) {
        GalleryStateSymbol.EMPTY -> GalleryShape.COOKIE12
        GalleryStateSymbol.PERMISSION -> GalleryShape.CLOVER8
        GalleryStateSymbol.ERROR -> GalleryShape.SOFT_BURST
    }
    val accent = when (symbol) {
        GalleryStateSymbol.EMPTY -> GalleryShape.FLOWER
        GalleryStateSymbol.PERMISSION -> GalleryShape.GEM
        GalleryStateSymbol.ERROR -> GalleryShape.COOKIE4
    }
    Box(Modifier.size(168.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.size(148.dp).background(if (error) scheme.errorContainer else scheme.primaryContainer, base.asShape()))
        Box(
            Modifier.align(Alignment.TopEnd).size(52.dp)
                .background(if (error) scheme.error else scheme.tertiaryContainer, accent.asShape()),
        )
        Box(Modifier.align(Alignment.BottomStart).padding(8.dp).size(28.dp).background(scheme.secondaryContainer, GalleryShape.CIRCLE.asShape()))
        Icon(
            imageVector = when (symbol) {
                GalleryStateSymbol.EMPTY -> Icons.Rounded.PhotoLibrary
                GalleryStateSymbol.PERMISSION -> Icons.Rounded.PermMedia
                GalleryStateSymbol.ERROR -> Icons.Rounded.ErrorOutline
            },
            contentDescription = null,
            modifier = Modifier.size(60.dp),
            tint = if (error) scheme.onErrorContainer else scheme.onPrimaryContainer,
        )
    }
}
