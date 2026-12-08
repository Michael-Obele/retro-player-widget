---
title: "B-Sider Rebuild: implementation notes and code concepts"
status: draft
owner: "@Michael-Obele"
tags: [android, kotlin, snippets, implementation]
estimated_time: "reference, read in 20 minutes"
prototype: false
---

[Back to README](./README.md)

# Implementation notes

This file is the bridge between the plan and the code. It gives the concept, the smallest useful snippet, and the trap, for each thing a builder will meet first. It is not a full implementation; the architecture file is the spec, this is the map.

## 1. Concepts to learn first

| Concept | Why it matters here | Where it bites |
| --- | --- | --- |
| `RemoteViews` | Widgets are built from it | Only a fixed set of views and methods are allowed |
| `AppWidgetProvider` lifecycle | `onUpdate`, `onAppWidgetOptionsChanged`, `onDeleted`, `onReceive` | `onUpdate` is not called on every change; you drive your own updates |
| `MediaSessionManager` / `MediaController` | Read and control other players | Session tokens die; metadata can be null |
| `PendingIntent` identity | Every widget button needs one | Two equal intents share a PendingIntent unless request codes differ |
| Binder transaction limits | Bitmap pushes to the launcher | One large bitmap per tick can throw `TransactionTooLargeException` |
| Bitmap memory | Widgets render many frames | Cache and downsample or you OOM

## 2. Gradle setup (already in the scaffold)

The project uses a version catalog so versions live in one file.

```toml
# gradle/libs.versions.toml
[versions]
agp = "8.13.0"
kotlin = "2.2.20"
coreKtx = "1.18.0"
```

```kotlin
// app/build.gradle.kts
android {
    namespace = "com.michaelobele.bsider"
    compileSdk = 36
    defaultConfig { minSdk = 31; targetSdk = 36 }
    buildFeatures { viewBinding = true }
}
```

Concept: `viewBinding` generates a typed binding class per layout, so `ActivityMainBinding.inflate(...)` replaces `findViewById`. The original used `findViewById`; binding is safer and shorter.

## 3. The manifest spine

```xml
<service
    android:name=".media.MediaListenerService"
    android:exported="true"
    android:permission="android.permission.BIND_NOTIFICATION_LISTENER_SERVICE">
    <intent-filter>
        <action android:name="android.service.notification.NotificationListenerService" />
    </intent-filter>
</service>

<receiver android:name=".widget.NowPlayingWidgetProvider" android:exported="false">
    <intent-filter>
        <action android:name="android.appwidget.action.APPWIDGET_UPDATE" />
    </intent-filter>
    <meta-data android:name="android.appwidget.provider"
        android:resource="@xml/now_playing_widget_info" />
</receiver>
```

Trap: the service is `exported="true"` because the system binds it, but the `BIND_NOTIFICATION_LISTENER_SERVICE` permission means only the system can. The widget receiver is `exported="false"` because only the system sends it explicit broadcasts.

## 4. Media listener and repository

```kotlin
class MediaListenerService : NotificationListenerService() {

    private val listener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        SessionRepository.onSessionsChanged(controllers.orEmpty())
    }

    override fun onListenerConnected() {
        val sessions = getSystemService(MediaSessionManager::class.java)
        val me = ComponentName(this, javaClass)
        sessions.addOnActiveSessionsChangedListener(listener, me)
        listener.onActiveSessionsChanged(sessions.getActiveSessions(me))
    }

    override fun onListenerDisconnected() {
        getSystemService(MediaSessionManager::class.java)
            .removeOnActiveSessionsChangedListener(listener)
    }
}
```

Concept: `SessionRepository` is a process singleton holding `MutableStateFlow<TrackSnapshot?>` and the current `MediaController`. Activities and the widget updater observe the flow; nothing else talks to the service.

Trap: keep the same listener instance for add and remove. A method reference creates a new object and `remove` silently does nothing.

## 5. Picking the active session

```kotlin
private val activeStates = setOf(
    PlaybackState.STATE_PLAYING,
    PlaybackState.STATE_BUFFERING,
)

fun pick(controllers: List<MediaController>, ignored: Set<String>): MediaController? =
    controllers
        .filter { it.packageName !in ignored }
        .maxWithOrNull(
            compareBy<MediaController> { it.playbackState?.state in activeStates }
                .thenBy { lastActiveAt[it.packageName] ?: 0L }
        )
```

Concept: playing wins, then most recently active. Traps: `playbackState` can be null; a paused player can still be the only one; two players can both claim to play, so the tie break must be deterministic. Add an ignored list early.

## 6. Position between callbacks

```kotlin
fun positionMs(state: PlaybackState?, nowElapsed: Long, durationMs: Long): Long {
    if (state == null) return 0
    val drift = if (state.state == PlaybackState.STATE_PLAYING)
        ((nowElapsed - state.lastPositionUpdateTime) * state.playbackSpeed).toLong()
    else 0L
    return (state.position + drift).coerceIn(0L, durationMs)
}
```

Concept: `PlaybackState.position` is a snapshot. While playing, extrapolate from `lastPositionUpdateTime` (which is `SystemClock.elapsedRealtime()`), and clamp to duration. Trap: `playbackSpeed` can be 0 or negative for podcast speed controls.

## 7. RemoteViews partial updates

```kotlin
val views = RemoteViews(context.packageName, R.layout.widget_now_playing)
views.setImageViewBitmap(R.id.widget_reel_left, frame.leftReel)
views.setImageViewBitmap(R.id.widget_reel_right, frame.rightReel)
views.setTextViewText(R.id.widget_title, track.title)
appWidgetManager.partiallyUpdateAppWidget(widgetId, views)
```

Concept: `partiallyUpdateAppWidget` merges only the views you set, so unchanged views are not re-sent. Trap: each bitmap is copied through the binder. Downsample album art to the display size before it enters RemoteViews, and push at most a few bitmaps per tick.

## 8. PendingIntent identity

```kotlin
enum class Command { PLAY_PAUSE, NEXT, PREVIOUS, OPEN_APP }

fun actionIntent(context: Context, widgetId: Int, command: Command): PendingIntent {
    val intent = Intent(context, WidgetActionReceiver::class.java)
        .setAction(ACTION_WIDGET_COMMAND)
        .putExtra(EXTRA_WIDGET_ID, widgetId)
        .putExtra(EXTRA_COMMAND, command.name)
    return PendingIntent.getBroadcast(
        context,
        widgetId * 100 + command.ordinal,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}
```

Concept: PendingIntent identity is (sender, requestCode, intent without extras). Two widgets with the same request code would share one PendingIntent and the wrong widget id. Trap: `FLAG_MUTABLE` is forbidden since Android 12 unless a system component fills in extras; we never need it.

## 9. The tick loop

```kotlin
private val tick = Runnable {
    if (!shouldTick()) return@Runnable
    renderAndPush()
    handler.postDelayed(this.tick, tickMs)
}

private fun shouldTick(): Boolean =
    SessionRepository.track.value?.isPlaying == true &&
        appWidgetManager.getAppWidgetIds(component).isNotEmpty() &&
        powerManager.isInteractive
```

Concept: one tick source, checked every frame. Always `removeCallbacks` before posting, and stop on pause, no widget, or screen off. No wakelocks, no alarms for animation. Trap: a `Handler` dies with the process; the widget must re-render from a broadcast after a restart, and that is acceptable.

## 10. Render cache and determinism

```kotlin
data class RenderKey(
    val deckId: String,
    val tapeId: String,
    val albumKey: Int,
    val title: String,
    val width: Int,
    val height: Int,
    val style: Int,
)

val seed = (deckId.hashCode().toLong() shl 32) or wearLevel.toLong()
val noise = Random(seed)
```

Concept: the static base (deck body, frame, glass) is cached per key; only reels, marquee and progress are redrawn per frame. Wear uses a seeded `Random`, so the same deck looks identical every frame and every launch. Trap: `Random()` without a seed makes the deck flicker.

## 11. Deck look JSON

Our own format, versioned, inspired by the original's fields but not copied verbatim.

```json
{
  "formatVersion": 1,
  "id": "chrome-c90",
  "name": "Chrome C90",
  "deck": { "tint": -1, "amount": 100 },
  "body": { "rust": 0, "wear": 0 },
  "tone": {
    "haze": 18,
    "lightLevel": 55,
    "scratches": { "level": 49, "variants": [1, 2, 3] },
    "specks": { "level": 16, "variants": [1, 2, 3] }
  },
  "art": { "mode": "difference", "opacity": 100 },
  "layers": ["body", "frame", "glass", "keys", "tape", "label", "art", "stickers"]
}
```

Concept: a catalogue of these files is read once at startup into `DeckCatalog`. Unknown keys are ignored so old builds do not crash on new files.

## 12. Typed prefs

```kotlin
class Prefs(context: Context) {
    private val p = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var vibration: Boolean
        get() = p.getBoolean("vibration", true)
        set(value) = p.edit().putBoolean("vibration", value).apply()
}
```

Concept: one typed accessor per key hides string keys and defaults. Traps: `apply()` is async (fine for widgets), `commit()` blocks; sets returned by `getStringSet` must not be mutated.

## 13. Tests worth writing first

```kotlin
@Test
fun pickPrefersThePlayingSession() {
    val spotify = fakeController("com.spotify.music", PLAYING)
    val youtube = fakeController("com.google.android.youtube", PAUSED)
    assertEquals(spotify, pick(listOf(youtube, spotify), ignored = emptySet()))
}
```

Concept: the pure rules (session pick, position math, text fitting, render cache keys) are unit tested without Android. The widget and service get a small number of instrumented tests with fakes. The renderer gets golden tests: render twice, compare, and store one PNG per deck and style.

## 14. adb commands that answer real questions

```bash
# who is playing right now
adb shell dumpsys media_session | grep -E "package=|state=" | head -40

# what widgets exist and when they updated
adb shell dumpsys appwidget | grep -A 8 com.michaelobele.bsider

# did the user grant the listener
adb shell settings get secure enabled_notification_listeners

# memory of the widget process
adb shell dumpsys meminfo com.michaelobele.bsider
```

## 15. Reading order for a new builder

1. `plan/architecture.md`, sections Shape, Media pipeline, Widget layer.
2. This file, sections 4 to 9.
3. `plan/milestones.md`, M2 and M4.
4. The scaffold: `android/app/src/main/AndroidManifest.xml`, then `MainActivity`, `MediaListenerService`, `NowPlayingWidgetProvider`.
