---
title: "B-Sider Rebuild: milestones"
status: draft
owner: "@Michael-Obele"
tags: [android, milestones, tasks, build]
estimated_time: "6-10 weeks for MVP, 3-5 months for parity"
prototype: false
---

[Back to README](./README.md)

# Milestones

Bite-sized tasks with a gate each. Do not start a milestone until the previous gate is met, and keep the evidence (screenshot, log, `dumpsys` output) with the milestone.

| Id | Milestone | Done when |
| --- | --- | --- |
| M0 | Evidence and inventory | `inventory.md` maps every pref, widget, deck and licence, and JADX can open the APK |
| M1 | Project skeleton | `./gradlew assembleDebug` installs and launches on the API 36 emulator |
| M2 | Media core | A debug screen shows the live track and can play, pause, skip and seek the real player |
| M3 | Deck model and renderer | One deck renders deterministically at 4x3 size under the 16 ms frame budget |
| M4 | Widget MVP | The home screen widget spins while playing, stops when paused, and its buttons control the player |
| M5 | Full screen | The full screen deck opens from the widget, matches its look, and exits cleanly |
| M6 | Deck Bench and Presets | A deck edit persists and the widget shows the new look after a restart |
| M7 | Tapes and labels | Retail and bootleg labels render for the same song, and tapes change on album change |
| M8 | Onboarding and settings | A fresh install reaches a working widget in under two minutes |
| M9 | Parity expansion | Every P1 item in the feature inventory is built or consciously cut |
| M10 | Monetisation (optional) | A test purchase unlocks, and restore works after reinstall |
| M11 | Polish and release | P2 items are done or cut, performance and accessibility pass, and a signed build installs |

## M0: Evidence and inventory

Goal: know the original before writing our code.

Tasks:

1. Extract the APK and keep the original safe.
2. Install JADX (CLI) so the DEX can be read as Java, and set up REA's Android tools if a `jadx-headless-mcp` jar is available.
3. Decode the manifest and resource table.
4. Dump smali for cross-checking.
5. Write `inventory.md`: pref files and keys, widget providers and their layouts, the 13 deck looks, the tape catalogue names, fonts and their licences, raw sounds, and the screens with their entry points.
6. Convert the original look JSONs to our `formatVersion` schema draft.

Commands (verified on this machine):

```bash
mkdir -p /tmp/opencode/b-sider/apk
unzip -o assets/Apks/B-Sider-v1.2.2.apk -d /tmp/opencode/b-sider/apk

BT=/home/node/Android/Sdk/build-tools/36.1.0
$BT/aapt2 dump xmltree --file AndroidManifest.xml assets/Apks/B-Sider-v1.2.2.apk
$BT/aapt2 dump resources assets/Apks/B-Sider-v1.2.2.apk > /tmp/opencode/b-sider/resources.txt

cd /tmp/opencode/b-sider
/opt/android-studio/jbr/bin/java -cp '/opt/android-studio/plugins/android/lib/*:/home/node/Android/Sdk/cmdline-tools/latest/lib/external/com/google/guava/guava/32.0.1-jre/guava-32.0.1-jre.jar:/home/node/Android/Sdk/cmdline-tools/latest/lib/external/com/beust/jcommander/1.78/jcommander-1.78.jar' com.android.tools.smali.baksmali.Main d classes.dex -o smali
```

Gate: `inventory.md` exists, every row cites a resource, class or pref name, and JADX opens the APK without errors.

## M1: Project skeleton

Goal: a real app that builds and runs.

Tasks: create the Android project in Android Studio (installed at `/opt/android-studio`) with no Compose activity, Kotlin, minSdk 31, target/compile 36, application id `com.michaelobele.bsider`. Add Material Components, core-ktx, lifecycle, and coroutines. Copy the OFL fonts with their licence files. Set up the theme, the app icon and a placeholder launcher activity. Add JUnit and a `debug` source set for test screens. Use the Gradle wrapper and pin a wrapper version that is already cached under `~/.gradle/wrapper/dists` (8.14.3 is present) so the build works offline.

```bash
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n com.michaelobele.bsider/.ui.MainActivity
```

Gate: the app installs and shows a themed empty screen on the API 36 emulator, and `./gradlew test` is green.

## M2: Media core

Goal: the app knows what is playing and can control it.

Tasks: `MediaListenerService` with the notification listener declaration; `SessionRepository` as the single observable state holder; active session pick rule; `MediaController.Callback` for metadata and playback state; position extrapolation; transport commands with error guards; ignored apps; a debug activity that lists sessions and shows the current track. Request notification access through `Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS` and detect the grant on resume.

Gate: with Spotify or a local player playing, the debug screen shows title, artist, album, artwork, position and play state, and every transport button works. Killing the player and starting another switches sessions without a crash.

## M3: Deck model and renderer

Goal: the cassette exists as a deterministic, fast bitmap.

Tasks: `DeckModel` and the JSON parser with `formatVersion`; layer list in draw order; base render cache; reel rotation and progress; tape label text with the font stack; wear and rust seeded per deck; album art and placeholder; LRU bitmap cache; a debug grid activity that renders many combinations at widget sizes.

Gate: a unit test renders the same input twice and gets identical pixels, and 100 frames at 4x3 xxhdpi average under 16 ms on the emulator. Changing only the progress value reuses the cached base.

## M4: Widget MVP

Goal: the product works on a home screen.

Tasks: one `NowPlayingWidgetProvider`; full and wide layouts from `onAppWidgetOptionsChanged`; `WidgetUpdater` with the tick state machine; partial `RemoteViews` updates per ImageView; `WidgetActionReceiver` with immutable `PendingIntent`s and unique request codes; lock state; a widget preview; no-op when no widget exists.

Gate: on the home screen the reels spin while music plays and stop within one tick after pause. Play, pause, next and previous work from the widget. Ten minutes of playing shows no `TransactionTooLargeException` and no `ANR` in logcat. `adb shell dumpsys appwidget` lists our provider and its ids.

## M5: Full screen

Goal: the deck at full size, and the bridge to the widget.

Tasks: `FullScreenActivity` with the renderer at screen size; tap outside to exit; basic gestures; one background (blur or solid); the same track state as the widget; shared element style transition optional.

Gate: opening from the widget shows the same deck and track, rotation does not crash, and back returns to the previous app with no leaked window.

## M6: Deck Bench and Presets

Goal: make it yours.

Tasks: `PresetsActivity` with a deck pager; a cog sheet with the settings entry points; `DeckBenchActivity` editing tint, body, wear, light and stickers with live preview; save, undo and reset; prefs round trip; the widget observes config changes.

Gate: change a deck's colour and wear, close the app, and the widget shows the new look. Undo restores the previous values. Reset returns to factory.

## M7: Tapes and labels

Goal: the tape system.

Tasks: tape catalogue with the first six designs; retail label (printed card) and bootleg label (handwritten card); J-card face; tape change rules (per song, per album, never); tape carousel numbers; favourites optional.

Gate: for one song, retail shows a printed label and bootleg shows handwriting. Playing a song from a different album inserts a new tape under the "per album" rule, and the same album keeps the tape.

## M8: Onboarding, setup and settings

Goal: a stranger can install it and get to a widget.

Tasks: `OnboardingActivity` with welcome, notification access, battery guidance, widget add; `SetupActivity` with per-OEM instructions; the settings sheet (vibration, sound level, update rate, simpler animation, moving title, draw wheels); about, privacy text and feedback; reinstall detection; "show intro again".

Gate: on a clean emulator install, a first-time user reaches a working widget in under two minutes without reading external docs. Denying notification access shows the explanation, not a crash.

## M9: Parity expansion

Goal: the P1 list is done.

Tasks: the remaining decks (all 13 or the agreed set), widget styles Classic, Purist, Player Assistant and DotMatrix, wide layouts, deck numbers, a second tape family, quick launch row, cover screen layouts and OEM guidance page, the full screen backgrounds.

Gate: every P1 row in [feature-inventory.md](./feature-inventory.md) is checked off or explicitly cut in [decisions.md](./decisions.md).

## M10: Monetisation (only if released)

Goal: trial and unlock, if Q1 says release.

Tasks: Play Billing 8 integration, trial start and end, one-time unlock, restore, pending and account mismatch states, a `TrialEndReceiver`, the unlock prefs, and a test track purchase.

Gate: a licence-test purchase unlocks the app, reinstall plus restore unlocks again, and a pending purchase shows the pending copy instead of a false unlock.

## M11: Polish and release

Goal: the app feels finished.

Tasks: deck sounds and haptics, the tour (ours, shorter), easter eggs and achievements, animation smoothing, accessibility pass (content descriptions, touch targets, font scaling), performance profile with `dumpsys gfxinfo`, release signing, a privacy statement, and final artwork replacement if publishing.

Gate: a signed release build installs on a physical device, the P2 list is done or cut, and the performance pass shows no dropped frames in a 10 minute session.

---

[Back to README](./README.md)
