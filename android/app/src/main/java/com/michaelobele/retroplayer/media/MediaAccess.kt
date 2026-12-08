package com.michaelobele.retroplayer.media

import android.content.ComponentName
import android.content.Context
import android.provider.Settings

/** True when the user (or adb) has enabled this app's notification listener. */
fun notificationAccessGranted(context: Context): Boolean {
    val flat = Settings.Secure.getString(
        context.contentResolver,
        "enabled_notification_listeners",
    ) ?: return false
    val me = ComponentName(context, MediaListenerService::class.java)
    return flat.split(':')
        .mapNotNull { ComponentName.unflattenFromString(it) }
        .any { it == me }
}
