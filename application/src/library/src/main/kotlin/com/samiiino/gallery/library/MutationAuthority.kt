package com.samiiino.gallery.library

import androidx.room.withTransaction
import arrow.core.Either
import com.samiiino.gallery.domain.media.MediaAccessScope
import com.samiiino.gallery.domain.media.MediaGrant
import com.samiiino.gallery.domain.media.MediaKey
import com.samiiino.gallery.domain.media.MediaReadContext
import com.samiiino.gallery.domain.media.MediaKind
import com.samiiino.gallery.domain.media.MediaTile
import com.samiiino.gallery.library.db.ExactCommit
import com.samiiino.gallery.library.db.LibraryDatabase
import com.samiiino.gallery.library.db.MutationItemEntity
import com.samiiino.gallery.library.db.advanceExactCommits
import com.samiiino.gallery.library.db.applyExactCommits
import javax.inject.Inject
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

internal const val MUTATION_VERIFY_CHUNK = 200
private const val MUTATION_PARALLELISM = 8

/** Permanent delete works from the library as well as from the trash. */
private fun MutationAction.accepts(trashed: Boolean): Boolean = when (this) {
    MutationAction.TRASH -> !trashed
    MutationAction.RESTORE -> trashed
    MutationAction.PERMANENT_DELETE -> true
}

internal class MutationAuthority @Inject constructor(
    private val database: LibraryDatabase,
    private val permissions: MediaPermissionGateway,
    private val mounts: MountedVolumeGateway,
    private val mediaStore: MediaStoreGateway,
    private val gates: VolumeGateRegistry,
) {
    suspend fun source(action: MutationAction, key: MediaKey): Either<MutationSourceFailure, MutationSource> =
        sources(action, listOf(key)).single()

    /**
     * Validates many keys at once, in order. Each chunk of one volume takes the gate and reads the
     * fences once, then queries the items side by side, so large selections don't cost several
     * provider round trips per item.
     */
    suspend fun sources(
        action: MutationAction,
        keys: List<MediaKey>,
    ): List<Either<MutationSourceFailure, MutationSource>> {
        val results = arrayOfNulls<Either<MutationSourceFailure, MutationSource>>(keys.size)
        keys.withIndex().groupBy { it.value.volumeName }.forEach { (volume, grouped) ->
            grouped.chunked(MUTATION_VERIFY_CHUNK).forEach { chunk ->
                val checked = gates.withVolume(volume) { sourceChunk(action, volume, chunk.map { it.value }) }
                chunk.forEachIndexed { offset, entry -> results[entry.index] = checked[offset] }
            }
        }
        return results.map { requireNotNull(it) }
    }

    private suspend fun sourceChunk(
        action: MutationAction,
        volume: String,
        keys: List<MediaKey>,
    ): List<Either<MutationSourceFailure, MutationSource>> {
        fun all(reason: MutationReason) = keys.map { rejected(reason) }
        val scope = permissions.currentScope()
        val projection = database.libraryDao().readPublishedProjection()
            ?: return all(MutationReason.PROVIDER_UNAVAILABLE)
        if (scope != projection.scope) return all(MutationReason.PERMISSION_LOST)
        if (volume !in mounts.currentSpecificVolumes()) return all(MutationReason.VOLUME_UNAVAILABLE)
        val checkpoint = projection.checkpoints.firstOrNull { it.volumeName == volume }
            ?: return all(MutationReason.PROVIDER_UNAVAILABLE)
        if (!checkpoint.isTimelineReady(projection.accessEpoch)) return all(MutationReason.PROVIDER_UNAVAILABLE)
        val before = mediaStore.currentFence(setOf(volume)).getOrNull()?.volumes?.get(volume)
            ?: return all(MutationReason.PROVIDER_UNAVAILABLE)
        if (before.opaqueVersion != checkpoint.opaqueVersion) return all(MutationReason.SOURCE_CHANGED)
        val rows = concurrently(keys) { key -> if (scope.allows(key.kind)) mediaStore.queryExact(key) else null }
        val after = mediaStore.currentFence(setOf(volume)).getOrNull()?.volumes?.get(volume)
            ?: return all(MutationReason.PROVIDER_UNAVAILABLE)
        if (after.opaqueVersion != checkpoint.opaqueVersion || after.generation < before.generation) {
            return all(MutationReason.SOURCE_CHANGED)
        }
        if (permissions.currentScope() != scope ||
            volume !in mounts.currentSpecificVolumes() ||
            database.libraryDao().accessState()?.accessEpoch != projection.accessEpoch
        ) return all(MutationReason.SOURCE_CHANGED)
        return keys.mapIndexed { index, key ->
            val exact = rows[index]
            when {
                exact == null -> rejected(MutationReason.PERMISSION_LOST)
                exact is Either.Left -> rejected(exact.value.reason())
                else -> {
                    val row = (exact as Either.Right).value
                    when {
                        row == null -> rejected(MutationReason.ITEM_MISSING)
                        !row.matches(key) || row.isPending || !action.accepts(row.isTrashed) ->
                            rejected(MutationReason.SOURCE_CHANGED)
                        else -> Either.Right(MutationSource(key, row, after.opaqueVersion, projection.accessEpoch,
                            scope.images.name, scope.videos.name))
                    }
                }
            }
        }
    }

    private suspend fun <T, R> concurrently(items: List<T>, block: suspend (T) -> R): List<R> = coroutineScope {
        val permits = Semaphore(MUTATION_PARALLELISM)
        items.map { async { permits.withPermit { block(it) } } }.awaitAll()
    }

    private fun rejected(reason: MutationReason): Either.Left<MutationSourceFailure> = Either.Left(MutationSourceFailure(
        if (reason == MutationReason.SOURCE_CHANGED || reason == MutationReason.ITEM_MISSING) MutationFailure.SOURCE_CHANGED
        else MutationFailure.UNAVAILABLE, reason,
    ))

    suspend fun verify(
        action: MutationAction,
        items: List<MutationItemEntity>,
        knownTime: Long?,
        finish: (MutationItemEntity) -> MutationItemEntity = { it },
    ): List<MutationItemEntity> {
        if (items.isEmpty()) return emptyList()
        val verified = arrayOfNulls<MutationItemEntity>(items.size)
        items.withIndex().groupBy { it.value.volumeName }.values.forEach { grouped ->
            grouped.chunked(MUTATION_VERIFY_CHUNK).forEach { chunk ->
                val results = verifyChunk(action, chunk.map { it.value }, knownTime, finish)
                chunk.forEachIndexed { offset, entry -> verified[entry.index] = results[offset] }
            }
        }
        return verified.map { requireNotNull(it) }
    }

    private suspend fun verifyChunk(
        action: MutationAction,
        items: List<MutationItemEntity>,
        knownTime: Long?,
        finish: (MutationItemEntity) -> MutationItemEntity,
    ): List<MutationItemEntity> = gates.withVolume(items.first().volumeName) {
        val prepared = concurrently(items) { prepareVerify(action, it, knownTime) }
        val commits = prepared.mapNotNull { it.commit }
        database.withTransaction {
            val outcomes = database.libraryDao().applyExactCommits(commits)
            var nextOutcome = 0
            val results = prepared.map { preparedItem ->
                val commit = preparedItem.commit
                val item = if (commit == null) preparedItem.item else {
                    val outcome = outcomes[nextOutcome++]
                    if (outcome.applied) preparedItem.item else preparedItem.item.unresolved(MutationReason.PROVIDER_UNAVAILABLE)
                }
                finish(item)
            }
            database.libraryDao().advanceExactCommits(outcomes)
            database.mutationDao().updateItems(results)
            results
        }
    }

    private suspend fun prepareVerify(
        action: MutationAction,
        item: MutationItemEntity,
        knownTime: Long?,
    ): PreparedVerification {
        val key = item.key()
        val scope = permissions.currentScope()
        if (item.volumeName !in mounts.currentSpecificVolumes()) {
            return PreparedVerification(item.unresolved(MutationReason.VOLUME_UNAVAILABLE))
        }
        if (!scope.allows(key.kind)) return PreparedVerification(item.unresolved(MutationReason.PERMISSION_LOST))
        val projection = database.libraryDao().readPublishedProjection()
            ?: return PreparedVerification(item.unresolved(MutationReason.PROVIDER_UNAVAILABLE))
        if (projection.scope != scope) return PreparedVerification(item.unresolved(MutationReason.PERMISSION_LOST))
        val result = readStable(key, item.expectedVersion)
        if (result is Either.Left) return PreparedVerification(
            if (result.value == MutationReason.SOURCE_CHANGED) item.replaced() else item.unresolved(result.value))
        val read = (result as Either.Right).value
        val row = read.row
        if (permissions.currentScope() != scope || item.volumeName !in mounts.currentSpecificVolumes()) {
            return PreparedVerification(item.unresolved(MutationReason.PROVIDER_UNAVAILABLE))
        }
        val outcome = classifyMutation(action, item, row, scope)
        val checkpoint = projection.checkpoints.firstOrNull { it.volumeName == item.volumeName }
            ?: return PreparedVerification(item.unresolved(MutationReason.PROVIDER_UNAVAILABLE))
        if (outcome.status == MutationItemStatus.UNRESOLVED.name) return PreparedVerification(outcome)
        return PreparedVerification(outcome, ExactCommit(
            expectedEpoch = projection.accessEpoch,
            expectedScope = scope,
            expectedFence = checkpoint.copy(durableGeneration = read.fence.generation),
            item = row?.takeUnless { it.isPending || it.isTrashed }?.toMediaItem(projection.accessEpoch),
            keyKind = key.kind,
            keyId = key.mediaStoreId,
            trashItem = row?.takeIf { it.isTrashed && !it.isPending }
                ?.toTrashItem(projection.accessEpoch, knownTime.takeIf { outcome.status == MutationItemStatus.CHANGED.name }),
            fileDated = row?.fileDated == true,
        ))
    }

    private data class PreparedVerification(val item: MutationItemEntity, val commit: ExactCommit? = null)

    private suspend fun readStable(key: MediaKey, version: String): Either<MutationReason, StableMutationRead> {
        val before = mediaStore.currentFence(setOf(key.volumeName)).getOrNull()?.volumes?.get(key.volumeName)
            ?: return Either.Left(MutationReason.PROVIDER_UNAVAILABLE)
        if (before.opaqueVersion != version) return Either.Left(MutationReason.SOURCE_CHANGED)
        val exact = mediaStore.queryExact(key)
        if (exact is Either.Left) return Either.Left(exact.value.reason())
        val after = mediaStore.currentFence(setOf(key.volumeName)).getOrNull()?.volumes?.get(key.volumeName)
            ?: return Either.Left(MutationReason.PROVIDER_UNAVAILABLE)
        if (after.opaqueVersion != version || after.generation < before.generation) {
            return Either.Left(MutationReason.SOURCE_CHANGED)
        }
        return Either.Right(StableMutationRead((exact as Either.Right).value, after))
    }

    private data class StableMutationRead(val row: StagedMedia?, val fence: VolumeFence)

    private fun MediaStoreFailure.reason(): MutationReason = when (this) {
        is MediaStoreFailure.PermissionDenied -> MutationReason.PERMISSION_LOST
        is MediaStoreFailure.StaleSnapshot -> MutationReason.SOURCE_CHANGED
        else -> MutationReason.PROVIDER_UNAVAILABLE
    }
}

internal fun classifyMutation(
    action: MutationAction,
    item: MutationItemEntity,
    row: StagedMedia?,
    scope: MediaAccessScope,
): MutationItemEntity {
    if (row == null) {
        val full = when (MediaKind.valueOf(item.kind)) { MediaKind.IMAGE -> scope.images; MediaKind.VIDEO -> scope.videos } == MediaGrant.FULL
        return if (action == MutationAction.PERMANENT_DELETE && full) {
            item.copy(status = MutationItemStatus.CHANGED.name, reason = MutationReason.NONE.name)
        } else if (!full) item.unresolved(MutationReason.PERMISSION_LOST)
        else item.copy(status = MutationItemStatus.UNCHANGED.name, reason = MutationReason.ITEM_MISSING.name)
    }
    if (!row.matches(item.key()) || row.dateAdded != item.expectedDateAdded ||
        (item.expectedGenerationAdded != null && row.generationAdded != item.expectedGenerationAdded)
    ) return item.replaced()
    val changed = !row.isPending && when (action) {
        MutationAction.TRASH -> row.isTrashed
        MutationAction.RESTORE -> !row.isTrashed
        MutationAction.PERMANENT_DELETE -> false
    }
    return item.copy(
        status = if (changed) MutationItemStatus.CHANGED.name else MutationItemStatus.UNCHANGED.name,
        reason = if (changed) MutationReason.NONE.name else MutationReason.PROVIDER_DISAGREED.name,
    )
}

internal fun MutationItemEntity.key(): MediaKey =
    checkNotNull(MediaKey.create(volumeName, MediaKind.valueOf(kind), mediaStoreId).getOrNull())
internal fun MutationItemEntity.unresolved(reason: MutationReason) =
    copy(status = MutationItemStatus.UNRESOLVED.name, reason = reason.name)
internal fun MutationItemEntity.replaced() =
    copy(status = MutationItemStatus.UNCHANGED.name, reason = MutationReason.SOURCE_CHANGED.name)
internal fun MutationItemEntity.result() = MutationItemResult(key(), displayName,
    MutationItemStatus.valueOf(status), MutationReason.valueOf(reason))
internal fun StagedMedia.matches(key: MediaKey): Boolean = volumeName == key.volumeName && kind == key.kind && mediaStoreId == key.mediaStoreId
internal fun MutationSource.tile() = MediaTile(key, row.displayName, row.mimeType, row.width, row.height,
    row.durationMillis, row.timelineInstant, row.dateAdded, row.generationModified, row.size,
    readContext = if (row.isTrashed) MediaReadContext.TRASH else MediaReadContext.ACTIVE)
internal fun MutationItemEntity.matches(source: MutationSource): Boolean =
    source.key == key() && source.version == expectedVersion && source.accessEpoch == expectedEpoch &&
        source.imageGrant == imageGrant && source.videoGrant == videoGrant &&
        source.row.generationAdded == expectedGenerationAdded &&
        source.row.isTrashed == expectedTrashed && source.row.dateAdded == expectedDateAdded &&
        source.row.relativePath == relativePath

internal fun MutationSource.sameIdentity(source: MutationSource): Boolean =
    source.key == key && source.version == version && source.accessEpoch == accessEpoch &&
        source.imageGrant == imageGrant && source.videoGrant == videoGrant &&
        source.row.generationAdded == row.generationAdded && source.row.dateAdded == row.dateAdded &&
        source.row.relativePath == row.relativePath && source.row.isTrashed == row.isTrashed
