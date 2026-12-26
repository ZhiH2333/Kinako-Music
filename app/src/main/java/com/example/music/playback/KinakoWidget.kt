package com.example.music.playback

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.music.MainActivity
import com.example.music.R

class KinakoWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { id ->
            val views = RemoteViews(context.packageName, R.layout.kinako_widget)
            val open = PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            views.setOnClickPendingIntent(R.id.widget_root, open)
            views.setTextViewText(R.id.widget_title, "Kinako")
            views.setTextViewText(R.id.widget_subtitle, "打开播放器")
            manager.updateAppWidget(id, views)
        }
    }

    companion object {
        fun refresh(context: Context, title: String, subtitle: String) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, KinakoWidget::class.java))
            ids.forEach { id ->
                val views = RemoteViews(context.packageName, R.layout.kinako_widget)
                views.setTextViewText(R.id.widget_title, title)
                views.setTextViewText(R.id.widget_subtitle, subtitle)
                manager.updateAppWidget(id, views)
            }
        }
    }
}
