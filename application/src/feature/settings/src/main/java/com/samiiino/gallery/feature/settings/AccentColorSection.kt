package com.samiiino.gallery.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.samiiino.gallery.design.GalleryGroupPosition
import com.samiiino.gallery.design.shape

/** Picks any accent colour with a hue slider and a vividness slider. */
@Composable
internal fun AccentColorSection(
    title: String,
    summary: String,
    selected: Int,
    enabled: Boolean,
    onSelect: (Int) -> Unit,
    position: GalleryGroupPosition,
    modifier: Modifier = Modifier,
) {
    val stored = remember(selected) {
        FloatArray(3).also { if (selected != 0) android.graphics.Color.colorToHSV(selected, it) }
    }
    var hue by remember(selected) { mutableFloatStateOf(if (selected == 0) 265f else stored[0]) }
    var vivid by remember(selected) { mutableFloatStateOf(if (selected == 0) 0.75f else stored[1]) }
    fun argb() = android.graphics.Color.HSVToColor(floatArrayOf(hue, vivid, 0.9f))
    val hueLabel = stringResource(R.string.settings_accent_hue)
    val vividLabel = stringResource(R.string.settings_accent_vivid)
    Surface(modifier = modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceContainer,
        shape = position.shape()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    Text(summary, style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Box(Modifier.size(40.dp).clip(CircleShape).background(Color(argb())))
            }
            Text(hueLabel, style = MaterialTheme.typography.labelLarge)
            Box(Modifier.fillMaxWidth().height(12.dp).clip(CircleShape).background(Brush.horizontalGradient(
                List(7) { Color(android.graphics.Color.HSVToColor(floatArrayOf(it * 60f, 0.8f, 0.9f))) })))
            Slider(value = hue, onValueChange = { hue = it }, onValueChangeFinished = { onSelect(argb()) },
                valueRange = 0f..359f, enabled = enabled, modifier = Modifier.semantics { contentDescription = hueLabel })
            Text(vividLabel, style = MaterialTheme.typography.labelLarge)
            Slider(value = vivid, onValueChange = { vivid = it }, onValueChangeFinished = { onSelect(argb()) },
                valueRange = 0f..1f, enabled = enabled, modifier = Modifier.semantics { contentDescription = vividLabel })
            if (selected != 0) {
                TextButton(onClick = { onSelect(0) }, enabled = enabled) {
                    Text(stringResource(R.string.settings_accent_off))
                }
            }
        }
    }
}
