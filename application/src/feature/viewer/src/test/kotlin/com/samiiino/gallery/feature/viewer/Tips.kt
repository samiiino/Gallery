package com.samiiino.gallery.feature.viewer

import arrow.core.Either
import arrow.core.right
import com.samiiino.gallery.domain.media.MediaSortField
import com.samiiino.gallery.domain.media.TimelineDirection
import com.samiiino.gallery.domain.navigation.RootDestination
import com.samiiino.gallery.domain.navigation.SecondaryRouteDescriptor
import com.samiiino.gallery.preferences.AppLocale
import com.samiiino.gallery.preferences.AppPalette
import com.samiiino.gallery.preferences.AppPreferences
import com.samiiino.gallery.preferences.AppTheme
import com.samiiino.gallery.preferences.CollectionLayout
import com.samiiino.gallery.preferences.MediaGridDensity
import com.samiiino.gallery.preferences.MediaGridSurface
import com.samiiino.gallery.preferences.MediaSortSurface
import com.samiiino.gallery.preferences.PreferenceLoadState
import com.samiiino.gallery.preferences.PreferenceStore
import com.samiiino.gallery.preferences.PreferenceUpdateFailure
import com.samiiino.gallery.preferences.TimelineGridColumnChoice
import com.samiiino.gallery.preferences.TimelineGridProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

internal class Tips(initial: AppPreferences = AppPreferences()) : PreferenceStore {
    private val preferences = MutableStateFlow(initial)
    val current get() = preferences.value
    override val state: Flow<PreferenceLoadState> = preferences.map { PreferenceLoadState.Ready(it) }

    override suspend fun recordHideTipShown(): Either<PreferenceUpdateFailure, Unit> {
        preferences.value = current.copy(hideTipShown = current.hideTipShown + 1)
        return Unit.right()
    }

    override suspend fun disableHideTip(): Either<PreferenceUpdateFailure, Unit> {
        preferences.value = current.copy(hideTipEnabled = false)
        return Unit.right()
    }

    override suspend fun updateShareChoice(choice: com.samiiino.gallery.preferences.ShareChoice?) = Unit.right()
    override suspend fun updateCleanSharedVideos(enabled: Boolean) = Unit.right()
    override suspend fun updateToggle(toggle: com.samiiino.gallery.preferences.AppToggle, enabled: Boolean) = Unit.right()
    override suspend fun updateChoice(choice: com.samiiino.gallery.preferences.AppChoice, value: Enum<*>) = Unit.right()
    override suspend fun updateConfirmTrash(enabled: Boolean) = Unit.right()
    override suspend fun updateNavigation(selectedRoot: RootDestination, secondaryRoutes: List<SecondaryRouteDescriptor>) =
        Unit.right()
    override suspend fun updateLocale(locale: AppLocale) = Unit.right()
    override suspend fun updateTheme(theme: AppTheme) = Unit.right()
    override suspend fun updatePalette(palette: AppPalette) = Unit.right()
    override suspend fun updateTimelineGridColumns(profile: TimelineGridProfile, choice: TimelineGridColumnChoice) = Unit.right()
    override suspend fun updateMediaGridDensity(surface: MediaGridSurface, profile: TimelineGridProfile, density: MediaGridDensity) =
        Unit.right()
    override suspend fun updateAlbumsLayout(layout: CollectionLayout) = Unit.right()
    override suspend fun updateFoldersLayout(layout: CollectionLayout) = Unit.right()
    override suspend fun updateSort(surface: MediaSortSurface, field: MediaSortField, direction: TimelineDirection) =
        Unit.right()
    override suspend fun updateTrashSort(field: com.samiiino.gallery.domain.media.TrashSortField, direction: TimelineDirection) =
        Unit.right()
    override suspend fun updateNavigationAnimations(enabled: Boolean) = Unit.right()
}
