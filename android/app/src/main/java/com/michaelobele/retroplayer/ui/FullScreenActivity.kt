package com.michaelobele.retroplayer.ui

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.michaelobele.retroplayer.R
import com.michaelobele.retroplayer.databinding.ActivityFullscreenBinding
import com.michaelobele.retroplayer.media.SessionRepository
import com.michaelobele.retroplayer.media.TrackSnapshot
import com.michaelobele.retroplayer.render.CassetteFrame
import com.michaelobele.retroplayer.render.DeckRenderer
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The deck at full size, opened from the widget or the preview. Taps outside the
 * cassette close it; taps on the cassette do nothing.
 */
class FullScreenActivity : AppCompatActivity() {

    private lateinit var binding: ActivityFullscreenBinding
    private val renderer = DeckRenderer()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        SessionRepository.attach(this)
        binding = ActivityFullscreenBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.root.setOnClickListener { finish() }
        // Consume taps on the deck itself so they do not reach the root.
        binding.deck.isClickable = true

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                while (true) {
                    render()
                    delay(if (SessionRepository.track.value?.isPlaying == true) 100L else 500L)
                }
            }
        }
    }

    private fun render() {
        val width = binding.deck.width
        val height = binding.deck.height
        if (width <= 0 || height <= 0) return
        val track = SessionRepository.track.value
        val frame = track?.let(::frameOf) ?: CassetteFrame(
            title = getString(R.string.widget_idle_title),
            artist = getString(R.string.widget_idle_artist),
        )
        binding.deck.setImageBitmap(renderer.render(frame, width, height))
    }

    private fun frameOf(track: TrackSnapshot) = CassetteFrame(
        title = track.title,
        artist = track.artist,
        album = track.album,
        artwork = track.artwork,
        isPlaying = track.isPlaying,
        progress = track.progressAt(),
        positionMs = track.positionAt(),
        durationMs = track.durationMs,
    )
}
