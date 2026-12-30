package com.samiiino.gallery.feature.settings

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.samiiino.gallery.design.GalleryGroupPosition
import com.samiiino.gallery.design.shape

/** Launcher icons. Each is an activity-alias in the app manifest; exactly one is enabled. */
private enum class LauncherIcon(val alias: String, val label: Int) {
    STACK("LauncherStack", R.string.settings_icon_stack),
    LIGHT("LauncherLight", R.string.settings_icon_light),
    TILES("LauncherTiles", R.string.settings_icon_tiles),
    FRAME("LauncherFrame", R.string.settings_icon_frame),
    PEAKS("LauncherPeaks", R.string.settings_icon_peaks),
}

private fun LauncherIcon.component(context: Context) =
    ComponentName(context.packageName, "com.samiiino.gallery.$alias")

private fun current(context: Context): LauncherIcon = LauncherIcon.entries.firstOrNull {
    context.packageManager.getComponentEnabledSetting(it.component(context)) ==
        PackageManager.COMPONENT_ENABLED_STATE_ENABLED
} ?: LauncherIcon.STACK

private fun choose(context: Context, chosen: LauncherIcon) {
    // The new one is switched on first so the launcher never sees the app without an icon.
    (listOf(chosen) + LauncherIcon.entries.filter { it != chosen }).forEach {
        context.packageManager.setComponentEnabledSetting(
            it.component(context),
            if (it == chosen) PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP,
        )
    }
}

private fun preview(context: Context, icon: LauncherIcon) = try {
    val drawable = context.packageManager
        .getActivityInfo(icon.component(context), PackageManager.MATCH_DISABLED_COMPONENTS)
        .loadIcon(context.packageManager)
    Bitmap.createBitmap(144, 144, Bitmap.Config.ARGB_8888).also {
        drawable.setBounds(0, 0, 144, 144)
        drawable.draw(Canvas(it))
    }.asImageBitmap()
} catch (_: PackageManager.NameNotFoundException) {
    null
}

@Composable
internal fun AppIconSection(
    title: String,
    summary: String,
    enabled: Boolean,
    position: GalleryGroupPosition,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var selected by remember { mutableStateOf(current(context)) }
    val previews = remember { LauncherIcon.entries.associateWith { preview(context, it) } }
    Surface(modifier = modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceContainer,
        shape = position.shape()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(summary, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.horizontalScroll(rememberScrollState()).selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LauncherIcon.entries.forEach { icon ->
                    val chosen = icon == selected
                    Column(
                        Modifier.clip(RoundedCornerShape(16.dp))
                            .selectable(selected = chosen, enabled = enabled, role = Role.RadioButton) {
                                if (!chosen) {
                                    choose(context, icon)
                                    selected = icon
                                }
                            }
                            .border(2.dp, if (chosen) MaterialTheme.colorScheme.primary else Color.Transparent,
                                RoundedCornerShape(16.dp))
                            .padding(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        previews[icon]?.let { Image(it, null, Modifier.size(52.dp)) }
                        Text(stringResource(icon.label), style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}
