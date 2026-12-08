package com.michaelobele.retroplayer.media

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.PlaybackState
import android.os.SystemClock

/**
 * What the widget and the UI show. Captured from the active [MediaController] and never persisted.
 * Artwork is decoded once, scaled, and held in memory only.
 */
data class TrackSnapshot(
    val packageName: String,
    val appLabel: String,
    val title: String,
    val artist: String,
    val album: String,
    val artwork: Bitmap?,
    val durationMs: Long,
    val positionMs: Long,
    val isPlaying: Boolean,
    val speed: Float,
    val capturedAtElapsedMs: Long,
) {
    /** Position now, not when the snapshot was taken: the raw position is stale between callbacks. */
    fun positionAt(nowElapsedMs: Long = SystemClock.elapsedRealtime()): Long =
        extrapolatePosition(
            PositionAnchor(positionMs, capturedAtElapsedMs, speed, isPlaying, durationMs),
            nowElapsedMs,
        )

    /** 0..1 for the tape pack and progress bar. Stays 0 when the player reports no duration. */
    fun progressAt(nowElapsedMs: Long = SystemClock.elapsedRealtime()): Float {
        if (durationMs <= 0) return 0f
        return (positionAt(nowElapsedMs).toFloat() / durationMs).coerceIn(0f, 1f)
    }

    companion object {
        private const val MAX_ART_PX = 256

        fun capture(context: Context, controller: MediaController): TrackSnapshot {
            val metadata = runCatching { controller.metadata }.getOrNull()
            val state = runCatching { controller.playbackState }.getOrNull()
            val packageName = controller.packageName ?: ""
            return TrackSnapshot(
                packageName = packageName,
                appLabel = appLabel(context, packageName),
                title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)?.takeIf { it.isNotBlank() } ?: "Unknown track",
                artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)?.takeIf { it.isNotBlank() } ?: "Unknown artist",
                album = metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM).orEmpty(),
                artwork = artwork(metadata),
                durationMs = metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION)?.takeIf { it > 0 }
                    ?: state?.let { if (it.duration > 0) it.duration else 0L } ?: 0L,
                positionMs = state?.position ?: 0L,
                isPlaying = state?.state == PlaybackState.STATE_PLAYING ||
                    state?.state == PlaybackState.STATE_BUFFERING,
                speed = state?.playbackSpeed?.takeIf { it > 0f } ?: 1f,
                capturedAtElapsedMs = SystemClock.elapsedRealtime(),
            )
        }

        private fun artwork(metadata: MediaMetadata?): Bitmap? {
            val art = metadata?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_ART)
                ?: return null
            val largest = maxOf(art.width, art.height)
            if (largest <= MAX_ART_PX) return art
            val scale = MAX_ART_PX.toFloat() / largest
            return Bitmap.createScaledBitmap(art, (art.width * scale).toInt(), (art.height * scale).toInt(), true)
        }

        private fun appLabel(context: Context, packageName: String): String {
            if (packageName.isEmpty()) return "Unknown player"
            return runCatching {
                val pm = context.packageManager
                pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString()
            }.getOrDefault(packageName)
        }
    }
}
