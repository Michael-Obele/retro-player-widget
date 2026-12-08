# AGENTS.md

Living notes for agents working in this repo. Update it as facts are verified, not as they are assumed.

## What this repo is

A native Android rebuild of the Retro Player cassette "now playing" widget, in Kotlin + Views.
The complete plan is in [`plan/`](./plan/README.md). The app is in [`android/`](./android).

- The app never plays music. It observes other players through notification access
  (`NotificationListenerService` + `MediaSessionManager`), renders a cassette deck bitmap,
  and pushes it into a home-screen widget through `RemoteViews`.
- Application id: `com.michaelobele.retroplayer`. Never `com.example.original` (the original).
- Kotlin 2.2.20, AGP 8.13.0, minSdk 31, target/compile 36, Gradle 8.14.3 (wrapper, cached locally).

## Layout

| Path | What it is |
| --- | --- |
| `plan/` | The plan: architecture, milestones, decisions, feature inventory, research |
| `android/` | The Gradle project (`:app` only, by decision D2) |
| `android/app/src/main/java/com/michaelobele/retroplayer/` | `app`, `data`, `media`, `render`, `widget`, `ui`, `util` packages |
| `android/app/src/debug/` | Debug-only harnesses (fake media player, widget host). Not shipped. |
| `android/app/src/test/` | JVM unit tests for pure rules |

## Build, install, run

```bash
cd android
./gradlew test assembleDebug          # unit tests + APK
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n com.michaelobele.retroplayer/.ui.MainActivity
```

The Android SDK is at `/home/node/Android/Sdk` (`local.properties`), the JDK at
`/opt/android-studio/jbr`. Do not create a new Gradle wrapper version; 8.14.3 is cached and
the build must stay offline-capable.

## Emulator

- AVD: `ikoro` (android-36, x86_64, 1080x2400, density 420).
- Start: `$ANDROID_HOME/emulator/emulator -avd ikoro -no-snapshot-save -no-boot-anim &`
- Wait for boot: `adb wait-for-device shell 'while [[ -z $(getprop sys.boot_completed) ]]; do sleep 1; done'`

### Granting access from adb (verified)

```bash
# notification listener access (gateway permission for MediaSessionManager)
adb shell cmd notification allow_listener com.michaelobele.retroplayer/com.michaelobele.retroplayer.media.MediaListenerService
adb shell settings get secure enabled_notification_listeners   # verify

# let the debug widget host bind widgets without the launcher
adb shell appwidget grantbind --package com.michaelobele.retroplayer --user current
```

`appwidget grantbind` is the only appwidget shell command (AOSP `AppWidget.java`); it grants
the bind permission, it does not create widget instances. Widget instances are created by a
host: the launcher, or the debug `WidgetHostActivity` (an `AppWidgetHost`).

## Testing without a music app

The emulator has no player and no media files. The debug build ships:

- `debug.FakePlayerActivity` - a real `MediaSession` with metadata, generated artwork,
  playback state, a media notification and transport callbacks. It is a genuine session,
  so the app's listener, repository, renderer and widget controls are exercised end to end.
- `debug.WidgetHostActivity` - hosts the now-playing widget in-app via `AppWidgetHost`
  after `appwidget grantbind`, so provider updates, ticks and button `PendingIntent`s can
  be tested without dragging a widget onto the launcher.

## Useful adb checks

```bash
adb shell dumpsys media_session | grep -E "package=|state=" | head -40   # who is playing
adb shell dumpsys appwidget | grep -A 8 com.michaelobele.retroplayer         # widget instances
adb shell dumpsys meminfo com.michaelobele.retroplayer                       # process memory
adb logcat -d | grep -Ei "TransactionTooLarge|ANR in com.michaelobele|FATAL EXCEPTION"
```

## Conventions

- Comments: 1-3 lines, explain why, never narrate the next line.
- Pure rules (session pick, position math, reel geometry, request codes) live in plain Kotlin
  objects and get JVM unit tests. Android drawing and RemoteViews get verified on the emulator.
- One `Handler` tick source for widget animation, checked against three conditions: playing,
  a widget exists, screen on. No alarms, no wakelocks.
- `PendingIntent`s are `FLAG_IMMUTABLE`, with request code `widgetId * 100 + command.ordinal`.
- Commits are Conventional Commits (subject <= 50 chars) with no AI attribution.

## Gotchas learned so far

- `adb devices` shows nothing until the emulator finishes booting; it first appears as `offline`.
- `cmd notification allow_listener` takes the flattened `package/class` component.
- The widget receiver is `exported=false` (only the system sends it explicit broadcasts), while
  the listener service is `exported=true` guarded by `BIND_NOTIFICATION_LISTENER_SERVICE`.
