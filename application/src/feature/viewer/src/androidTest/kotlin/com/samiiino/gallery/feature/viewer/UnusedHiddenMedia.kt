package com.samiiino.gallery.feature.viewer

import com.samiiino.gallery.domain.media.AlbumId
import com.samiiino.gallery.domain.media.MediaKey
import com.samiiino.gallery.library.HiddenMedia

internal object UnusedHiddenMedia : HiddenMedia {
    override suspend fun hide(keys: Collection<MediaKey>): Int = error("Viewer test must not hide")
    override suspend fun unhide(keys: Collection<MediaKey>): Int = error("Viewer test must not unhide")
    override suspend fun hideAlbum(album: AlbumId): Int = error("Viewer test must not hide")
    override suspend fun unhideAlbum(album: AlbumId): Int = error("Viewer test must not unhide")
    override suspend fun prune(): Int = error("Viewer test must not prune")
    override fun observe() = error("Viewer test must not observe Hidden")
    override fun observeAlbum(album: AlbumId) = error("Viewer test must not observe Hidden")
}
