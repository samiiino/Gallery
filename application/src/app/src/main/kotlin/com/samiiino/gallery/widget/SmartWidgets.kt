package com.samiiino.gallery.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import com.samiiino.gallery.R
import com.samiiino.gallery.library.Favorites
import com.samiiino.gallery.library.HiddenMedia
import com.samiiino.gallery.tools.DeviceItem
import com.samiiino.gallery.tools.queryDeviceMedia
import com.samiiino.gallery.tools.visible
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** A widget that picks its own photo, changing every half hour. */
abstract class PickingWidget : AppWidgetProvider() {
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Access {
        fun hiddenMedia(): HiddenMedia
        fun favorites(): Favorites
    }

    /** The photo to show and the words under it. */
    internal abstract suspend fun pick(context: Context, access: Access, photos: List<DeviceItem>): Pair<DeviceItem, String?>?

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val pending = goAsync()
        val app = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val access = EntryPointAccessors.fromApplication(app, Access::class.java)
                val photos = try {
                    access.hiddenMedia().visible(queryDeviceMedia(app).filter { !it.video })
                } catch (_: SecurityException) {
                    emptyList()
                }
                ids.forEach { id ->
                    val found = pick(app, access, photos)
                    manager.updateAppWidget(id, PhotoWidget.views(app, id, found?.first, found?.second))
                }
            } finally {
                pending.finish()
            }
        }
    }
}

/** A photo taken on this day in an earlier year, or an older one when there is none. */
class MemoryWidget : PickingWidget() {
    override suspend fun pick(context: Context, access: Access, photos: List<DeviceItem>): Pair<DeviceItem, String?>? {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        fun date(item: DeviceItem) = Instant.ofEpochMilli(item.taken).atZone(zone).toLocalDate()
        val sameDay = photos.filter {
            val taken = date(it)
            taken.year < today.year && taken.monthValue == today.monthValue && taken.dayOfMonth == today.dayOfMonth
        }.randomOrNull()
        if (sameDay != null) {
            val years = today.year - date(sameDay).year
            return sameDay to context.resources.getQuantityString(R.plurals.gallery_widget_years_ago, years, years)
        }
        val older = photos.filter { date(it).isBefore(today.minusMonths(1)) }.randomOrNull() ?: photos.randomOrNull()
        return older?.let { it to date(it).year.toString() }
    }
}

/** One of the favourites. */
class FavouritesWidget : PickingWidget() {
    override suspend fun pick(context: Context, access: Access, photos: List<DeviceItem>): Pair<DeviceItem, String?>? {
        val favourites = withTimeoutOrNull(5_000) { access.favorites().observeNewest(200).first() }.orEmpty()
            .mapTo(HashSet()) { it.key.volumeName to it.key.mediaStoreId }
        return photos.filter { (it.volume to it.id) in favourites }.randomOrNull()?.let { it to null }
    }
}
