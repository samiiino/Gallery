package com.samiiino.gallery.library

import android.database.sqlite.SQLiteException
import androidx.room.withTransaction
import arrow.core.Either
import arrow.core.left
import arrow.core.right
import com.samiiino.gallery.diagnostics.DiagnosticComponent
import com.samiiino.gallery.diagnostics.DiagnosticEvent
import com.samiiino.gallery.diagnostics.DiagnosticExternalFailureCode
import com.samiiino.gallery.diagnostics.DiagnosticSeverity
import com.samiiino.gallery.diagnostics.DiagnosticSink
import com.samiiino.gallery.domain.diagnostics.DiagnosticId
import com.samiiino.gallery.domain.media.MediaKey
import com.samiiino.gallery.domain.memories.MemoryCohort
import com.samiiino.gallery.library.db.LibraryDatabase
import com.samiiino.gallery.library.db.MemoryProgressEntity
import com.samiiino.gallery.library.db.MemorySeenItemEntity
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

interface MemoryProgressStore {
    suspend fun saveResume(cohort: MemoryCohort, today: LocalDate, key: MediaKey, positionMillis: Long): Either<TimelineReaderFailure, Unit>
    suspend fun markSeen(cohort: MemoryCohort, today: LocalDate, keys: Collection<MediaKey>): Either<TimelineReaderFailure, Unit>
    suspend fun markCompleted(cohort: MemoryCohort, today: LocalDate): Either<TimelineReaderFailure, Unit>
    suspend fun clearResume(cohort: MemoryCohort): Either<TimelineReaderFailure, Unit>
    suspend fun purgeObsolete(today: LocalDate): Either<TimelineReaderFailure, Unit>
}

@Singleton
class RoomMemoryProgressStore @Inject constructor(
    private val database: LibraryDatabase,
    private val diagnostics: DiagnosticSink,
) : MemoryProgressStore {
    private val dao get() = database.memoryDao()

    override suspend fun saveResume(cohort: MemoryCohort, today: LocalDate, key: MediaKey, positionMillis: Long) = write {
        val completed = currentState(cohort, today)?.completed ?: false
        dao.write(MemoryProgressEntity(cohort.id, today.toEpochDay(), cohort.timeZoneId, key.volumeName, key.kind, key.mediaStoreId,
            positionMillis.coerceAtLeast(0L), completed))
    }

    override suspend fun markSeen(cohort: MemoryCohort, today: LocalDate, keys: Collection<MediaKey>) = write {
        if (currentState(cohort, today) == null) dao.write(MemoryProgressEntity(cohort.id, today.toEpochDay(), cohort.timeZoneId))
        dao.insertSeen(keys.map { MemorySeenItemEntity(cohort.id, it.volumeName, it.kind, it.mediaStoreId) })
    }

    override suspend fun markCompleted(cohort: MemoryCohort, today: LocalDate) = write {
        currentState(cohort, today)
        dao.write(MemoryProgressEntity(cohort.id, today.toEpochDay(), cohort.timeZoneId, completed = true))
    }

    override suspend fun clearResume(cohort: MemoryCohort) = write { dao.clearResume(cohort.id) }

    override suspend fun purgeObsolete(today: LocalDate) = write {
        dao.deleteObsoleteProgress(today.toEpochDay())
        dao.deleteSeenWithoutProgress()
    }

    private suspend fun currentState(cohort: MemoryCohort, today: LocalDate): MemoryProgressEntity? {
        val stored = dao.progressOf(cohort.id) ?: return null
        if (stored.localEpochDay == today.toEpochDay()) return stored
        dao.deleteSeen(cohort.id)
        return null
    }

    private suspend fun write(block: suspend () -> Unit): Either<TimelineReaderFailure, Unit> = try {
        database.withTransaction { block() }
        Unit.right()
    } catch (failure: SQLiteException) {
        val typed = failure.toTimelineReaderFailure() ?: throw failure
        val code = if (typed == TimelineReaderFailure.DATABASE_FULL) DiagnosticExternalFailureCode.QUOTA_EXCEEDED
            else DiagnosticExternalFailureCode.WRITE_FAILED
        diagnostics.record(DiagnosticEvent.ExternalFailure(DiagnosticComponent.DATABASE, code, DiagnosticSeverity.WARNING,
            DiagnosticId.create(UUID.randomUUID().toString()).getOrNull()!!))
        typed.left()
    }
}
