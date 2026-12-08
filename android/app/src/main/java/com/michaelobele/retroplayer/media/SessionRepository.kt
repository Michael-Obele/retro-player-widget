package com.michaelobele.retroplayer.media

import android.content.Context
import android.media.session.MediaController
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The single observable "what is playing" state. Activities, the widget updater and the
 * listener service all meet here; nothing else talks to the controller.
 * Every method runs on the main thread (media callbacks, broadcasts and UI all arrive there).
 */
object SessionRepository {

    private val _track = MutableStateFlow<TrackSnapshot?>(null)
    val track: StateFlow<TrackSnapshot?> = _track.asStateFlow()

    private var appContext: Context? = null
    private var controller: MediaController? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var ignoredPackages: Set<String> = emptySet()

    private val callback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: android.media.MediaMetadata?) = publish()

        override fun onPlaybackStateChanged(state: PlaybackState?) = publish()

        override fun onSessionDestroyed() {
            controller?.unregisterCallback(this)
            controller = null
            _track.value = null
        }
    }

    fun attach(context: Context) {
        appContext = context.applicationContext
    }

    fun setIgnoredPackages(packages: Set<String>) {
        ignoredPackages = packages
    }

    /** Called by the listener whenever the system reports a new active session list. */
    fun onSessionsChanged(controllers: List<MediaController>) {
        val candidates = controllers.mapIndexed { index, c ->
            // The system lists sessions by priority, so list order is the recency tie-break.
            SessionCandidate(
                packageName = c.packageName ?: "",
                isActive = c.playbackState?.state == PlaybackState.STATE_PLAYING ||
                    c.playbackState?.state == PlaybackState.STATE_BUFFERING,
                lastActiveAt = (controllers.size - index).toLong(),
            )
        }
        val picked = pickSessionIndex(candidates, ignoredPackages)?.let(controllers::get)
        if (picked?.sessionToken != controller?.sessionToken) {
            controller?.unregisterCallback(callback)
            controller = picked
            runCatching { picked?.registerCallback(callback, mainHandler) }
        }
        publish()
    }

    fun clear() {
        controller?.unregisterCallback(callback)
        controller = null
        _track.value = null
    }

    fun play() = control { it.transportControls.play() }

    fun pause() = control { it.transportControls.pause() }

    fun toggle() {
        if (_track.value?.isPlaying == true) pause() else play()
    }

    fun next() = control { it.transportControls.skipToNext() }

    fun previous() = control { it.transportControls.skipToPrevious() }

    fun seekTo(positionMs: Long) = control { it.transportControls.seekTo(positionMs) }

    /** Position right now, extrapolated from the last snapshot. */
    fun positionMs(): Long = _track.value?.positionAt() ?: 0L

    private inline fun control(block: (MediaController) -> Unit) {
        val current = controller ?: return
        val result = runCatching { block(current) }
        if (result.isFailure) {
            // The token died between a tap and the call; drop it and wait for the next session change.
            controller = null
            _track.value = null
        }
    }

    private fun publish() {
        val current = controller ?: run {
            _track.value = null
            return
        }
        val context = appContext ?: return
        _track.value = TrackSnapshot.capture(context, current)
    }
}
