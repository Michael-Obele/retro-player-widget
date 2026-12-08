---
title: "B-Sider Rebuild: a cassette now-playing widget in Kotlin"
status: draft
owner: "@Michael-Obele"
tags: [android, kotlin, widget, music, reconstruction, reverse-engineering]
estimated_time: "6-10 weeks for a core-parity MVP, 3-5 months for full parity"
prototype: false
---

# B-Sider Rebuild

> Rebuild the B-Sider cassette "now playing" widget as our own native Android app in Kotlin, using the behaviour verified in B-Sider v1.2.2.

## Summary

B-Sider is a commercial Android app by Dinoster. It does not play music. It watches what another player is playing through notification access, draws an animated cassette deck as a home screen or cover screen widget, and sends play, pause, next and previous back to that player.

I reverse engineered `assets/Apks/B-Sider-v1.2.2.apk` (SHA-256 `498b1a78...fdb8c8`, 53.9 MB). The facts that shape this plan: package `com.dinoster.sideb`, versionCode 43, minSdk 31, targetSdk 36, Kotlin 2.1.20, Gradle 8.13 with AGP 8.13.0, classic Views and XML layouts, no Compose, no media3, no Room, no native `.so` libraries. It has 7 widget provider families, 13 deck designs, about 120 app layouts, about 1600 app drawables and 15 fonts. The core is a `NotificationListenerService` feeding `MediaSessionManager` and `MediaController`, and widget frames are bitmaps pushed through `RemoteViews.setImageViewBitmap`.

The stack question is settled by that evidence: **Kotlin with Views**. Capacitor plus Svelte cannot build this product, because a WebView cannot be a home screen widget and the notification listener and media controls are native services either way. The full comparison is in [stack-options.md](./stack-options.md). Svelte can still own a deck design lab, a small web editor that writes the deck JSON the app reads.

The honest catch: the code is the smaller half. About 30 MB of the APK is cassette artwork, 17 MB is audio and video, and the deck look system is a layered compositing engine with wear, rust, haze and stickers. A personal rebuild can reuse the extracted assets. Anything we publish needs our own art or a licence, and that is the long pole. PairIP and Play licensing are protection, not features, so our build drops them.

What is decided: Kotlin + Views, one widget provider first, data driven decks, SharedPreferences for widget-readable settings. What is open: how much of the original feature set is in scope, and whether this stays personal or becomes a Play release.

The decision needed now: pick the MVP scope (one deck, one widget, media, full screen, no unlock) or aim for parity from the start.

## What the agent will build

- [stack-options.md](./stack-options.md): every stack possibility with pros and cons, and why Kotlin + Views wins.
- [feature-inventory.md](./feature-inventory.md): what v1.2.2 actually does, with evidence and a parity priority for each feature.
- [implementation-notes.md](./implementation-notes.md): code concepts and short Kotlin snippets for the first things a builder implements.
- [design-improvements.md](./design-improvements.md): where the rebuild is better than the original on purpose, with how to prove each one.
- [research.md](./research.md): the verified facts about the APK, the libraries and the tooling, each with where it came from.
- [architecture.md](./architecture.md): modules, data model, the media pipeline, the deck renderer, the widget update loop and the failure modes.
- [decisions.md](./decisions.md): numbered decisions with the alternatives, the risks and the open questions.
- [milestones.md](./milestones.md): bite-sized build tasks M0 to M11, each with its gate.

## Document map

| Document | Open it when |
| --- | --- |
| [stack-options.md](./stack-options.md) | You are questioning Kotlin vs Capacitor + Svelte, or want the trade-offs in one place |
| [feature-inventory.md](./feature-inventory.md) | You need to know whether a feature exists in the original, or what is in MVP scope |
| [implementation-notes.md](./implementation-notes.md) | You are about to write the media service, the widget loop or the renderer, and want the concept and a snippet |
| [design-improvements.md](./design-improvements.md) | You want to know what we do better than the original, and how to prove it |
| [research.md](./research.md) | You need a verified fact about the APK, and how it was verified |
| [architecture.md](./architecture.md) | You are building the media layer, the renderer or the widgets |
| [decisions.md](./decisions.md) | You are asking why something was chosen, or what was rejected |
| [milestones.md](./milestones.md) | You are ready to build, and need the next task and its gate |

## Next steps

1. Read [stack-options.md](./stack-options.md) and disagree with the stack call now, not after M4.
2. Read [feature-inventory.md](./feature-inventory.md) and tick the MVP scope you want.
3. Do [M0](./milestones.md#m0-evidence-and-inventory): extract the APK, install JADX, and produce the settings and widget map.
4. Do [M1](./milestones.md#m1-project-skeleton): a Kotlin project that builds and installs on the Pixel emulator.
5. Do [M2](./milestones.md#m2-media-core): the listener service shows the current track in a debug screen.

---

Back to [project README](../README.md).
