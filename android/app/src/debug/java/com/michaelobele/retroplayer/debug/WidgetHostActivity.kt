package com.michaelobele.retroplayer.debug

import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import com.michaelobele.retroplayer.widget.NowPlayingWidgetProvider

/**
 * Hosts the real widget inside the app so provider updates, the tick loop and button
 * PendingIntents can be tested without dragging a widget onto the launcher.
 * Requires: adb shell appwidget grantbind --package com.michaelobele.retroplayer --user current
 *
 * It extends the framework [Activity] on purpose: AppCompat's inflater substitutes
 * AppCompatImageView, which RemoteViews refuses to call setImageBitmap on (API 36).
 * Launchers inflate widget layouts with the framework inflater, so this mirrors them.
 */
class WidgetHostActivity : Activity() {

    private lateinit var host: AppWidgetHost
    private lateinit var status: TextView
    private lateinit var container: LinearLayout
    private val widgetIds = mutableListOf<Int>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        host = AppWidgetHost(this, HOST_ID)
        status = TextView(this).apply {
            textSize = 14f
            setPadding(0, 0, 0, dp(12))
        }
        container = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(48), dp(16), dp(16))
            addView(status)
            addView(container)
        })

        val manager = AppWidgetManager.getInstance(this)
        val provider = ComponentName(this, NowPlayingWidgetProvider::class.java)
        val sizes = listOf(dp(160), dp(240))
        sizes.forEach { height ->
            val widgetId = host.allocateAppWidgetId()
            if (manager.bindAppWidgetIdIfAllowed(widgetId, provider)) {
                widgetIds += widgetId
                container.addView(
                    host.createView(this, widgetId, manager.getAppWidgetInfo(widgetId)).apply {
                        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, height)
                            .apply { bottomMargin = dp(16) }
                    },
                )
            } else {
                host.deleteAppWidgetId(widgetId)
            }
        }
        status.text = if (widgetIds.isNotEmpty()) {
            "Hosting widget ids $widgetIds. The deck below is the real RemoteViews."
        } else {
            "Bind not allowed. Run:\nadb shell appwidget grantbind --package $packageName --user current"
        }
        status.typeface = Typeface.MONOSPACE
    }

    override fun onStart() {
        super.onStart()
        host.startListening()
    }

    override fun onStop() {
        host.stopListening()
        super.onStop()
    }

    override fun onDestroy() {
        widgetIds.forEach { host.deleteAppWidgetId(it) }
        super.onDestroy()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private companion object {
        const val HOST_ID = 1024
    }
}
