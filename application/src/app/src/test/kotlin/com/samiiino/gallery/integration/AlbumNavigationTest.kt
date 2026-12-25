package com.samiiino.gallery.integration

import com.samiiino.gallery.domain.media.AlbumId
import com.samiiino.gallery.domain.navigation.RootDestination
import com.samiiino.gallery.navigation.AlbumKey
import com.samiiino.gallery.navigation.FavoritesKey
import com.samiiino.gallery.navigation.RootKey
import com.samiiino.gallery.navigation.SearchKey
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class AlbumNavigationTest {
    private val albums = RootKey(RootDestination.ALBUMS)
    private val timeline = RootKey(RootDestination.TIMELINE)
    private val memories = RootKey(RootDestination.MEMORIES)
    private val camera = AlbumId("external_primary", "DCIM/Camera/")

    @Test fun `an album opens on top where it may, and in Albums everywhere else`() {
        assertEquals(listOf(albums, AlbumKey(camera)), albumStack(listOf(albums), camera))
        assertEquals(listOf(timeline, SearchKey, AlbumKey(camera)), albumStack(listOf(timeline, SearchKey), camera))
        assertEquals(listOf(albums, AlbumKey(camera)), albumStack(listOf(timeline), camera))
        assertEquals(listOf(albums, AlbumKey(camera)), albumStack(listOf(memories), camera))
        assertEquals(listOf(albums, AlbumKey(camera)), albumStack(listOf(memories, FavoritesKey), camera))
        assertEquals(listOf(albums, AlbumKey(camera)), albumStack(listOf(albums, AlbumKey(camera)), camera))
    }
}
