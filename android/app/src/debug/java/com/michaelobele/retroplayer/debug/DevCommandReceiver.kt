package com.michaelobele.retroplayer.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.michaelobele.retroplayer.widget.WidgetCommand
import com.michaelobele.retroplayer.widget.WidgetUpdater
import com.michaelobele.retroplayer.widget.dispatchWidgetCommand

/**
 * Debug-only, exported so adb can drive the app:
 * adb shell am broadcast -a com.michaelobele.retroplayer.DEV --es command PLAY_PAUSE \
 *   -n com.michaelobele.retroplayer/.debug.DevCommandReceiver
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
