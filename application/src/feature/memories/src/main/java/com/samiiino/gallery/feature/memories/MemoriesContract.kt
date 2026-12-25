package com.samiiino.gallery.feature.memories

import androidx.compose.runtime.Immutable
import com.samiiino.gallery.domain.media.MediaTile
import com.samiiino.gallery.library.MemoryCard
import java.time.LocalDate
import java.time.ZoneId

data class MemoryDay(val today: LocalDate, val zone: ZoneId)

@Immutable
data class MemoryFavorites(val count: Int, val covers: List<MediaTile>) {
    init {
        require(count > 0)
    }
}

sealed interface MemoriesScreenState {
    data object Opening : MemoriesScreenState

    data object Loading : MemoriesScreenState

    data object PermissionRequired : MemoriesScreenState

    data object Empty : MemoriesScreenState

    data object Unavailable : MemoriesScreenState

    @Immutable
    data class Ready(val day: MemoryDay, val cards: List<MemoryCard>) : MemoriesScreenState {
        init {
            require(cards.isNotEmpty())
        }
    }
}
