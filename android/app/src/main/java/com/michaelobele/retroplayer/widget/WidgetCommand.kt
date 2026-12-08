package com.michaelobele.retroplayer.widget

/** Every widget tap maps to one of these. Ordinals are part of the PendingIntent request code. */
enum class WidgetCommand { PLAY_PAUSE, NEXT, PREVIOUS, OPEN_APP }

const val ACTION_WIDGET_COMMAND = "com.michaelobele.retroplayer.action.WIDGET_COMMAND"
const val EXTRA_WIDGET_ID = "widget_id"
const val EXTRA_COMMAND = "command"

/** Unique per widget and control: identical request codes would share one PendingIntent. */
fun widgetRequestCode(widgetId: Int, command: WidgetCommand): Int = widgetId * 100 + command.ordinal
