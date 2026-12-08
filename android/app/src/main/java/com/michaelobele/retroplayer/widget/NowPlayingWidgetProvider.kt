package com.michaelobele.retroplayer.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.os.Bundle

/**
 * The first widget provider (decision D3). It owns the Android lifecycle and hands every
 * update to [WidgetUpdater], which renders frames and runs the tick.
 */
class NowPlayingWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        appWidgetIds.forEach { widgetId ->
            appWidgetManager.updateAppWidget(widgetId, baseRemoteViews(context, widgetId))
        }
        WidgetUpdater.onWidgetsChanged(context)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        appWidgetManager.updateAppWidget(appWidgetId, baseRemoteViews(context, appWidgetId))
        WidgetUpdater.onWidgetsChanged(context)
    }

    override fun onEnabled(context: Context) {
        WidgetUpdater.onWidgetsChanged(context)
    }

    override fun onDisabled(context: Context) {
        WidgetUpdater.stop()
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        WidgetUpdater.onWidgetsChanged(context)
    }
}
