package com.michaelobele.retroplayer.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.widget.RemoteViews
import com.michaelobele.retroplayer.R
import com.michaelobele.retroplayer.ui.FullScreenActivity
import kotlin.math.sqrt

/** Sizes in pixels for the widget bitmap, and the RemoteViews that carry it. */

private const val MAX_BITMAP_PX = 1_000_000
const val CONTROL_INSET_DP = 52

data class WidgetSize(val widthPx: Int, val heightPx: Int, val insetPx: Int)

/**
 * The options bundle reports two size pairs (portrait = minWidth x maxHeight,
 * landscape = maxWidth x minHeight); pick the pair for the current orientation.
 */
fun widgetSize(context: Context, options: Bundle): WidgetSize {
    val density = context.resources.displayMetrics.density
    val landscape = context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val minWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
    val maxWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH)
    val minHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)
    val maxHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)
    // Portrait is minWidth x maxHeight, landscape is maxWidth x minHeight.
    val widthDp = (if (landscape) maxWidth else minWidth).takeIf { it > 0 }
        ?: minWidth.takeIf { it > 0 } ?: maxWidth.takeIf { it > 0 } ?: 250
    val heightDp = (if (landscape) minHeight else maxHeight).takeIf { it > 0 }
        ?: maxHeight.takeIf { it > 0 } ?: minHeight.takeIf { it > 0 } ?: 110

    var width = (widthDp * density).toInt().coerceAtLeast(64)
    var height = (heightDp * density).toInt().coerceAtLeast(64)
    val scale = sqrt(MAX_BITMAP_PX.toFloat() / (width * height)).coerceAtMost(1f)
    width = (width * scale).toInt()
    height = (height * scale).toInt()
    return WidgetSize(width, height, (CONTROL_INSET_DP * density * scale).toInt())
}

fun commandPendingIntent(context: Context, widgetId: Int, command: WidgetCommand): PendingIntent {
    val intent = Intent(context, WidgetActionReceiver::class.java).apply {
        action = ACTION_WIDGET_COMMAND
        putExtra(EXTRA_WIDGET_ID, widgetId)
        putExtra(EXTRA_COMMAND, command.name)
    }
    return PendingIntent.getBroadcast(
        context,
        widgetRequestCode(widgetId, command),
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}

fun appPendingIntent(context: Context, widgetId: Int): PendingIntent {
    val intent = Intent(context, FullScreenActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    return PendingIntent.getActivity(
        context,
        widgetId * 100 + 99,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}

/** The layout with every static part and all click targets. Partial updates follow it. */
fun baseRemoteViews(context: Context, widgetId: Int): RemoteViews =
    RemoteViews(context.packageName, R.layout.widget_now_playing).apply {
        setOnClickPendingIntent(R.id.widget_frame, appPendingIntent(context, widgetId))
        setOnClickPendingIntent(R.id.widget_prev, commandPendingIntent(context, widgetId, WidgetCommand.PREVIOUS))
        setOnClickPendingIntent(R.id.widget_play, commandPendingIntent(context, widgetId, WidgetCommand.PLAY_PAUSE))
        setOnClickPendingIntent(R.id.widget_next, commandPendingIntent(context, widgetId, WidgetCommand.NEXT))
    }
