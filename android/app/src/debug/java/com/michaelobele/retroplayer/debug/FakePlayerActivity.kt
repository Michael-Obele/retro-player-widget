package com.michaelobele.retroplayer.debug

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.michaelobele.retroplayer.R

/**
 * A real [MediaSession] standing in for a music app on an emulator with none.
 * Metadata, artwork, playback state and transport callbacks are genuine, so the whole
 * listener -> repository -> renderer -> widget control path is exercised end to end.
 */
class FakePlayerActivity : AppCompatActivity() {

    private data class DemoTrack(
        val title: String,
        val artist: String,
        val album: String,
        val durationMs: Long,
        val from: Int,
        val to: Int,
    )

    private val tracks = listOf(
        DemoTrack("Midnight Drive", "The Cassettes", "Neon Highways", 214_000, 0xFF1E88E5.toInt(), 0xFFE53935.toInt()),
        DemoTrack("Paper Sun", "Mono Club", "Analogue Days", 181_000, 0xFFF9A825.toInt(), 0xFF6D4C41.toInt()),
        DemoTrack("Static Bloom", "Violet Hour", "Tape Hiss", 246_000, 0xFF8E24AA.toInt(), 0xFF26A69A.toInt()),
        DemoTrack("Low Battery", "The Cassettes", "Neon Highways", 198_000, 0xFF546E7A.toInt(), 0xFFEF6C00.toInt()),
    )

    private val handler = Handler(Looper.getMainLooper())
    private val artworkCache = mutableMapOf<Int, Bitmap>()
    private lateinit var session: MediaSession
    private lateinit var titleView: TextView
    private lateinit var artistView: TextView
    private lateinit var playButton: Button
    private var index = 0
    private var playing = false
    private var positionMs = 0L

    private val track get() = tracks[index]

    private val progress = object : Runnable {
        override fun run() {
            if (!playing) return
            positionMs += 1000
            if (positionMs >= track.durationMs) {
                index = (index + 1) % tracks.size
                positionMs = 0
                updateMetadata()
            }
            publish()
            handler.postDelayed(this, 1000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        session = MediaSession(this, "FakePlayer").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() = setPlaying(true)
                override fun onPause() = setPlaying(false)
                override fun onSkipToNext() = skip(1)
                override fun onSkipToPrevious() = skip(-1)
                override fun onSeekTo(pos: Long) {
                    positionMs = pos
                    publish()
                }
            })
            isActive = true
        }
        buildUi()
        createChannel()
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
        updateMetadata()
        publish()
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(24), dp(24), dp(24), dp(24))
        }
        titleView = TextView(this).apply { textSize = 24f; typeface = Typeface.DEFAULT_BOLD }
        artistView = TextView(this).apply { textSize = 16f }
        playButton = Button(this).apply {
            text = "Play"
            setOnClickListener { setPlaying(!playing) }
        }
        val next = Button(this).apply {
            text = "Next"
            setOnClickListener { skip(1) }
        }
        val prev = Button(this).apply {
            text = "Previous"
            setOnClickListener { skip(-1) }
        }
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(prev)
            addView(playButton)
            addView(next)
        }
        root.addView(titleView)
        root.addView(artistView)
        root.addView(row)
        setContentView(root)
    }

    private fun setPlaying(value: Boolean) {
        playing = value
        playButton.text = if (value) "Pause" else "Play"
        handler.removeCallbacks(progress)
        if (value) handler.postDelayed(progress, 1000)
        publish()
    }

    private fun skip(direction: Int) {
        index = (index + direction + tracks.size) % tracks.size
        positionMs = 0
        updateMetadata()
        publish()
    }

    private fun updateMetadata() {
        titleView.text = track.title
        artistView.text = "${track.artist} · ${track.album}"
        session.setMetadata(
            MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, track.title)
                .putString(MediaMetadata.METADATA_KEY_ARTIST, track.artist)
                .putString(MediaMetadata.METADATA_KEY_ALBUM, track.album)
                .putLong(MediaMetadata.METADATA_KEY_DURATION, track.durationMs)
                .putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, artwork(index))
                .build(),
        )
    }

    private fun publish() {
        val state = if (playing) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED
        session.setPlaybackState(
            PlaybackState.Builder()
                .setActions(
                    PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or
                        PlaybackState.ACTION_PLAY_PAUSE or PlaybackState.ACTION_SKIP_TO_NEXT or
                        PlaybackState.ACTION_SKIP_TO_PREVIOUS or PlaybackState.ACTION_SEEK_TO,
                )
                .setState(state, positionMs, if (playing) 1f else 0f)
                .build(),
        )
        val notification = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_play)
            .setContentTitle(track.title)
            .setContentText(track.artist)
            .setStyle(Notification.MediaStyle().setMediaSession(session.sessionToken))
            .setOngoing(playing)
            .build()
        getSystemService(NotificationManager::class.java).notify(1, notification)
    }

    private fun createChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Fake player", NotificationManager.IMPORTANCE_LOW),
        )
    }

    private fun artwork(index: Int): Bitmap = artworkCache.getOrPut(index) {
        val t = tracks[index]
        val size = 512
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawRect(
            0f, 0f, size.toFloat(), size.toFloat(),
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(0f, 0f, size.toFloat(), size.toFloat(), t.from, t.to, Shader.TileMode.CLAMP)
            },
        )
        canvas.drawCircle(size * 0.72f, size * 0.30f, size * 0.22f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x33FFFFFF
        })
        canvas.drawRect(size * 0.12f, size * 0.62f, size * 0.88f, size * 0.66f, Paint().apply { color = 0x55FFFFFF })
        canvas.drawText(
            t.title.take(1),
            size * 0.10f, size * 0.48f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = size * 0.34f
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            },
        )
        bitmap
    }

    override fun onDestroy() {
        handler.removeCallbacks(progress)
        session.release()
        super.onDestroy()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private companion object {
        const val CHANNEL_ID = "fake_player"
    }
}
