package com.samiiino.gallery.integration

import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.*
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.samiiino.gallery.domain.media.FolderId
import com.samiiino.gallery.feature.browse.MediaTransferViewModel
import com.samiiino.gallery.library.MediaTransfer
import com.samiiino.gallery.navigation.*

internal data class TransferIntegration(val model: MediaTransferViewModel, val operation: MediaTransfer?,
    val destination: FolderId?)

@Composable
internal fun rememberTransferIntegration(activity: AppCompatActivity, factory: ViewModelProvider.Factory,
    current: AppNavKey?): TransferIntegration {
    val model: MediaTransferViewModel = viewModel(viewModelStoreOwner = activity, factory = factory)
    val op by model.transfer.collectAsStateWithLifecycle()
    val destination = when (current) {
        is AlbumKey -> FolderId(current.album.volumeName, current.album.relativePath)
        is FolderKey -> current.folder
        else -> null
    }
    return TransferIntegration(model, op, destination)
}
