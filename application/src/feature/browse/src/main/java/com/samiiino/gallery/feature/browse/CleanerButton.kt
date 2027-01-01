package com.samiiino.gallery.feature.browse

import android.content.Intent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesomeMosaic
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.samiiino.gallery.design.GalleryTopAppBarVectorButton

/** Opens the organising tools and the storage cleaner, which live in the app module. */
@Composable
internal fun CleanerButton() {
    val context = LocalContext.current
    GalleryTopAppBarVectorButton(Icons.Rounded.AutoAwesomeMosaic, stringResource(R.string.browse_organise), onClick = {
        context.startActivity(Intent().setClassName(context.packageName, "com.samiiino.gallery.OrganiseActivity"))
    })
    GalleryTopAppBarVectorButton(Icons.Rounded.CleaningServices, stringResource(R.string.browse_cleaner), onClick = {
        context.startActivity(Intent().setClassName(context.packageName, "com.samiiino.gallery.CleanerActivity"))
    })
}
