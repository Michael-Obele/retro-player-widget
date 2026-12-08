---
title: "B-Sider Rebuild: decisions, risks and open questions"
status: draft
owner: "@Michael-Obele"
tags: [android, decisions, risks, scope]
estimated_time: "reference, read in 15 minutes"
prototype: false
---

[Back to README](./README.md)

# Decisions

Each decision lists the alternatives, the reason, and the trade-off we accept.

## D1. Stack: Kotlin + Views

- **Alternatives:** Capacitor + Svelte; Kotlin + Compose; hybrid Kotlin widget + Svelte UI; Flutter or React Native.
- **Reason:** The product is `AppWidgetProvider`, `RemoteViews`, `NotificationListenerService` and `MediaController`. A WebView cannot be a widget, and every other option still writes those parts in Kotlin. The original is Views + XML, so its layouts are a usable reference.
- **Trade-off:** More UI boilerplate and a language Michael does not use daily. Compose can be adopted later for in-app screens without touching the widget path.

## D2. One Gradle module `:app` at first

- **Alternatives:** Multi-module (`:core`, `:media`, `:render`, `:widget`, `:app`).
- **Reason:** One developer, one app, small code. Modules add build configuration and cross-module friction before there is a reason.
- **Trade-off:** The renderer is only a package boundary, enforced by review. Extract `:render` when a second consumer exists (for example the Svelte design lab's preview service, if it ever runs native).

## D3. One widget provider first, sized variants from options

- **Alternatives:** Recreate all seven providers immediately.
- **Reason:** The original's seven providers exist mainly for OEM cover screens and sizes. One provider that responds to `onAppWidgetOptionsChanged` covers full and wide on a normal home screen, and proves the architecture.
- **Trade-off:** Razr and Samsung cover screens may need separate providers later. That work is additive.

## D4. MVP scope

- **Alternatives:** Full parity first; or a smaller "one-deck demo".
- **Reason:** The MVP is the smallest build that feels like B-Sider: notification access, one deck, one widget with spinning reels and transport controls, one tape design, a basic full screen, and no billing or tour. Everything else is P1 or P2 in [feature-inventory.md](./feature-inventory.md).
- **Trade-off:** No easter eggs, presets, bench or unlock in the MVP. The plan keeps those in later milestones.

## D5. Render deck frames as bitmaps in-process, push with RemoteViews

- **Alternatives:** Pre-baked PNG frame sequences per deck; drawable-only RemoteViews with no bitmap; Glance.
- **Reason:** The original does bitmap compositing, and it is the only way to get wear, rust, stickers, album art and text on the tape while animating. Pre-baked frames would explode the APK (13 decks times frames times sizes). Glance is Compose for widgets and does not fit a bitmap cassette.
- **Trade-off:** Binder transaction limits and CPU cost. Mitigated by a render cache, partial RemoteViews updates, capped bitmap sizes and tick throttling.

## D6. Our own versioned deck JSON, not the original's file verbatim

- **Alternatives:** Reuse `walkman_look*.json` as-is.
- **Reason:** The original's schema is inferred and may change between versions. A `formatVersion` of our own lets us add fields without guessing.
- **Trade-off:** The original JSONs need a small conversion step in M0, and we lose any hidden fields we did not notice.

## D7. SharedPreferences for settings

- **Alternatives:** DataStore, Room, SQLite.
- **Reason:** Widget providers run in short-lived broadcasts and need synchronous reads. The original uses SharedPreferences. The data is small key-value config.
- **Trade-off:** No type safety and no transactions. Mitigated with a typed `Prefs` wrapper and `Set<String>` or JSON for multi-value keys.

## D8. Asset strategy depends on the distribution question

- **Alternatives:** Redraw all art from day one; extract the original art.
- **Reason:** A personal rebuild can extract the original's drawables, fonts and sounds. Anything published needs art we own or a licence.
- **Trade-off:** If the art is extracted now and the app is published later, the art has to be replaced at the end, which is the expensive part. Decide early (open question Q1).

## D9. Our own application id

- **Value:** `com.michaelobele.bsider` (following the existing `com.michaelobele.ikoro` convention).
- **Reason:** Never collide with the original, never inherit its PairIP or Play state.
- **Trade-off:** None, apart from choosing the name once.

## D10. Drop PairIP and Play licensing

- **Alternatives:** Add our own licence check.
- **Reason:** PairIP is protection around the original, not a feature. For a personal build there is nothing to protect. For a release, Play Billing plus our own server-side checks if needed.
- **Trade-off:** If the rebuild is published, it is trivially moddable. That is normal for a widget app.

## D11. Monetisation deferred

- **Alternatives:** Trial plus one-time unlock from the start, copied from the original's model.
- **Reason:** The original's SKUs (`sideb_unlock`, `sideb_unlock_flipside`) and its FlipSide cross-app entitlement belong to Dinoster and cannot be reused. A personal build does not need unlock at all.
- **Trade-off:** If the rebuild is released, billing and entitlement work lands late (M10), which is the right time anyway.

## D12. Media source: NotificationListenerService plus MediaSessionManager

- **Alternatives:** Read notification extras only; use `MediaSessionManager` alone.
- **Reason:** `getActiveSessions()` requires notification access anyway, and the `MediaController` gives metadata, artwork, playback state and transport controls in one API. Notification extras alone are inconsistent across players.
- **Trade-off:** The user must grant a special access permission, and some players publish poor metadata. Both are inherent to the product.

## D13. minSdk 31, targetSdk 36

- **Alternatives:** minSdk 26 for reach; minSdk 34 to avoid old behaviour.
- **Reason:** Match the original. Android 12 is the floor for the modern widget and PendingIntent behaviour the plan relies on, and the target device is a recent flip phone.
- **Trade-off:** Older phones cannot install it. Acceptable for a personal app.

## D14. Fonts: only OFL or own fonts in any distributed build

- **Reason:** The original carries 15 fonts, 10 with OFL licence files. OFL allows reuse with attribution. The rest need checking before any release.
- **Trade-off:** Some handwritten looks may need substitutes.

## D15 Testing: emulator first, real flip phone for cover screen gates

- **Reason:** The machine has the SDK, emulator and system images. Cover screen behaviour needs a real device.
- **Trade-off:** Some OEM quirks stay unverified until hardware is available.

# Risks

| Id | Risk | Likelihood | Impact | Mitigation |
| --- | --- | --- | --- | --- |
| R1 | Art volume makes full parity take months | High | High | Extract for personal use, MVP one deck, design lab, replace art only if publishing |
| R2 | RemoteViews binder limits break the animation | High | High | Render cache, partial updates, small bitmaps, 1 s default tick, measure transactions |
| R3 | OEM battery managers freeze the widget | High | Medium | Battery guidance flows, exemption request, last frame remains, restart on next broadcast |
| R4 | No cover screen device at hand for testing | Medium | High | Emulator widget sizes; borrow or buy a Flip or Razr before claiming cover screen support |
| R5 | Obfuscated original slows feature parity | Medium | Medium | JADX in M0, app strings and black-box comparison with the original on a device |
| R6 | Reusing commercial assets in a public build | Medium | High | D8 decision: personal only, or redraw before release |
| R7 | PairIP stops a patched original from running, tempting shortcuts | Medium | Medium | The plan is a rebuild, never a patch of the original |
| R8 | Scope creep across 13 decks, 25 tapes and easter eggs | High | High | MVP gate in [milestones.md](./milestones.md), priorities in the inventory |
| R9 | Process death stops the animation | Medium | Medium | The listener service keeps the process alive when access is granted; widget broadcasts re-init state |
| R10 | Player-specific metadata quirks | Medium | Medium | Test with local player, Spotify, YouTube Music; fallbacks for null metadata |
| R11 | Billing edge cases if released | Low | Medium | Pending, restore, account mismatch copy and tests in M10 |
| R12 | Non-OFL fonts in a release | Medium | Medium | Audit every font licence before any distribution |

# Open questions

- [ ] Q1: Is this personal only, or intended for Google Play? This decides the art and monetisation strategy.
- [ ] Q2: Which decks are in scope? All 13, or a first set of three?
- [ ] Q3: Can a personal build reuse the original's extracted drawables, sounds and fonts, or do we redraw from the start?
- [ ] Q4: Which physical devices do we test on? A Samsung Flip, a Motorola Razr, or only the emulator?
- [ ] Q5: Does the rebuild need the OCR sticker bench and online retail info lookups, or is that out of scope?
- [ ] Q6: Should the app stay fully offline (no metadata lookups), matching the privacy claim?
- [ ] Q7: Do we want the Svelte deck design lab, and when?
- [ ] Q8: Is unlock or trial needed at all, or is the app always unlocked?
- [ ] Q9: Do we keep the original's multi-deck tape carousel, or simplify to one deck and one tape?
- [ ] Q10: Is the full screen tour (SideBTour) worth rebuilding, or do we write our own shorter intro?

---

[Back to README](./README.md)
