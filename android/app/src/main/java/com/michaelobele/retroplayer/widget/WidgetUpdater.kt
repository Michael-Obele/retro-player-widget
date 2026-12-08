package com.michaelobele.retroplayer.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.widget.RemoteViews
import com.michaelobele.retroplayer.R
import com.michaelobele.retroplayer.media.SessionRepository
import com.michaelobele.retroplayer.render.CassetteFrame
import com.michaelobele.retroplayer.render.DeckRenderer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * The one tick source for widget animation. It runs only while something is playing,
 * a widget exists, and the screen is on. No alarms, no wakelocks.
 */
object WidgetUpdater {

    private const val TICK_MS = 1000L

    private val handler = Handler(Looper.getMainLooper())
    private val renderer = DeckRenderer()
    private var ticking = false
    private var observing = false
    private var appContext: Context? = null
    private val tick = object : Runnable {
        override fun run() {
            val context = appContext ?: return
            if (!ticking || !shouldTick(context)) {
                ticking = false
                return
            }
            renderAll(context)
            handler.postDelayed(this, TICK_MS)
        }
    }

    fun widgetComponent(context: Context): ComponentName =
        ComponentName(context, NowPlayingWidgetProvider::class.java)

    /** Called from provider lifecycle events: refresh everything and resync the tick. */
    fun onWidgetsChanged(context: Context) {
        appContext = context.applicationContext
        if (!observing) {
            observing = true
            CoroutineScope(Dispatchers.Main.immediate).launch {
                SessionRepository.track.collect {
                    val ctx = appContext ?: return@collect
                    renderAll(ctx)
                    syncTick(ctx)
                }
            }
        }
        renderAll(context)
        syncTick(context)
    }

    fun stop() {
        ticking = false
        handler.removeCallbacks(tick)
    }

    fun renderAll(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        manager.getAppWidgetIds(widgetComponent(context)).forEach { widgetId ->
            renderWidget(context, manager, widgetId)
        }
    }

    private fun renderWidget(context: Context, manager: AppWidgetManager, widgetId: Int) {
        val size = widgetSize(context, manager.getAppWidgetOptions(widgetId))
        val track = SessionRepository.track.value
        val frame = CassetteFrame(
            title = track?.title ?: context.getString(R.string.widget_idle_title),
            artist = track?.artist ?: context.getString(R.string.widget_idle_artist),
            album = track?.album.orEmpty(),
            artwork = track?.artwork,
            isPlaying = track?.isPlaying == true,
            progress = track?.progressAt() ?: 0f,
            positionMs = track?.positionAt() ?: 0L,
            durationMs = track?.durationMs ?: 0L,
        )
        val bitmap = renderer.render(frame, size.widthPx, size.heightPx, size.insetPx)
        val views = RemoteViews(context.packageName, R.layout.widget_now_playing).apply {
            setImageViewBitmap(R.id.widget_frame, bitmap)
            setImageViewResource(
                R.id.widget_play,
                if (frame.isPlaying) R.drawable.ic_pause else R.drawable.ic_play,
            )
            setContentDescription(
                R.id.widget_frame,
                if (track == null) {
                    context.getString(R.string.widget_idle_title)
                } else {
                    context.getString(R.string.widget_frame_description, track.title, track.artist)
                },
            )
        }
        manager.partiallyUpdateAppWidget(widgetId, views)
    }

    private fun shouldTick(context: Context): Boolean {
        if (SessionRepository.track.value?.isPlaying != true) return false
        val manager = AppWidgetManager.getInstance(context)
        if (manager.getAppWidgetIds(widgetComponent(context)).isEmpty()) return false
        val power = context.getSystemService(PowerManager::class.java)
        return power.isInteractive
    }

    private fun syncTick(context: Context) {
        if (shouldTick(context)) {
            if (!ticking) {
                ticking = true
                handler.removeCallbacks(tick)
                handler.postDelayed(tick, TICK_MS)
            }
        } else {
            stop()
        }
    }
}
