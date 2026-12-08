---
title: "B-Sider Rebuild: design improvements over the original"
status: draft
owner: "@Michael-Obele"
tags: [android, design, improvements, quality]
estimated_time: "reference, read in 10 minutes"
prototype: false
---

[Back to README](./README.md)

# Where the rebuild is better on purpose

The goal is not a byte-for-byte clone. The goal is the same idea, done our way, with the mistakes we can see from the outside fixed. Each row states what the shipped APK does (observed), what we do instead, and why. Nothing here claims the original is bad; it is a mature, polished app. These are the places where a rebuild can be cleaner because it starts from a plan instead of from years of iteration.

| Area | Original (observed) | Rebuild | Why it is better |
| --- | --- | --- | --- |
| Widget surface duplication | 7 widget provider families and about 120 app layouts, with 13 decks times 8 layout variants | One provider first, with `RemoteViews` size mapping on Android 12+ and one canonical render size per cell size | Fewer manifest entries and layouts to keep in sync. New sizes are a mapping, not a new provider. |
| Code structure | Rendering, widget logic and services mixed across obfuscated helper packages | Strict layers: `render` never imports widget classes, `widget` never draws, `media` never touches UI | Testable pieces and a readable codebase. The renderer can run in a unit test with no emulator. |
| Concurrency | Handler callbacks and static mutable fields across helpers | Coroutines and `StateFlow` with lifecycle-aware collection, one tick source | Fewer races and leaks. State changes are observable and testable. |
| PendingIntent identity | Unique ids handled inside obfuscated code | Explicit request code scheme `widgetId * 100 + command.ordinal`, immutable flags | Correct by construction. No shared intents between widgets. |
| Privacy | Reads only media metadata, but does public metadata lookups (Spotify, Apple, Deezer, SoundCloud, Tidal, MusicBrainz) for retail info | Offline by default. No `INTERNET` permission in the MVP. Retail info is a later opt-in feature | The privacy claim stays literally true, and the app asks for one permission less. |
| App protection | PairIP wrapper plus Play licence check | None for a personal build; Play Billing only if released | Faster cold start, smaller APK, debuggable, no tamper wrapper to fight. |
| Visual language (in app) | View based Material styling | Material 3, dynamic colour, edge-to-edge, predictive back | Matches the platform of the target devices and looks current. Widget art stays the star. |
| Accessibility | Some labels; not audited | Content descriptions on every widget control, 48dp targets, font scale and contrast as a release gate | Usable with TalkBack and large text, which widgets usually fail at. |
| Battery behaviour | Tick based animation while playing, guidance for OEM killers | Tick only while playing, a widget exists and the screen is on. No wakelocks, no foreground service. Measured with `dumpsys batterystats` | The honest power story is enforced by code, not just promised in copy. |
| Localisation | HTML styled strings and inline markup in resources | Plain strings, plurals, no hardcoded text, RTL aware layouts | Translatable and accessible without editing code. |
| Deck format | Implicit schema in look JSONs | `formatVersion` plus unknown keys ignored | Old builds survive new deck files. |
| Widget config | Prefs shared across widgets | Per widget id keys plus cleanup in `onDeleted` | Deleting a widget does not leave stale config. |
| Player handling | Ignored apps list, quick launch row, last used player | Same, plus pin a player and keep a small per-app history | Predictable when several players fight, and one tap to the app you want. |
| Testability | No public test story | Unit tests for pure rules, golden render tests, instrumented widget tests | Regressions are caught before a device is needed. |
| Settings portability | Not observed | Export and import deck looks and settings as JSON | Moving to a new phone keeps your decks. |
| Build hygiene | Inferred from metadata only | Version catalog, release shrinking, no secrets in the repo, documented signing | Reproducible builds and no accidental keys. |

## What we deliberately do not change

These are scope guards, not improvements:

- **No Compose in the widget path.** `RemoteViews` stays classic Views. Compose is optional for in-app screens only.
- **No backend.** The app is local. No accounts, no sync, no analytics.
- **No AI features.** Nothing here needs a model.
- **No cross platform.** Android only, because the product is Android's widget and media APIs.
- **No new runtime.** No Flutter, no React Native, no WebView in the product.

## How to check an improvement is real

Each row should end with evidence, the same standard as the plan contract:

- A unit test or golden file for renderer and rules.
- A screenshot for the visual rows.
- `adb shell dumpsys appwidget` and `dumpsys batterystats` output for widget and battery rows.
- A permission list from the merged manifest for the privacy row.
