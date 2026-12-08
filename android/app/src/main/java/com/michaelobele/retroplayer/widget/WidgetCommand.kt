package com.michaelobele.retroplayer.widget

import android.content.Context
import android.content.Intent
import com.michaelobele.retroplayer.media.SessionRepository
import com.michaelobele.retroplayer.ui.MainActivity

/** Every widget tap maps to one of these. Ordinals are part of the PendingIntent request code. */
enum class WidgetCommand { PLAY_PAUSE, NEXT, PREVIOUS, OPEN_APP }

const val ACTION_WIDGET_COMMAND = "com.michaelobele.retroplayer.action.WIDGET_COMMAND"
const val EXTRA_WIDGET_ID = "widget_id"
const val EXTRA_COMMAND = "command"

/** Unique per widget and control: identical request codes would share one PendingIntent. */
fun widgetRequestCode(widgetId: Int, command: WidgetCommand): Int = widgetId * 100 + command.ordinal

/** The single dispatch both the widget receiver and the debug harness go through. */
fun dispatchWidgetCommand(context: Context, command: WidgetCommand) {
    when (command) {
        WidgetCommand.PLAY_PAUSE -> SessionRepository.toggle()
        WidgetCommand.NEXT -> SessionRepository.next()
        WidgetCommand.PREVIOUS -> SessionRepository.previous()
        WidgetCommand.OPEN_APP -> context.startActivity(
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        )
    }
}
