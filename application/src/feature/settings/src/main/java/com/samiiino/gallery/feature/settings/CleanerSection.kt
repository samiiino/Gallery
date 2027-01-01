package com.samiiino.gallery.feature.settings

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.samiiino.gallery.design.GalleryGroupPosition
import com.samiiino.gallery.design.shape

@Composable
internal fun CleanerSection(title: String, summary: String, position: GalleryGroupPosition, modifier: Modifier = Modifier,
    screen: String = "com.samiiino.gallery.CleanerActivity", action: Int = R.string.settings_cleaner_open) {
    val context = LocalContext.current
    Surface(modifier = modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceContainer,
        shape = position.shape()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(summary, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            FilledTonalButton(onClick = {
                context.startActivity(Intent().setClassName(context.packageName, screen))
            }) { Text(stringResource(action)) }
        }
    }
}
