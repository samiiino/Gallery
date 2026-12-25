package com.samiiino.gallery.library

import androidx.room.withTransaction
import com.samiiino.gallery.library.db.LibraryDatabase
import javax.inject.Inject

internal class ReconciledPinCleanup @Inject constructor(private val database: LibraryDatabase) {
    suspend fun commit(volumes: Set<String>, write: suspend () -> Boolean): Boolean =
        database.withTransaction {
            write().also { committed ->
                if (committed) database.pinDao().deleteReconciledPins(false, volumes.toList())
            }
        }
}
