package com.samiiino.gallery.library

import com.samiiino.gallery.domain.media.MediaSortField
import com.samiiino.gallery.domain.media.TimelineDirection
import com.samiiino.gallery.library.db.MediaScope
import com.samiiino.gallery.library.db.OrderedMediaDao

internal class FolderMediaRows(
    private val dao: OrderedMediaDao,
    private val revision: Long,
    private val direction: TimelineDirection,
    private val field: MediaSortField,
) {
    fun of(volume: String, path: String) =
        OrderedMediaRows(dao, MediaScope(volume, path, folderRoot = path.isEmpty()), field, direction, revision)
}
