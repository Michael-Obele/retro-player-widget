---
title: "B-Sider Rebuild: stack options"
status: draft
owner: "@Michael-Obele"
tags: [android, kotlin, capacitor, svelte, widget, stack]
estimated_time: "read in 10 minutes"
prototype: false
---

[Back to README](./README.md)

# Stack options for the rebuild

This file answers one question: can B-Sider be rebuilt with Capacitor + Svelte, or does it have to be Kotlin? It lists every realistic option, what each one costs, and what the APK evidence says.

## The constraint that decides it

The product surface is Android system integration, not screens:

| Surface | Android mechanism | Can a WebView do it? |
| --- | --- | --- |
| Home screen and cover screen widget | `AppWidgetProvider` + `RemoteViews` | No. A widget is a RemoteViews tree rendered by the launcher. |
| Knowing what is playing | `NotificationListenerService` + `MediaSessionManager.getActiveSessions()` | No. Needs a bound system service. |
| Play, pause, next, previous | `MediaController.getTransportControls()` | No. Needs the media session token. |
| Animated reels every 200 ms to 1 s | Bitmap compositing pushed with `RemoteViews.setImageViewBitmap` | No. The widget cannot host a WebView. |
| Cover screen on flip phones | AppWidget placement plus OEM rules | No. |
| In-app screens (onboarding, bench, presets) | Activities and Views | Yes. This is the only part a WebView could own. |

The original confirms the shape: `MediaListenerService` extends `NotificationListenerService` and calls `getActiveSessions`, seven providers extend `AppWidgetProvider`, and 56 smali files touch `RemoteViews`.

## The options

### Option A: Capacitor + Svelte only

All UI in Svelte, packaged by Capacitor.

- **Pros:** Michael's favourite stack; TypeScript and Svelte everywhere; fast UI iteration; hot reload; huge web ecosystem; easy to hire for.
- **Cons:** No widgets, no notification listener, no media session control, no cover screen support. Those are the product. A Capacitor app here would be a settings screen for a widget that does not exist.
- **Verdict:** Not viable unless the idea changes to something else (a cassette themed player or visualiser inside a normal app window).

### Option B: Kotlin + Views (the original's architecture)

Activities, XML layouts, `AppWidgetProvider`, `NotificationListenerService`.

- **Pros:** Every API is first class. Best performance for a 200 ms widget animation. Matches the original's structure, so the smali evidence maps directly. Play Billing, ML Kit and package queries all have official guides. Smallest runtime. Works on cover screens.
- **Cons:** More UI boilerplate than Svelte. Kotlin is not Michael's daily language. Slower iteration on the many settings screens. `RemoteViews` has real limits (no custom views, no arbitrary animation) that must be designed around.
- **Verdict:** Recommended. This is what the plan assumes.

### Option C: Kotlin + Compose for in-app screens

Widgets stay `RemoteViews`; activities and settings screens use Jetpack Compose.

- **Pros:** Modern, concise in-app UI. Good previews. Still fully native.
- **Cons:** Two UI paradigms. Compose adds APK size and build time for screens that are mostly forms and lists. Glance (Compose for widgets) does not fit a bitmap-animated cassette.
- **Verdict:** A reasonable variant if you want nicer in-app screens. The plan stays on Views so the original's layouts are a usable reference, but switching activities to Compose later is contained.

### Option D: Hybrid, Kotlin widget core + Svelte in-app UI

Kotlin owns the widget, listener and renderer; a WebView (Capacitor or plain) owns the settings and bench screens.

- **Pros:** Svelte for the screens you iterate on most. Kotlin where it is forced.
- **Cons:** Two languages, a bridge, two renderers if the in-app deck preview must match the widget exactly, extra failure modes on process death, and a WebView in a widget-heavy process is fragile. The settings screens are the easy part, so the hybrid spends complexity where it buys least.
- **Verdict:** Possible, not recommended. If Svelte matters, see the design lab below.

### Option E: Flutter, React Native or Compose Multiplatform

- **Pros:** Cross platform UI, one language.
- **Cons:** The widget, listener and cover screen work is still native Kotlin. You pay for a big runtime and a second language to get nothing on the hardest surface. The app is Android only anyway.
- **Verdict:** No benefit.

## Where Svelte does belong

Two honest jobs, neither of them the app runtime:

1. **Deck design lab:** a small SvelteKit page that edits the deck look JSON (tone, wear, rust, stickers, tint) with a live preview, then exports the file the Kotlin renderer consumes. This keeps the creative tooling in Svelte without putting a WebView in the product.
2. **Marketing site or documentation:** if the rebuild is ever published.

## Decision

Kotlin + Views (Option B), recorded as D1 in [decisions.md](./decisions.md). This would change only if the rebuild drops widgets and becomes a normal in-app cassette player, which is a different product.

---

[Back to README](./README.md)
