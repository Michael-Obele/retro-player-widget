package com.michaelobele.retroplayer.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

/** Every widget tap lands here and becomes a transport command on the active session. */
class WidgetActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_WIDGET_COMMAND) return
        val command = intent.getStringExtra(EXTRA_COMMAND)
            ?.let { name -> WidgetCommand.entries.firstOrNull { it.name == name } }
            ?: return
        Log.d(TAG, "widget command $command for widget ${intent.getIntExtra(EXTRA_WIDGET_ID, -1)}")
        dispatchWidgetCommand(context, command)
    }

    private companion object {
        const val TAG = "WidgetActionReceiver"
    }
}
