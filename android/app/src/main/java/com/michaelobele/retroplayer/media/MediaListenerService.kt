package com.michaelobele.retroplayer.media

import android.content.ComponentName
import android.media.session.MediaSessionManager
import android.service.notification.NotificationListenerService

/**
 * The only source of "what is playing".
 *
 * Notification access is the gateway permission for [MediaSessionManager]; the service itself
 * never reads notification content. The listener instance is kept in a field because
 * add/remove must receive the same object.
 */
class MediaListenerService : NotificationListenerService() {

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        SessionRepository.onSessionsChanged(controllers.orEmpty())
    }

    override fun onCreate() {
        super.onCreate()
        SessionRepository.attach(this)
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        val manager = getSystemService(MediaSessionManager::class.java)
        val me = ComponentName(this, MediaListenerService::class.java)
        manager.addOnActiveSessionsChangedListener(sessionsListener, me)
        SessionRepository.onSessionsChanged(manager.getActiveSessions(me).orEmpty())
    }

    override fun onListenerDisconnected() {
        getSystemService(MediaSessionManager::class.java)
            .removeOnActiveSessionsChangedListener(sessionsListener)
        SessionRepository.clear()
        super.onListenerDisconnected()
    }

    override fun onDestroy() {
        getSystemService(MediaSessionManager::class.java)
            .removeOnActiveSessionsChangedListener(sessionsListener)
        super.onDestroy()
    }
}
