---
title: "B-Sider Rebuild: feature inventory and parity matrix"
status: draft
owner: "@Michael-Obele"
tags: [android, kotlin, widget, features, parity]
estimated_time: "reference, read in 15 minutes"
prototype: false
---

[Back to README](./README.md)

# Feature inventory of B-Sider v1.2.2

Everything here is observed in the APK, not assumed. The "Evidence" column names the resource, string or class where the feature shows up, so a builder can re-check it.
Priority: **MVP** is needed for the rebuild to feel like B-Sider. **P1** makes it a daily usable app. **P2** is parity and delight. Priorities are decided in [decisions.md](./decisions.md#d4-mvp-scope).

## Widgets

| Feature | Evidence | Priority |
| --- | --- | --- |
| Full now playing widget (4x3) | `widget_now_playing`, `NowPlayingWidgetProvider` | MVP |
| Wide now playing widget (4x2) | `widget_now_playing_wide`, `WideNowPlayingWidgetProvider` | MVP |
| Home screen variants | `HomeNowPlayingWidgetProvider`, `HomeWideNowPlayingWidgetProvider` | P1 |
| Razr cover screen variants | `RazrNowPlayingWidgetProvider`, `RazrWideNowPlayingWidgetProvider` | P2 |
| Walkman widget with 13 deck layouts | `WalkmanWidgetProvider`, `widget_walkman_d2..d13` (8 variants each) | P1 |
| Widget locked state | `widget_locked`, `widget_locked_wide` | P1 |
| Widget preview | `widget_preview`, `widget_preview_wide`, `widget_preview_cover` | P2 |
| Widget styles: Classic, Player Assistant, Purist, DotMatrix | strings `Widget style`, `Player Assistant`, `Purist`, `DotMatrix` | P1 (Classic in MVP) |
| Animation update rate: 1 s, 200 ms, automatic | strings `How often the animation updates` | P1 |
| Simpler animation fallback | string `Simpler animation` | P2 |
| Title as a moving picture | string `Title as a moving picture` | P2 |
| Draw wheels into the picture | string `Draw the wheels into the picture` | P2 |
| Progress bar seek | string `Tap the progress bar to jump` | P1 |
| Transport controls (play, pause, next, previous) | `WidgetActionReceiver`, `MediaController.getTransportControls` | MVP |
| Album cover on the tape | string `Album cover as a sticker on the deck` | MVP |
| Marquee title on the tape | widgets show song title and artist | P1 |
| Cover screen add flow | `OnboardingActivity` cover screen steps | P2 |
| Deck carousel numbers | string `Deck carousel numbers` | P1 |

## Media

| Feature | Evidence | Priority |
| --- | --- | --- |
| Notification access gate | `MediaListenerService`, manifest `BIND_NOTIFICATION_LISTENER_SERVICE` | MVP |
| Active media session tracking | `MediaSessionManager.getActiveSessions` in `MediaListenerService` | MVP |
| Metadata: title, artist, album, artwork, duration | `MediaMetadata.getString`, `MediaController.getMetadata` | MVP |
| Playback state and position | `MediaController.getPlaybackState` | MVP |
| Ignored apps list | string `Ignored apps` | P1 |
| Supported players list | string `No supported players found` plus package queries in manifest | P2 |
| App quick launch row | `QuickLaunchActivity`, string `App Quick Launch` | P1 |
| Open the original player from the title | string `Tap the title to open the original player` | P1 |
| Queue on the back of the case | string `Tap the middle of the deck to see your queue` | P2 |
| No analytics, no backend | DEX has no app endpoint; only public metadata APIs | MVP (stay this way) |

## Decks, tapes and the Bench

| Feature | Evidence | Priority |
| --- | --- | --- |
| 13 deck designs | string `13(!) BODACIOUS decks`, `walkman_look_d2..d13.json` | P1 (one in MVP) |
| 25 tape designs | string `25 tapes` | P1 |
| Retail and Bootleg label modes | strings `Retail`, `Bootleg`, `Tape label` | P1 |
| J-Card look | string `J-Card look` | P2 |
| Tape change rules (per song, per album, never) | string `Tape changes` | P2 |
| Stickers on the deck | `StickerBenchActivity`, `sticker` drawables | P2 |
| Wear, rust, haze, light, smudges | `walkman_look*.json` tone and body fields | P1 (renderer capability) |
| Deck sound effects | `wm_click_*.pcm`, `wm_lid_open.pcm`, string `Sound effects` | P2 |
| Deck Bench editor (color, body, wear, stickers) | `StickerBenchActivity`, strings `Deck Bench` | P1 |
| Save, undo, reset one deck, reset all | strings `Reset deck`, `Undo changes`, `Danger zone` | P1 |
| Presets | `PresetsActivity`, string `Look Presets` | P1 |
| Favourites | string `Favorites only` | P2 |
| OCR on album art | ML Kit text recognition in DEX, `StickerBenchActivity` | P2 |
| Squeeze artwork | string `Squeeze artwork` | P2 |
| Retail info from streaming links | URL strings for Spotify, Apple, Deezer, SoundCloud, Tidal, MusicBrainz | P2 |

## Full screen

| Feature | Evidence | Priority |
| --- | --- | --- |
| Full screen deck | `FullScreenActivity`, `layout/fullscreen` resources | MVP (basic) |
| Backgrounds: blur, desk, beach, street, black | strings `Your home screen, blurred`, `A wooden desk`, `Beach`, `Street` | P1 |
| Critters (butterfly, spider) | `critter` drawables, strings | P2 |
| Easter eggs and achievements | strings `Easter eggs`, `ACHIEVEMENT UNLOCKED` | P2 |
| Bootlegger recording interaction | string `Bootleg session` | P2 |
| Export the deck as an image | `fs_export_sand` extra, `bakesand` extra in `MainActivity` | P2 |

## Onboarding, tour and settings

| Feature | Evidence | Priority |
| --- | --- | --- |
| Welcome and permission onboarding | `OnboardingActivity` | P1 (minimal in MVP) |
| Guided tour | `SideBTourActivity` (22k lines of smali) | P2 |
| Setup flow | `SideBSetupActivity` | P1 |
| Battery guidance, per OEM wording | strings `Keep the reels turning`, Xiaomi, Samsung sections | P1 |
| Autostart guidance | string `Xiaomi phones: turn on Autostart` | P2 |
| Vibration on taps | string `Vibration on taps` | P1 |
| Privacy explanation | string `B-Sider reads what's playing, nothing else` | P1 |
| Feedback email and rate prompts | strings `Send feedback or report a bug`, `Rate B-Sider` | P2 |
| "Show the intro again" | string | P2 |
| Reinstall detection | `sideb_reinstall` prefs | P2 |
| Animation lab for testers | string `Animation lab (for testers)` | P2 |

## Monetisation (original only)

| Feature | Evidence | Priority |
| --- | --- | --- |
| Trial then one time unlock | strings `TRIAL: %1$d DAYS LEFT`, `Unlock` | P2 (P1 if released) |
| Unlock SKUs `sideb_unlock`, `sideb_unlock_flipside` | strings and Billing code | P2 |
| FlipSide owner discount | `EntitlementProvider`, `hasSigningCertificate` | P2 |
| Restore and pending payment states | strings `PAYMENT PENDING`, restore copy | P2 |
| PairIP protection and Play licensing | `com.pairip.application.Application`, `licensecheck` | Not rebuilt (protection, not a feature) |

## Platform behaviour

| Feature | Evidence | Priority |
| --- | --- | --- |
| minSdk 31, targetSdk 36 | manifest | MVP |
| Foldable and cover screen layouts | `-land`, `-watch`, wide layouts, Razr providers | P2 |
| Battery optimisation exemption flow | `onResume` in `MainActivity` uses `PowerManager.isIgnoringBatteryOptimizations` | P1 |
| Android 12+ media session access | `MediaSessionManager` | MVP |

---

[Back to README](./README.md)
