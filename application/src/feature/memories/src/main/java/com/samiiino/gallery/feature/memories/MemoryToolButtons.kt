package com.samiiino.gallery.feature.memories

import android.content.Intent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.samiiino.gallery.design.GalleryTopAppBarVectorButton

/** The random photo and yearly recap screens, which live in the app module. */
@Composable
internal fun MemoryToolButtons() {
    val context = LocalContext.current
    fun open(screen: String) = context.startActivity(Intent().setClassName(context.packageName, "com.samiiino.gallery.$screen"))
    GalleryTopAppBarVectorButton(Icons.Rounded.MusicNote, stringResource(R.string.memories_music),
        onClick = { open("MusicActivity") })
    GalleryTopAppBarVectorButton(Icons.Rounded.Casino, stringResource(R.string.memories_random),
        onClick = { open("RandomPhotoActivity") })
    GalleryTopAppBarVectorButton(Icons.Rounded.Insights, stringResource(R.string.memories_year_stats),
        onClick = { open("YearActivity") })
}
