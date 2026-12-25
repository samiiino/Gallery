package com.samiiino.gallery.feature.viewer

import android.os.Bundle
import com.samiiino.gallery.domain.media.AlbumId
import com.samiiino.gallery.domain.media.FolderId
import com.samiiino.gallery.domain.media.MEDIA_COLLECTION_DESCRIPTOR_VERSION
import com.samiiino.gallery.domain.media.MediaCollection
import com.samiiino.gallery.domain.media.MediaCollectionMembership
import com.samiiino.gallery.domain.media.MediaCollectionSurface
import com.samiiino.gallery.domain.media.MediaKeyCodec
import com.samiiino.gallery.domain.media.MediaSortField
import com.samiiino.gallery.domain.media.MediaTile
import com.samiiino.gallery.domain.media.MediaViewingRequest
import com.samiiino.gallery.domain.media.PinOrigin
import com.samiiino.gallery.domain.media.identity
import com.samiiino.gallery.domain.media.pinnedMembership
import com.samiiino.gallery.domain.media.TimelineDirection
import com.samiiino.gallery.domain.media.TrashSortField
import com.samiiino.gallery.domain.media.toTrashPosition

fun MediaViewingRequest.toViewerBundle(): Bundle = Bundle().apply {
    putInt("version", MEDIA_COLLECTION_DESCRIPTOR_VERSION)
    putString("membership", collection.membership.surface.name)
    when (val membership = collection.membership) {
        MediaCollectionMembership.Timeline, MediaCollectionMembership.Locked, MediaCollectionMembership.Favorites -> Unit
        is MediaCollectionMembership.Hidden -> membership.album?.let {
            putString("identity.volume", it.volumeName)
            putString("identity.path", it.relativePath)
        }
        is MediaCollectionMembership.Trash -> {
            putString("trash.query", membership.query)
            putString("trash.order", membership.order.name)
        }
        is MediaCollectionMembership.Search -> putString("search.query", membership.query)
        is MediaCollectionMembership.Album -> {
            putString("identity.volume", membership.album.volumeName)
            putString("identity.path", membership.album.relativePath)
        }
        is MediaCollectionMembership.Folder -> {
            putString("identity.volume", membership.folder.volumeName)
            putString("identity.path", membership.folder.relativePath)
        }
        is MediaCollectionMembership.Pinned -> {
            membership.scope.identity.let { (volume, path) ->
                putString("identity.volume", volume)
                putString("identity.path", path)
            }
            putString("pin.origin", membership.origin.name)
        }
    }
    putString("direction", collection.direction.name)
    putString("field", collection.field.name)
    putByteArray("key", MediaKeyCodec().encode(item.key))
    putString("name", item.displayName)
    putString("mime", item.mimeType)
    putInt("width", item.width)
    putInt("height", item.height)
    putLong("duration", item.durationMillis)
    putLong("instant", item.timelineInstant)
    putLong("added", item.dateAdded)
    putLong("generation", item.generationModified)
    putLong("store.generation", item.storeGeneration)
    putLong("size", item.size)
    putString("read.context", item.readContext.name)
    item.trashPosition?.trashedAtMillis?.let { putLong("trash.at", it) }
    item.trashPosition?.expiresAtSeconds?.let { putLong("trash.expires", it) }
}

fun Bundle.viewerRequest(): MediaViewingRequest? {
    if (REQUIRED_INT_FIELDS.any { !containsKey(it) || rawValue(it) !is Int }) return null
    if (REQUIRED_LONG_FIELDS.any { !containsKey(it) || rawValue(it) !is Long }) return null
    val membership = when (getInt("version")) {
        1 -> legacyMembership() ?: return null
        2, 3, 4, 5, 6, 7, MEDIA_COLLECTION_DESCRIPTOR_VERSION -> membership() ?: return null
        else -> return null
    }
    val direction = TimelineDirection.entries.firstOrNull { it.name == getString("direction") } ?: return null
    val field = if (getInt("version") < SORT_FIELD_VERSION) MediaSortField.DATE_TAKEN
        else MediaSortField.entries.firstOrNull { it.name == getString("field") } ?: return null
    val key = getByteArray("key")?.let { MediaKeyCodec().decode(it).getOrNull() } ?: return null
    val name = getString("name") ?: return null
    val mime = getString("mime") ?: return null
    if (getInt("width") < 0 || getInt("height") < 0) return null
    if (listOf("duration", "instant", "added", "generation", "size").any { getLong(it) < 0 }) return null
    val trash = membership is MediaCollectionMembership.Trash
    val trashDate = if (containsKey("trash.at")) {
        if (rawValue("trash.at") !is Long || getLong("trash.at") < 0) return null
        getLong("trash.at")
    } else null
    val expires = if (containsKey("trash.expires")) {
        if (rawValue("trash.expires") !is Long) return null
        getLong("trash.expires")
    } else null
    val tile = MediaTile(key, name, mime, getInt("width"), getInt("height"), getLong("duration"), getLong("instant"),
        getLong("added"), getLong("generation"), getLong("size"),
        if (trash) com.samiiino.gallery.domain.media.MediaReadContext.TRASH else com.samiiino.gallery.domain.media.MediaReadContext.ACTIVE,
        storeGeneration = if (rawValue("store.generation") is Long) getLong("store.generation") else getLong("generation"))
    return MediaViewingRequest(MediaCollection(membership, direction, field),
        if (trash) tile.copy(trashPosition = tile.toTrashPosition(trashDate, expires)) else tile)
}

private fun Bundle.membership(): MediaCollectionMembership? = when (getString("membership")) {
    MediaCollectionSurface.TRASH.name -> if (getInt("version") >= TRASH_DESCRIPTOR_VERSION) {
        val order = getString("trash.order")?.let { value -> TrashSortField.entries.firstOrNull { it.name == value } }
        if (order == null && getInt("version") >= TRASH_ORDER_REQUIRED_VERSION) null
        else MediaCollectionMembership.Trash(getString("trash.query") ?: "", order ?: TrashSortField.DATE_DELETED)
    } else null
    MediaCollectionSurface.TIMELINE.name -> if (getString("identity.volume") == null &&
        getString("identity.path") == null) MediaCollectionMembership.Timeline else null
    MediaCollectionSurface.ALBUM.name -> identity()?.let { (volume, path) ->
        MediaCollectionMembership.Album(AlbumId(volume, path))
    }
    MediaCollectionSurface.FOLDER.name -> identity()?.let { (volume, path) ->
        MediaCollectionMembership.Folder(FolderId(volume, path))
    }
    MediaCollectionSurface.HIDDEN.name -> if (getString("identity.volume") == null && getString("identity.path") == null)
        MediaCollectionMembership.Hidden() else identity()?.let { (volume, path) -> MediaCollectionMembership.Hidden(AlbumId(volume, path)) }
    MediaCollectionSurface.LOCKED.name -> MediaCollectionMembership.Locked
    MediaCollectionSurface.SEARCH.name -> if (getInt("version") >= SEARCH_DESCRIPTOR_VERSION && getString("identity.volume") == null &&
        getString("identity.path") == null) getString("search.query")?.let { MediaCollectionMembership.Search(it) } else null
    MediaCollectionSurface.PINNED.name -> if (getInt("version") >= PINNED_DESCRIPTOR_VERSION) {
        val origin = getString("pin.origin")?.let { value ->
            PinOrigin.entries.firstOrNull { it.name == value } ?: return null
        } ?: PinOrigin.ALBUM
        pinnedMembership(getString("identity.volume"), getString("identity.path"))?.copy(origin = origin)
    } else null
    MediaCollectionSurface.FAVORITES.name -> MediaCollectionMembership.Favorites.takeIf {
        getInt("version") >= FAVORITES_DESCRIPTOR_VERSION && getString("identity.volume") == null && getString("identity.path") == null
    }
    else -> null
}

private fun Bundle.legacyMembership(): MediaCollectionMembership? {
    val surface = MediaCollectionSurface.entries.firstOrNull { it.name == getString("surface") } ?: return null
    val volume = getString("directory.volume")
    val path = getString("directory.path")
    return when (surface) {
        MediaCollectionSurface.TRASH, MediaCollectionSurface.HIDDEN, MediaCollectionSurface.SEARCH,
        MediaCollectionSurface.LOCKED, MediaCollectionSurface.PINNED, MediaCollectionSurface.FAVORITES -> null
        MediaCollectionSurface.TIMELINE -> if (volume == null && path == null) MediaCollectionMembership.Timeline else null
        MediaCollectionSurface.ALBUM -> legacyIdentity(volume, path)?.let { (validVolume, validPath) ->
            MediaCollectionMembership.Album(AlbumId(validVolume, validPath))
        }
        MediaCollectionSurface.FOLDER -> legacyIdentity(volume, path)?.let { (validVolume, validPath) ->
            MediaCollectionMembership.Folder(FolderId(validVolume, validPath))
        }
    }
}

private fun Bundle.identity(): Pair<String, String>? = legacyIdentity(
    getString("identity.volume"),
    getString("identity.path"),
)

private fun legacyIdentity(volume: String?, path: String?): Pair<String, String>? =
    if (volume.isNullOrBlank() || path == null) null else volume to path

@Suppress("DEPRECATION")
private fun Bundle.rawValue(key: String): Any? = get(key)

private val REQUIRED_INT_FIELDS = arrayOf(
    "width",
    "height",
)

private val REQUIRED_LONG_FIELDS = arrayOf(
    "duration",
    "instant",
    "added",
    "generation",
    "size",
)

private const val TRASH_DESCRIPTOR_VERSION = 3
private const val SORT_FIELD_VERSION = 4
private const val TRASH_ORDER_REQUIRED_VERSION = 6
private const val SEARCH_DESCRIPTOR_VERSION = 6
private const val PINNED_DESCRIPTOR_VERSION = 7
private const val FAVORITES_DESCRIPTOR_VERSION = 8
