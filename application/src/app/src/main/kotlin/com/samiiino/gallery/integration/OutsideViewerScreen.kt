package com.samiiino.gallery.integration

import android.net.Uri
import android.text.BidiFormatter
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.samiiino.gallery.R
import com.samiiino.gallery.design.withoutBidiControls
import com.samiiino.gallery.media.OutsideMedia
import com.samiiino.gallery.media.OutsideMediaLabels
import com.samiiino.gallery.media.OutsideVideoStart
import com.samiiino.gallery.preferences.VideoStart

@Composable
internal fun OutsideViewerScreen(
    uri: Uri,
    mime: String?,
    name: String,
    videoStart: OutsideVideoStart,
    canShare: Boolean,
    canEdit: Boolean,
    onShare: () -> Unit,
    onEdit: () -> Unit,
    onClose: () -> Unit,
    onChromeChange: (Boolean) -> Unit,
) {
    var chrome by rememberSaveable { mutableStateOf(true) }
    LaunchedEffect(chrome) { onChromeChange(chrome) }
    val title = BidiFormatter.getInstance().unicodeWrap(withoutBidiControls(name))
    Box(Modifier.fillMaxSize().background(Color.Black).testTag("outside-viewer")) {
        OutsideMedia(
            uri,
            mime,
            OutsideMediaLabels(
                stringResource(R.string.gallery_outside_photo),
                stringResource(R.string.gallery_outside_video),
                stringResource(R.string.gallery_outside_play),
                stringResource(R.string.gallery_outside_pause),
                stringResource(R.string.gallery_outside_failed),
                stringResource(R.string.gallery_outside_image_failed),
            ),
            videoStart = videoStart,
            onTapLabel = stringResource(if (chrome) R.string.gallery_outside_hide_controls else R.string.gallery_outside_show_controls),
            onTap = { chrome = !chrome },
            modifier = Modifier.fillMaxSize(),
        )
        AnimatedVisibility(chrome, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.TopCenter)) {
            Row(
                Modifier.fillMaxWidth().background(Color.Black.copy(alpha = 0.56f))
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                    .padding(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClose) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.gallery_outside_close), tint = Color.White) }
                Text(title, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f))
            }
        }
        AnimatedVisibility(chrome && (canShare || canEdit), enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.BottomCenter)) {
            Row(
                Modifier.fillMaxWidth().background(Color.Black.copy(alpha = 0.5f))
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
                    .padding(8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                if (canShare) IconButton(onShare, Modifier.testTag("outside-share")) {
                    Icon(Icons.Rounded.Share, stringResource(R.string.gallery_outside_share), tint = Color.White)
                }
                if (canEdit) IconButton(onEdit, Modifier.testTag("outside-edit")) {
                    Icon(Icons.Rounded.Edit, stringResource(R.string.gallery_outside_edit), tint = Color.White)
                }
            }
        }
    }
}

internal fun VideoStart.toOutsideVideoStart(): OutsideVideoStart = when (this) {
    VideoStart.TAP -> OutsideVideoStart.TAP
    VideoStart.AUTOPLAY_MUTED -> OutsideVideoStart.AUTOPLAY_MUTED
    VideoStart.AUTOPLAY_SOUND -> OutsideVideoStart.AUTOPLAY_SOUND
}
