package com.michaelobele.retroplayer.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Every widget tap lands here. M4 routes [Intent.getAction] to the active MediaController's
 * transport controls. Actions and extras are documented in the plan (architecture.md).
 */
class WidgetActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        // M4: play, pause, next, previous, seek, open app.
    }
}
