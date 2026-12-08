package com.michaelobele.retroplayer.ui

import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.michaelobele.retroplayer.R
import com.michaelobele.retroplayer.databinding.ActivityMainBinding
import com.michaelobele.retroplayer.media.SessionRepository
import com.michaelobele.retroplayer.media.TrackSnapshot
import com.michaelobele.retroplayer.media.notificationAccessGranted
import com.michaelobele.retroplayer.render.CassetteFrame
import com.michaelobele.retroplayer.render.DeckRenderer
import com.michaelobele.retroplayer.util.formatDuration
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The launcher entry point and, for now, the debug surface: permission gate, live cassette
 * preview, current track and transport controls. M8 turns it into the onboarding router.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private val renderer = DeckRenderer()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        SessionRepository.attach(this)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.grantAccess.setOnClickListener {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
        binding.transportPrev.setOnClickListener { SessionRepository.previous() }
        binding.transportPlay.setOnClickListener { SessionRepository.toggle() }
        binding.transportNext.setOnClickListener { SessionRepository.next() }

        binding.openFakePlayer.apply {
            isVisible = debugActivity("com.michaelobele.retroplayer.debug.FakePlayerActivity") != null
            setOnClickListener { debugActivity("com.michaelobele.retroplayer.debug.FakePlayerActivity")?.let(::startActivity) }
        }
        binding.hostWidget.apply {
            isVisible = debugActivity("com.michaelobele.retroplayer.debug.WidgetHostActivity") != null
            setOnClickListener { debugActivity("com.michaelobele.retroplayer.debug.WidgetHostActivity")?.let(::startActivity) }
        }
        binding.savePreview.setOnClickListener { exportPreview() }
        binding.preview.setOnClickListener {
            startActivity(Intent(this, FullScreenActivity::class.java))
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                while (true) {
                    refresh()
                    delay(100)
                }
            }
        }
    }

    private fun debugActivity(className: String): Intent? {
        val intent = Intent().setClassName(packageName, className)
        return if (intent.resolveActivity(packageManager) != null) intent else null
    }

    private fun refresh() {
        val granted = notificationAccessGranted(this)
        binding.accessStatus.setText(if (granted) R.string.access_granted else R.string.access_missing)
        binding.grantAccess.isVisible = !granted

        val track = SessionRepository.track.value
        binding.nowTitle.text = track?.title ?: getString(R.string.player_none)
        binding.nowSubtitle.text = track?.let {
            "${it.artist} · ${it.album.ifBlank { it.appLabel }} · ${formatDuration(it.positionAt())}"
        } ?: getString(R.string.widget_hint)
        renderPreview(track)
    }

    /** Debug loop: a full-size PNG of the current frame, pulled with adb for visual review. */
    private fun exportPreview() {
        val track = SessionRepository.track.value
        val demoMs = SystemClock.elapsedRealtime() % DEMO_DURATION_MS
        val frame = CassetteFrame(
            title = track?.title ?: getString(R.string.preview_demo_title),
            artist = track?.artist ?: getString(R.string.preview_demo_artist),
            album = track?.album ?: "Demo tape",
            artwork = track?.artwork,
            isPlaying = track?.isPlaying ?: true,
            progress = track?.progressAt() ?: (demoMs.toFloat() / DEMO_DURATION_MS),
            positionMs = track?.positionAt() ?: demoMs,
            durationMs = track?.durationMs?.takeIf { it > 0 } ?: DEMO_DURATION_MS,
        )
        val bitmap = renderer.render(frame, 1280, 640, controlInsetPx = 0)
        val file = java.io.File(getExternalFilesDir(null), "preview.png")
        file.outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        android.widget.Toast.makeText(this, file.absolutePath, android.widget.Toast.LENGTH_LONG).show()
    }

    private fun renderPreview(track: TrackSnapshot?) {
        val width = binding.preview.width
        val height = binding.preview.height
        if (width <= 0 || height <= 0) return

        val demoMs = SystemClock.elapsedRealtime() % DEMO_DURATION_MS
        val frame = CassetteFrame(
            title = track?.title ?: getString(R.string.preview_demo_title),
            artist = track?.artist ?: getString(R.string.preview_demo_artist),
            album = track?.album ?: "Demo tape",
            artwork = track?.artwork,
            isPlaying = track?.isPlaying ?: true,
            progress = track?.progressAt() ?: (demoMs.toFloat() / DEMO_DURATION_MS),
            positionMs = track?.positionAt() ?: demoMs,
            durationMs = track?.durationMs?.takeIf { it > 0 } ?: DEMO_DURATION_MS,
        )
        binding.preview.setImageBitmap(renderer.render(frame, width, height))
    }

    private companion object {
        const val DEMO_DURATION_MS = 214_000L
    }
}
