package com.samiiino.gallery.integration

import com.samiiino.gallery.domain.media.AlbumId
import com.samiiino.gallery.domain.navigation.RootDestination
import com.samiiino.gallery.navigation.AlbumKey
import com.samiiino.gallery.navigation.AppNavKey
import com.samiiino.gallery.navigation.RootKey

internal fun albumStack(shown: List<AppNavKey>, album: AlbumId): List<AppNavKey> = when {
    shown.lastOrNull() == AlbumKey(album) -> shown
    runCatching { NavigationRequest(shown + AlbumKey(album)) }.isSuccess -> shown + AlbumKey(album)
    else -> listOf(RootKey(RootDestination.ALBUMS), AlbumKey(album))
}

internal fun NavigationTransitionOwner.openAlbum(album: AlbumId) {
    val shown = state.shown
    val stack = albumStack(shown, album)
    if (stack == shown + AlbumKey(album)) push(AlbumKey(album)) else replace(stack)
}
