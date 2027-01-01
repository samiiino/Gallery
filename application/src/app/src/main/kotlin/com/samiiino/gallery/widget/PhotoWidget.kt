package com.samiiino.gallery.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.samiiino.gallery.OpenIntentActivity
import com.samiiino.gallery.R
import com.samiiino.gallery.library.HiddenMedia
import com.samiiino.gallery.tools.DeviceItem
import com.samiiino.gallery.tools.loadSmall
import com.samiiino.gallery.tools.queryDeviceMedia
import com.samiiino.gallery.tools.visible
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** A home screen photo: one fixed picture, or a different one from an album every half hour. */
class PhotoWidget : AppWidgetProvider() {
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Access {
        fun hiddenMedia(): HiddenMedia
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                refresh(context.applicationContext, ids)
            } finally {
                pending.finish()
            }
        }
    }

    override fun onDeleted(context: Context, ids: IntArray) {
        val edit = choices(context).edit()
        ids.forEach { edit.remove(photoKey(it)).remove(albumKey(it)) }
        edit.apply()
    }

    companion object {
        fun choices(context: Context) = context.getSharedPreferences("gallery_widget", Context.MODE_PRIVATE)
        fun photoKey(id: Int) = "photo_$id"
        fun albumKey(id: Int) = "album_$id"

        internal suspend fun refresh(context: Context, ids: IntArray) {
            val hidden = EntryPointAccessors.fromApplication(context, Access::class.java).hiddenMedia()
            val photos = try {
                hidden.visible(queryDeviceMedia(context).filter { !it.video })
            } catch (_: SecurityException) {
                emptyList()
            }
            val manager = AppWidgetManager.getInstance(context)
            val choices = choices(context)
            ids.forEach { id ->
                val fixed = choices.getString(photoKey(id), null)
                val album = choices.getLong(albumKey(id), Long.MIN_VALUE)
                val item = if (fixed != null) photos.firstOrNull { it.uri.toString() == fixed }
                    else photos.filter { it.bucket == album }.randomOrNull()
                manager.updateAppWidget(id, views(context, id, item))
            }
        }

        internal fun views(context: Context, id: Int, item: DeviceItem?, caption: String? = null): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.gallery_widget_photo)
            val bitmap = item?.let { loadSmall(context, it.uri, 600) }
            if (item == null || bitmap == null) {
                views.setImageViewResource(R.id.gallery_widget_image, R.drawable.gallery_icon_frame_foreground)
                return views
            }
            views.setImageViewBitmap(R.id.gallery_widget_image, bitmap)
            views.setViewVisibility(R.id.gallery_widget_caption, if (caption == null) View.GONE else View.VISIBLE)
            views.setTextViewText(R.id.gallery_widget_caption, caption.orEmpty())
            val open = Intent(context, OpenIntentActivity::class.java).setAction(Intent.ACTION_VIEW)
                .setDataAndType(item.uri, "image/*")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            views.setOnClickPendingIntent(R.id.gallery_widget_image, PendingIntent.getActivity(context, id, open,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
            return views
        }
    }
}
