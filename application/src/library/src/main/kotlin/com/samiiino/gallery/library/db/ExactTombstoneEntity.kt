package com.samiiino.gallery.library.db

import androidx.room.Entity
import com.samiiino.gallery.domain.media.MediaKind

@Entity(tableName = "exact_tombstone", primaryKeys = ["volumeName", "kind", "mediaStoreId"])
data class ExactTombstoneEntity(
    val volumeName: String,
    val kind: MediaKind,
    val mediaStoreId: Long,
    val generation: Long,
)
