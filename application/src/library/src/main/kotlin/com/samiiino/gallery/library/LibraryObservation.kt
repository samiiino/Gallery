package com.samiiino.gallery.library

import com.samiiino.gallery.diagnostics.DiagnosticComponent
import com.samiiino.gallery.diagnostics.DiagnosticEvent
import com.samiiino.gallery.diagnostics.DiagnosticExternalFailureCode
import com.samiiino.gallery.diagnostics.DiagnosticSeverity
import com.samiiino.gallery.diagnostics.DiagnosticSink
import com.samiiino.gallery.domain.diagnostics.DiagnosticId
import com.samiiino.gallery.library.db.LibraryDatabase
import com.samiiino.gallery.library.db.keepScreenTablesObserved
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope

@Singleton
class LibraryObservation @Inject internal constructor(
    private val database: LibraryDatabase,
    private val diagnostics: DiagnosticSink,
) {
    private val started = AtomicBoolean(false)

    fun start(scope: CoroutineScope) {
        if (started.compareAndSet(false, true)) database.keepScreenTablesObserved(scope, diagnostics::recordStorageFailure)
    }
}

internal val IGNORED_DIAGNOSTICS = object : DiagnosticSink {
    override fun record(event: DiagnosticEvent) = Unit
}

internal fun DiagnosticSink.recordStorageFailure() = record(
    DiagnosticEvent.ExternalFailure(
        DiagnosticComponent.DATABASE, DiagnosticExternalFailureCode.STORAGE_UNAVAILABLE, DiagnosticSeverity.WARNING,
        checkNotNull(DiagnosticId.create(UUID.randomUUID().toString()).getOrNull()),
    ),
)
