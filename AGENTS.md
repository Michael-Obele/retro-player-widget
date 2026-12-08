# AGENTS.md

Living notes for agents working in this repo. Update it as facts are verified, not as they are assumed.

## What this repo is

A native Android cassette "now playing" widget, in Kotlin + Views.
The complete plan is in [`plan/`](./plan/README.md) (local only, gitignored). The app is in [`android/`](./android).

- The app never plays music. It observes other players through notification access
  (`NotificationListenerService` + `MediaSessionManager`), renders a cassette deck bitmap,
  and pushes it into a home-screen widget through `RemoteViews`.
- Application id: `com.michaelobele.retroplayer`.
- GitHub repo: `Michael-Obele/retro-player-widget`.
- Kotlin 2.2.20, AGP 8.13.0, minSdk 31, target/compile 36, Gradle 8.14.3 (wrapper, cached locally).

## Layout

| Path | What it is |
| --- | --- |
| `plan/` | The plan: architecture, milestones, decisions, feature inventory, research |
| `android/` | The Gradle project (`:app` only, by decision D2) |
| `android/app/src/main/java/com/michaelobele/retroplayer/` | `app`, `data`, `media`, `render`, `widget`, `ui`, `util` packages |
| `android/app/src/debug/` | Debug-only harnesses (fake media player, widget host, dev command receiver). Not shipped. |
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

Debug installs kill the app process, so every adb-driven scenario restarts the fake player.

## Release signing, versioning and CI

- `android/app/build.gradle.kts` reads signing from env vars (`ANDROID_KEYSTORE_PATH`,
  `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`) or from a local,
  gitignored `android/keystore.properties`; without signing material `assembleRelease` still
  produces `app-release-unsigned.apk`, so fresh machines and forks keep building.
- `.github/workflows/android.yml` runs on every push, on PRs and on dispatch: unit tests,
  then `assembleRelease`, then uploads the APK artifact (signed when the secrets exist).
- `.github/workflows/release-please.yml` runs on `main`: opens/updates the release PR, tags
  `vX.Y.Z`, writes `CHANGELOG.md`, and when a release is cut it also builds the signed APK
  and attaches it to the GitHub Release as `retro-player-<version>.apk`.
- Versioning: `version.txt` is the single source of truth. Gradle derives `versionName` from
  it and `versionCode = major*10000 + minor*100 + patch`. Never hardcode versions in Gradle.
- Bump rule (release-please, pre-1.0 config): every releasable commit is a PATCH, a commit
  with `!` is a MINOR (`bump-patch-for-minor-pre-major` + `bump-minor-pre-major`). Chore/docs
  commits do not cut a release. Revisit the rule at 1.0.
- GitHub secrets live behind `RELEASE-SECRETS.md` (gitignored). Its values may be wrapped in
  Markdown backticks; strip them before using a value.
- Merged PR branches are deleted automatically (`delete-branch-on-merge` repo setting).
- Verified locally: `assembleRelease` with the real keystore produces a signed
  `app-release.apk` (`apksigner verify`), versionCode 100 for 0.1.0.

## Emulator

- AVD: `ikoro` (android-36, x86_64, 1080x2400, density 420).
- Start: `$ANDROID_HOME/emulator/emulator -avd ikoro -no-snapshot-save -no-boot-anim -gpu swiftshader_indirect &`
  (software GPU is slower but `adb screencap` returns real pixels; with `-gpu auto` captures came back blank.)
- Keep the screen awake or `screencap` returns dimmed/black frames:
  `adb shell input keyevent KEYCODE_WAKEUP && adb shell svc power stayon true`
- Half-resolution override makes the software renderer usable and everything dp-identical:
  `adb shell wm size 540x1200 && adb shell wm density 210`
  (reset with `adb shell wm size reset && adb shell wm density reset`)

### Granting access from adb (verified)

```bash
# notification listener access (gateway permission for MediaSessionManager)
adb shell cmd notification allow_listener com.michaelobele.retroplayer/com.michaelobele.retroplayer.media.MediaListenerService
adb shell settings get secure enabled_notification_listeners   # verify

# let the debug widget host bind widgets without the launcher
adb shell appwidget grantbind --package com.michaelobele.retroplayer --user 0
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
- `debug.DevCommandReceiver` - exported receiver for adb-driven transport commands:
  `adb shell am broadcast -a com.michaelobele.retroplayer.DEV --es command PLAY_PAUSE \
     -n com.michaelobele.retroplayer/.debug.DevCommandReceiver`
  (`PLAY_PAUSE`, `NEXT`, `PREVIOUS`, `RENDER`).

Debug activities/receivers are `exported=true` on purpose; adb runs as the shell uid.

## Useful adb checks

```bash
adb shell dumpsys media_session | grep -A14 "FakePlayer com" | grep -E "state=|metadata"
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

- **Widget RemoteViews must inflate with framework views.** The first in-app widget host was an
  `AppCompatActivity`; AppCompat's inflater replaced `ImageView` with `AppCompatImageView`, and
  on API 36 `RemoteViews` refuses to invoke `setImageBitmap` on it ("can't use method with
  RemoteViews"). A launcher inflates with the framework inflater, so the harness now uses a
  plain `Activity` with a framework theme (`WidgetHostActivity`). Keep widget layouts to
  framework views (`ImageView`, `ImageButton`, `TextView`, `LinearLayout`, `FrameLayout`).
- **uiautomator cannot dump while the widget ticks**: a RemoteViews update every second means
  the accessibility idle state never settles ("ERROR: could not get idle state"). Pause
  playback (or the tick) first, then dump.
- `adb devices` shows nothing until the emulator finishes booting; it first appears as `offline`.
- `cmd notification allow_listener` takes the flattened `package/class` component.
- The widget receiver is `exported=false` (only the system sends it explicit broadcasts), while
  the listener service is `exported=true` guarded by `BIND_NOTIFICATION_LISTENER_SERVICE`.
- `PlaybackState` has no `duration`; duration comes from `MediaMetadata.METADATA_KEY_DURATION`.
- `screencap` PNGs are 1080x2400 unless `wm size` is overridden; double-check the size before
  cropping, and never crop a stale screenshot.
- We drive a `MediaController` from the widget receiver; if the token is dead the repository
  drops it and waits for the next session change instead of retrying in a loop.

## Renderer notes

- `DeckRenderer` composites: cached shell+wear base, moving reels/tape, cached content overlay
  (glass, label, sticker), then the live progress bar and finish pass.
- Wear uses `Random(seed)` from the deck id and size, so the same deck looks identical every
  frame and every launch.
- Reel motion is derived from the track position (constant tape speed => angular speed rises
  as the pack shrinks), never from a frame counter.
- The widget bitmap is capped at ~1 MP (`widgetSize`) because RemoteViews updates travel over
  the binder. A 4x2 widget at 420 dpi is roughly 656x289 px.
- `MainActivity` has a "Save preview PNG" button for the debug loop: it writes a 1280x640 render
  to `/sdcard/Android/data/com.michaelobele.retroplayer/files/preview.png` (adb pull it), which is
  how the cassette art was reviewed at full resolution.
