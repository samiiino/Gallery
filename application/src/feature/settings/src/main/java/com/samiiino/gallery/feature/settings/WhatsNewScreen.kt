package com.samiiino.gallery.feature.settings

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.text.BidiFormatter
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.SwipeDown
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import com.samiiino.gallery.design.GalleryGroupRowGap
import com.samiiino.gallery.design.GalleryGroupedRow
import com.samiiino.gallery.design.GalleryShape
import com.samiiino.gallery.design.GalleryShapeIcon
import com.samiiino.gallery.design.GallerySpacing
import com.samiiino.gallery.design.galleryGroupPosition
import com.samiiino.gallery.preferences.WhatsNewStep
import com.samiiino.gallery.preferences.installedAsUpdate
import com.samiiino.gallery.preferences.whatsNewStep
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

const val WHATS_NEW_RELEASE = "1.2.0"

private class WhatsNewChange(val icon: ImageVector, val title: Int, val body: Int)

private val CurrentChanges = listOf(
    WhatsNewChange(Icons.Rounded.Favorite, R.string.settings_whats_new_favorites_title, R.string.settings_whats_new_favorites_body),
    WhatsNewChange(Icons.Rounded.PushPin, R.string.settings_whats_new_pins_title, R.string.settings_whats_new_pins_body),
    WhatsNewChange(Icons.Rounded.CreateNewFolder, R.string.settings_whats_new_shortcuts_title, R.string.settings_whats_new_shortcuts_body),
    WhatsNewChange(Icons.Rounded.SwipeDown, R.string.settings_whats_new_swipe_title, R.string.settings_whats_new_swipe_body),
    WhatsNewChange(Icons.Rounded.Wallpaper, R.string.settings_whats_new_wallpaper_title, R.string.settings_whats_new_wallpaper_body),
    WhatsNewChange(Icons.Rounded.ZoomIn, R.string.settings_whats_new_zoom_title, R.string.settings_whats_new_zoom_body),
    WhatsNewChange(Icons.Rounded.GridView, R.string.settings_whats_new_grids_title, R.string.settings_whats_new_grids_body),
    WhatsNewChange(Icons.Rounded.MoreVert, R.string.settings_whats_new_menus_title, R.string.settings_whats_new_menus_body),
    WhatsNewChange(Icons.Rounded.Build, R.string.settings_whats_new_fixes_title, R.string.settings_whats_new_fixes_body),
)

private val ChangeShapes = listOf(GalleryShape.COOKIE6, GalleryShape.CLOVER4, GalleryShape.COOKIE7, GalleryShape.PENTAGON)

@Composable
fun WhatsNewAfterUpdate(shown: String?, versionName: String, onShown: suspend (release: String) -> Unit) {
    val context = LocalContext.current
    var checked by rememberSaveable { mutableStateOf(false) }
    var visible by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (checked) return@LaunchedEffect
        withFrameNanos {}
        val step = withContext(Dispatchers.IO) { whatsNewStep(shown, WHATS_NEW_RELEASE, context::wasUpdated) }
        checked = true
        if (step == WhatsNewStep.NONE) return@LaunchedEffect
        visible = step == WhatsNewStep.SHOW
        onShown(WHATS_NEW_RELEASE)
    }
    if (!visible) return
    val failed = stringResource(R.string.settings_about_link_failed,
        BidiFormatter.getInstance().unicodeWrap(AboutLink.RELEASES.shownAddress))
    WhatsNewDialog(versionName, {
        if (context.open(AboutLink.RELEASES, versionName)) visible = false
        else Toast.makeText(context, failed, Toast.LENGTH_LONG).show()
    }) { visible = false }
}

private fun Context.wasUpdated(): Boolean = runCatching {
    val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
    } else {
        @Suppress("DEPRECATION") packageManager.getPackageInfo(packageName, 0)
    }
    installedAsUpdate(info.firstInstallTime, info.lastUpdateTime)
}.getOrDefault(false)

@Composable
internal fun WhatsNewDialog(versionName: String, onOpenReleases: () -> Unit, onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val view = LocalView.current
        val light = MaterialTheme.colorScheme.surface.luminance() > 0.5f
        SideEffect {
            (view.parent as? DialogWindowProvider)?.window?.let { window ->
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = light
                    isAppearanceLightNavigationBars = light
                }
            }
        }
        Surface(Modifier.fillMaxSize().testTag("whats-new"), color = MaterialTheme.colorScheme.surface) {
            WhatsNewContent(versionName, onOpenReleases, onClose)
        }
    }
}

@Composable
private fun WhatsNewContent(versionName: String, onOpenReleases: () -> Unit, onClose: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars)) {
        SettingsHeader(stringResource(R.string.settings_whats_new), onClose)
        LazyColumn(Modifier.testTag("whats-new-list"), contentPadding = SettingsPagePadding) {
            item(key = "version") {
                Text(
                    text = stringResource(R.string.settings_about_version_value, BidiFormatter.getInstance().unicodeWrap(versionName)),
                    style = MaterialTheme.typography.labelLargeEmphasized,
                    color = scheme.onPrimaryContainer,
                    modifier = Modifier
                        .padding(vertical = GallerySpacing.sm)
                        .clip(CircleShape)
                        .background(scheme.primaryContainer)
                        .padding(horizontal = GallerySpacing.md, vertical = GallerySpacing.sm),
                )
            }
            item(key = "section") { SettingsSectionTitle(stringResource(R.string.settings_whats_new_section)) }
            itemsIndexed(CurrentChanges, key = { _, change -> change.title }) { index, change ->
                GalleryGroupedRow(
                    title = stringResource(change.title),
                    supporting = stringResource(change.body),
                    position = galleryGroupPosition(index, CurrentChanges.size),
                    modifier = Modifier.padding(top = if (index > 0) GalleryGroupRowGap else 0.dp),
                    leading = {
                        GalleryShapeIcon(
                            icon = change.icon,
                            shape = ChangeShapes[index % ChangeShapes.size],
                            container = scheme.secondaryContainer,
                            content = scheme.onSecondaryContainer,
                            size = 44.dp,
                        )
                    },
                )
            }
            item(key = "releases") {
                Column(Modifier.padding(top = GallerySpacing.lg), horizontalAlignment = Alignment.Start,
                    verticalArrangement = Arrangement.spacedBy(GallerySpacing.sm)) {
                    FilledTonalButton(onClick = onOpenReleases, shapes = ButtonDefaults.shapes()) {
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null)
                        Text(stringResource(R.string.settings_whats_new_releases), Modifier.padding(start = GallerySpacing.sm))
                    }
                }
            }
        }
    }
}
