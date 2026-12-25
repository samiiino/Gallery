package com.samiiino.gallery

import android.app.Application
import com.samiiino.gallery.diagnostics.DiagnosticCapability
import com.samiiino.gallery.di.ApplicationScope
import dagger.hilt.android.HiltAndroidApp
import com.samiiino.gallery.library.LibraryCoordinator
import com.samiiino.gallery.library.MediaPermissionGateway
import com.samiiino.gallery.media.PreviewCacheController
import com.samiiino.gallery.media.edit.sweepEditStaging
import javax.inject.Inject

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
@HiltAndroidApp
class GalleryApplication : Application() {
    @Inject
    lateinit var diagnostics: DiagnosticCapability

    @Inject
    lateinit var libraryCoordinator: LibraryCoordinator

    @Inject
    lateinit var mediaPermissions: MediaPermissionGateway

    @Inject
    @ApplicationScope
    lateinit var applicationScope: CoroutineScope

    @Inject
    lateinit var previewCacheController: PreviewCacheController

    @Inject lateinit var captureDates: com.samiiino.gallery.library.CaptureDateResolver
    @Inject lateinit var nameSortKeys: com.samiiino.gallery.library.NameSortKeyFill
    @Inject lateinit var libraryObservation: com.samiiino.gallery.library.LibraryObservation
    @Inject lateinit var mutations: com.samiiino.gallery.library.MutationCoordinator
    @Inject lateinit var transfers: com.samiiino.gallery.library.MediaTransferCoordinator
    @Inject lateinit var editCommits: com.samiiino.gallery.library.EditCommitCoordinator
    @Inject lateinit var editKeepAlive: com.samiiino.gallery.media.edit.EditKeepAlive
    @Inject lateinit var privateShare: com.samiiino.gallery.media.privacy.PrivateShareExporter
    @Inject lateinit var appearance: AppAppearance
    @Inject lateinit var appLock: com.samiiino.gallery.integration.AppLock

    override fun onCreate() {
        super.onCreate()
        libraryObservation.start(applicationScope)
        libraryCoordinator.start(applicationScope)
        captureDates.start(applicationScope)
        nameSortKeys.start(applicationScope)
        mutations.start(applicationScope)
        transfers.start(applicationScope)
        editCommits.start(applicationScope)
        applicationScope.launch {
            var hold: AutoCloseable? = null
            editCommits.working().distinctUntilChanged().collect { working ->
                if (working && hold == null) hold = editKeepAlive.acquire()
                if (!working) {
                    hold?.close()
                    hold = null
                }
            }
        }
        applicationScope.launch { privateShare.cleanup() }
        applicationScope.launch(Dispatchers.IO) { sweepEditStaging(noBackupFilesDir) }
        appearance.start(applicationScope)
        registerActivityLifecycleCallbacks(appearance)
        appLock.start(applicationScope)
        registerActivityLifecycleCallbacks(appLock)
        registerActivityLifecycleCallbacks(TransferForeground(transfers))
        registerActivityLifecycleCallbacks(
            LibraryForegroundRefresh(mediaPermissions) { trigger ->
                libraryCoordinator.requestRefresh(trigger)
                if (trigger == com.samiiino.gallery.library.RefreshTrigger.RESUME) {
                    captureDates.applyNow()
                    applicationScope.launch { privateShare.cleanup() }
                }
            },
        )
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        previewCacheController.onTrimMemory(level)
    }

    @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
    override fun onLowMemory() {
        super.onLowMemory()
        previewCacheController.onTrimMemory(android.content.ComponentCallbacks2.TRIM_MEMORY_COMPLETE)
    }
}
