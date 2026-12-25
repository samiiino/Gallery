package com.samiiino.gallery.navigation

import androidx.navigation3.runtime.NavKey
import com.samiiino.gallery.domain.navigation.AboutRouteDescriptor
import com.samiiino.gallery.domain.navigation.AlbumRouteDescriptor
import com.samiiino.gallery.domain.media.AlbumId
import com.samiiino.gallery.domain.media.FolderId
import com.samiiino.gallery.domain.navigation.FavoritesRouteDescriptor
import com.samiiino.gallery.domain.navigation.FolderRouteDescriptor
import com.samiiino.gallery.domain.navigation.HiddenRouteDescriptor
import com.samiiino.gallery.domain.navigation.SettingsPageRouteDescriptor
import com.samiiino.gallery.domain.navigation.DiagnosticExportReviewRouteDescriptor
import com.samiiino.gallery.domain.navigation.DiagnosticsRouteDescriptor
import com.samiiino.gallery.domain.navigation.LicenseDetailsRouteDescriptor
import com.samiiino.gallery.domain.navigation.OpenSourceLicensesRouteDescriptor
import com.samiiino.gallery.domain.navigation.RootDestination
import com.samiiino.gallery.domain.navigation.SettingTarget
import com.samiiino.gallery.domain.navigation.SettingsPage
import com.samiiino.gallery.domain.navigation.SearchRouteDescriptor
import com.samiiino.gallery.domain.navigation.SecondaryRouteDescriptor
import com.samiiino.gallery.domain.navigation.SettingsRouteDescriptor
import kotlinx.serialization.Serializable

@Serializable
sealed interface AppNavKey : NavKey

@Serializable
data class RootKey(val destination: RootDestination) : AppNavKey

@Serializable
data class AlbumKey(val album: AlbumId) : AppNavKey

@Serializable
data class FolderKey(val folder: FolderId, val fromShortcut: Boolean = false) : AppNavKey

@Serializable
data object SettingsKey : AppNavKey

@Serializable
data class SettingsPageKey(
    val target: SettingTarget? = null,
    val page: SettingsPage = target?.page ?: SettingsPage.APPEARANCE,
) : AppNavKey

@Serializable
data object AboutKey : AppNavKey

@Serializable
data object LicensesKey : AppNavKey

@Serializable
data class LicenseDetailsKey(val stableId: String) : AppNavKey

@Serializable
data object DiagnosticsKey : AppNavKey

@Serializable
data object DiagnosticExportReviewKey : AppNavKey

@Serializable
data object HiddenKey : AppNavKey

@Serializable
data object SearchKey : AppNavKey

@Serializable
data object FavoritesKey : AppNavKey

internal fun AppNavKey.toSecondaryRouteDescriptor(): SecondaryRouteDescriptor? = when (this) {
    is RootKey -> null
    is AlbumKey -> AlbumRouteDescriptor(album)
    is FolderKey -> FolderRouteDescriptor(folder, fromShortcut)
    SettingsKey -> SettingsRouteDescriptor
    is SettingsPageKey -> SettingsPageRouteDescriptor(target, page)
    AboutKey -> AboutRouteDescriptor
    LicensesKey -> OpenSourceLicensesRouteDescriptor
    is LicenseDetailsKey -> LicenseDetailsRouteDescriptor(stableId)
    DiagnosticsKey -> DiagnosticsRouteDescriptor
    DiagnosticExportReviewKey -> DiagnosticExportReviewRouteDescriptor
    HiddenKey -> HiddenRouteDescriptor
    SearchKey -> SearchRouteDescriptor
    FavoritesKey -> FavoritesRouteDescriptor
}

internal fun SecondaryRouteDescriptor.toAppNavKey(): AppNavKey = when (this) {
    is AlbumRouteDescriptor -> AlbumKey(album)
    is FolderRouteDescriptor -> FolderKey(folder, fromShortcut)
    SettingsRouteDescriptor -> SettingsKey
    is SettingsPageRouteDescriptor -> SettingsPageKey(target, page)
    AboutRouteDescriptor -> AboutKey
    OpenSourceLicensesRouteDescriptor -> LicensesKey
    is LicenseDetailsRouteDescriptor -> LicenseDetailsKey(stableId)
    DiagnosticsRouteDescriptor -> DiagnosticsKey
    DiagnosticExportReviewRouteDescriptor -> DiagnosticExportReviewKey
    HiddenRouteDescriptor -> HiddenKey
    SearchRouteDescriptor -> SearchKey
    FavoritesRouteDescriptor -> FavoritesKey
}
