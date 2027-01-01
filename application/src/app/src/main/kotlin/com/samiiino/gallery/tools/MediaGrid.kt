package com.samiiino.gallery.tools

import android.content.Context
import android.content.Intent
import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.samiiino.gallery.OpenIntentActivity

internal fun Context.openItem(item: DeviceItem) {
    startActivity(Intent(Intent.ACTION_VIEW).setClass(this, OpenIntentActivity::class.java)
        .setDataAndType(item.uri, if (item.video) "video/*" else "image/*")
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
}

/** Thumbnails that open on a tap. Videos show their length. */
@Composable
internal fun MediaGrid(context: Context, items: List<DeviceItem>, modifier: Modifier = Modifier) {
    LazyVerticalGrid(GridCells.Adaptive(96.dp), modifier, horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)) {
        items(items, key = { it.uri.toString() }) { item ->
            Box(Modifier.aspectRatio(1f).clickable { context.openItem(item) }) {
                Thumbnail(item.uri, Modifier.matchParentSize())
                if (item.video) Text(DateUtils.formatElapsedTime(item.duration / 1000),
                    Modifier.align(Alignment.BottomEnd).background(Color.Black.copy(alpha = 0.6f)).padding(horizontal = 4.dp),
                    color = Color.White, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
