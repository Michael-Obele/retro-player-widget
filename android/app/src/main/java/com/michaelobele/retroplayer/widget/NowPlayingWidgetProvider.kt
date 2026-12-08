package com.michaelobele.retroplayer.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.widget.RemoteViews
import com.michaelobele.retroplayer.R

/**
 * The first widget provider (D3). M4 replaces this stub with the render and update pipeline:
 * compose a frame with the deck renderer, push it through RemoteViews, schedule the next tick
 * only while something is playing and the screen is on.
 */
class NowPlayingWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        appWidgetIds.forEach { widgetId ->
            val views = RemoteViews(context.packageName, R.layout.widget_now_playing)
            views.setTextViewText(R.id.widget_title, context.getString(R.string.widget_stub_title))
            appWidgetManager.updateAppWidget(widgetId, views)
        }
    }
}
