package com.michaelobele.bsider.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.michaelobele.bsider.widget.WidgetCommand
import com.michaelobele.bsider.widget.WidgetUpdater
import com.michaelobele.bsider.widget.dispatchWidgetCommand

/**
 * Debug-only, exported so adb can drive the app:
 * adb shell am broadcast -a com.michaelobele.bsider.DEV --es command PLAY_PAUSE \
 *   -n com.michaelobele.bsider/.debug.DevCommandReceiver
 */
class DevCommandReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val raw = intent.getStringExtra("command") ?: return
        if (raw == "RENDER") {
            WidgetUpdater.onWidgetsChanged(context)
            return
        }
        val command = WidgetCommand.entries.firstOrNull { it.name == raw } ?: return
        Log.d("DevCommandReceiver", "dispatching $command")
        dispatchWidgetCommand(context, command)
    }
}
