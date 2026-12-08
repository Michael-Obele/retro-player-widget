---
title: "B-Sider Rebuild: architecture"
status: draft
owner: "@Michael-Obele"
tags: [android, kotlin, architecture, widget, renderer, media]
estimated_time: "reference, read in 25 minutes"
prototype: false
---

[Back to README](./README.md)

# Architecture of the rebuild

This file decides how the rebuilt app is put together: the modules, the data, the pipelines and the failure modes. It describes behaviour, not code. The original's smali is the reference for parity, but the rebuild is our own implementation with our own package name.

## Shape

One Android application, Kotlin, classic Views, Material Components. Single Gradle module `:app` at first; the renderer is kept in its own package so it can be extracted to `:render` later without moving classes across module boundaries.

```
com.<owner>.bsider
  app/        Application, manual dependency wiring, app constants
  data/       prefs, catalogues (decks, tapes), models, repository
  media/      MediaListenerService, SessionRepository, TrackSnapshot
  render/     DeckModel, DeckRenderer, LayerCompositor, TapeLabel, BitmapCache
  widget/     providers, WidgetUpdater, WidgetRenderer, WidgetActionReceiver
  ui/         MainActivity, OnboardingActivity, SetupActivity, PresetsActivity,
              DeckBenchActivity, FullScreenActivity, QuickLaunchActivity
  art/        fonts, text fitting, noise and wear helpers
```

Rules:

- The renderer never touches Android widget classes. It takes a `DeckConfig` and a `TrackSnapshot` and returns a `Bitmap`.
- The widget layer never contains drawing logic. It asks the renderer for frames and pushes them into RemoteViews.
- The media layer never touches UI. It publishes state through one observable repository.
- The UI layer observes the same repository as the widget, so the full screen and the widget always show the same track.

## Data model

| Type | Fields | Persisted |
| --- | --- | --- |
| `TrackSnapshot` | packageName, appLabel, mediaId, title, artist, album, artworkBitmap, durationMs, positionMs, isPlaying, speed, capturedAt | No, memory only |
| `PlayerSession` | packageName, appLabel, token, controller, lastActiveAt | No. The token is not stored. |
| `DeckLook` | id, name, tint, rust, wear, lightLevel, haze, scratches, specks, smudges, dirt, artMode, artOpacity, stickers | Yes, look JSON |
| `TapeLook` | id, name, designId, labelStyle, printedPalette, handFont, colors | Yes, catalogue |
| `WidgetConfig` | widgetId, style, deckId, tapeId, locked, showDeckNumbers, updateMs | Yes, prefs |
| `DeckCatalogEntry` | deckId, displayName, lookJsonAsset, layoutVariant | Bundled asset |

`TrackSnapshot.artworkBitmap` is decoded and scaled at capture time, never stored raw.

## Media pipeline

The app never plays audio. It observes and controls other players.

```mermaid
sequenceDiagram
    participant System
    participant Svc as MediaListenerService
    participant SM as MediaSessionManager
    participant Repo as SessionRepository
    participant Widget as WidgetUpdater
    System->>Svc: onListenerConnected
    Svc->>SM: addOnActiveSessionsChangedListener
    SM-->>Svc: List<MediaController>
    Svc->>Svc: pick active session
    Svc->>Svc: registerCallback(metadata, playback state)
    Svc->>Repo: publish TrackSnapshot
    Repo-->>Widget: state changed
    Widget->>Widget: re-render and push RemoteViews
    Widget->>Svc: command (play, pause, next, previous, seek)
    Svc->>Svc: controller.transportControls.<command>()
```

Rules:

- **Active session pick:** prefer a controller whose `PlaybackState.state` is playing or buffering; otherwise the most recently active one; never one in the ignored list; ties break on the last controlled package. Exactly one session is shown at a time.
- **Position:** from `PlaybackState.position` plus elapsed time while playing, refreshed on a tick. Do not trust the raw position between state changes.
- **Artwork:** `MediaMetadata` bitmap when present; otherwise a deterministic placeholder derived from the title hash.
- **Commands:** play, pause, play/pause toggle, next, previous, seek. Every call is wrapped because sessions die between a tap and the call.
- **Lifecycle:** all callbacks are unregistered in `onDestroy`. A null or dead token is dropped, never retried in a loop.
- **Privacy:** only metadata is read. Notification text is never read or logged. No network request leaves the device for track data.

## Deck renderer

The cassette is composed from layers, drawn in a fixed order, into a bitmap sized for the target surface.

| Stage | Input | Output |
| --- | --- | --- |
| 1. Resolve config | `DeckLook`, `TapeLook`, `TrackSnapshot`, target size, frame index | `RenderPlan` |
| 2. Static base | deck body, frame, glass, keys, tape shell | cached base bitmap per (deck, tape, size) |
| 3. Moving parts | reels rotation, tape hub, marquee offset, progress | drawn over a copy of the base |
| 4. Content | album art, title, artist, label text, stickers | drawn last on the tape/label areas |
| 5. Wear pass | rust, scratches, specks, smudges, haze, light | deterministic per deck seed, never random per frame |

Rules:

- **Determinism:** wear is seeded from `deckId`, so the same deck looks the same across frames. Never use `Random()` without a stored seed.
- **Caching:** an LRU cache keyed by deck, tape, album key, text, size and style. The static base is cached separately from the moving parts so a spin frame costs one reel draw, not a full composite.
- **Text:** use the app's font set. Fit by measuring, then shrinking, then marquee. Truncate only as a last resort.
- **Sizes:** the renderer works at one of a small set of canonical widths derived from the widget option sizes and the full screen size. Do not render at arbitrary pixel sizes.
- **Budget:** one frame must stay under about 16 ms for a 4x3 widget at xxhdpi on the target device, so the 200 ms mode is safe. The 1 s mode is the default.
- **Look JSON:** same schema idea as the original (`tone`, `body`, `deck`, `art`), but our own file format versioned with `formatVersion`. Unknown keys are ignored.

## Widget layer

| Concern | Decision |
| --- | --- |
| Providers | One `NowPlayingWidgetProvider` for MVP (full and wide via option sizes). More providers only when a real device needs them. |
| Update source | Media state changes, config changes, and a tick while playing. |
| Animation | A `Handler` tick in the app process schedules the next frame while playing and stops when paused. No alarms for animation. |
| RemoteViews | Standard views only: `FrameLayout`, `LinearLayout`, `ImageView`, `TextView`, `ProgressBar`, `Button`. No custom views. |
| Bitmap pushes | Update only the ImageViews that changed (`setImageViewBitmap` per id), never the whole tree. |
| Binder budget | A RemoteViews update is a binder transaction. Keep each bitmap small (target under 1 MP) and push at most a few per tick, or the transaction fails. |
| Clicks | One `WidgetActionReceiver` with explicit action strings and extras `widgetId` and `command`. `PendingIntent.getBroadcast` with `FLAG_IMMUTABLE` and a unique request code per widget and control. |
| Lock | When locked, the widget ignores config changes and shows a lock badge; a long press or corner tap unlocks if the user allows it. |
| Sizes | Read `OPTION_APPWIDGET_MIN_WIDTH`, `MAX_WIDTH`, `MIN_HEIGHT`, `MAX_HEIGHT` in `onAppWidgetOptionsChanged` and pick the layout variant. |
| Cover screen | Treated as a normal widget host with different sizes. No special API. OEM placement is the user's job. |

Widget update state machine:

```mermaid
stateDiagram-v2
    [*] --> Idle
    Idle --> Playing: media playing
    Playing --> Playing: tick (200 ms or 1 s)
    Playing --> Paused: media paused
    Paused --> Playing: media resumed
    Playing --> Idle: session gone
    Paused --> Idle: session gone
    Idle --> Playing: widget broadcast with fresh state
```

The tick runs only while a widget exists, something is playing, and the screen is on. Every tick checks those three conditions before scheduling the next one.

## In-app screens

| Screen | Job | Entry |
| --- | --- | --- |
| `MainActivity` | Router only. Decides onboarding, setup or presets. | Launcher |
| `OnboardingActivity` | Welcome, notification access, battery guidance, widget add. | First run |
| `SetupActivity` | Add the widget, per-OEM battery and autostart steps. | After onboarding, or from settings |
| `PresetsActivity` | The deck carousel, presets, the cog menu, the app quick launch strip. | Main |
| `DeckBenchActivity` | Edit deck colour, body, wear, stickers. Save, undo, reset. | Presets |
| `FullScreenActivity` | The big deck, backgrounds, gestures, queue on the back, easter eggs later. | Widget or presets |
| `QuickLaunchActivity` | Pick apps for the row. | Presets |
| `SettingsActivity` or a sheet | Vibration, sound, animation rate, simpler animation, moving title, privacy, about, feedback, rate. | Presets cog |

Navigation is explicit Intents. No navigation library: the graph is small and a library would be more configuration than code.

## Storage

SharedPreferences, one file per concern, because widgets need synchronous reads in a broadcast.

| File | Keys |
| --- | --- |
| `onboarding` | `done` |
| `setup` | `done`, `battery_asked`, `autostart_asked` |
| `tour` | `done`, `tour_for_install` (first install time guard) |
| `widgets` | `widget_<id>_style`, `_deck`, `_tape`, `_locked`, `_update_ms`, `_numbers` |
| `decks` | `deck_<id>_tint`, `_rust`, `_wear`, `_stickers`, `_light`, `_haze` |
| `tapes` | `tape_<id>_design`, `_label_style`, `_favourite` |
| `settings` | `vibration`, `sound_level`, `update_rate`, `simpler_animation`, `moving_title`, `draw_wheels` |
| `media` | `ignored_packages` (JSON array or a set), `last_package`, `quick_launch_apps` |
| `unlock` | `purchase_time`, `trial_start`, `unlocked` (only if released) |

Multi-value keys are stored as sets or JSON strings, never as ad-hoc comma joins.

## Failure modes

| Failure | Effect | Handling |
| --- | --- | --- |
| Notification access revoked | No track, widget stale | Detect on resume and in the service; show an in-app card and a widget badge that opens the onboarding step |
| Media session token dies | Command throws | Catch, drop the controller, re-acquire on the next session change |
| Multiple players fighting | Wrong app shown | Ignored list, playing-first pick rule, last-package tie break |
| Process killed by OEM battery manager | Reels freeze | Battery exemption guidance, last frame stays visible, re-init on the next widget broadcast |
| RemoteViews transaction too large | `Bitmap too large` or a silent update failure | Downsample art, update few ImageViews, cap bitmap bytes |
| Airplane mode or offline | No effect | Retail info lookups are optional and cached; the widget never needs the network |
| No album art | Blank tape | Deterministic placeholder from the title hash |
| Long title | Layout break | Measure, shrink, marquee, then ellipsize |
| Fold or rotation | Wrong widget variant | Re-read option sizes on configuration change |
| Billing pending or account mismatch (if released) | Unlock missing | Pending state copy, restore flow, clear account guidance |
| User has 10 widgets | Battery and binder pressure | Shared render cache, per-widget tick coalescing, stop ticks when no widget is visible |

## Testing

- **Unit:** renderer determinism (same input, same pixels), catalogue parsing, session pick rules, prefs round trips, text fitting.
- **Instrumented:** provider update with a fake repository, PendingIntent identity, option-size variants, service lifecycle with a fake MediaSession.
- **Manual device matrix:** Pixel emulator on API 31 and API 36; one Samsung Flip class device for the cover screen; one Motorola Razr if available.
- **Evidence for each gate:** a screenshot or screen recording plus `adb shell dumpsys appwidget` output, kept with the milestone.

## Build and run

The Android SDK lives at `/home/node/Android/Sdk` (platforms 35 to 37, build-tools 34 to 37, emulator and adb present). There is no standalone `gradle`, so the plan relies on the Gradle wrapper. Cached wrapper distributions exist under `~/.gradle/wrapper/dists` (8.11.1 and 8.14.3), so pin a wrapper version that is already cached to avoid a download.

```bash
# from the android project root
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n <applicationId>/.ui.MainActivity

# widget inspection while developing
adb shell dumpsys appwidget | grep -A 5 <applicationId>
```

Pin the application id to our own package, never `com.dinoster.sideb`.

---

[Back to README](./README.md)
