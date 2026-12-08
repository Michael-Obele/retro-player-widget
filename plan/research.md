---
title: "B-Sider Rebuild: research and verified facts"
status: draft
owner: "@Michael-Obele"
tags: [android, research, apk, reverse-engineering, evidence]
estimated_time: "reference, read in 10 minutes"
prototype: false
---

[Back to README](./README.md)

# Research: what the APK actually says

Every row is a fact read from the shipped artifact. Where a fact comes from tooling output rather than the file itself, the tool is named. Facts that were not established are listed at the bottom instead of being guessed.

## The artifact

| Claim | Value | Source |
| --- | --- | --- |
| Path | `assets/Apks/B-Sider-v1.2.2.apk` | repo |
| Size | 53,930,109 bytes | REA `inspect_apk_signature` |
| SHA-256 | `498b1a7890b69a8f197b3724adc0ec7d228ff5b926d47901e006b9d961fdb8c8` | REA `inspect_apk_signature` |
| Entries | 2366 files | `unzip -l` |
| Package | `com.dinoster.sideb` | manifest via `aapt2 dump xmltree` |
| Version | versionName 1.2.2, versionCode 43 | manifest |
| SDK | minSdk 31, targetSdk 36, compileSdk 36 | manifest |
| Permissions | INTERNET, VIBRATE, ACCESS_NETWORK_STATE, BILLING, notification listener binding | manifest |

## Signing

| Claim | Value | Source |
| --- | --- | --- |
| Schemes | v2 and v3 present, v1 absent | REA `inspect_apk_signature` |
| Signers | one signer, certificate SHA-256 `1755fee8...003c16` | REA evidence `ev_851f...d7875` |
| Source stamp | present | REA |
| Self consistency | digests match the current bytes; no cryptographic authenticity verdict | REA limitations |

The signature facts only identify the exact bytes. They are not a trust or authenticity judgement.

## Build chain

| Claim | Value | Source |
| --- | --- | --- |
| Kotlin | 2.1.20 | `kotlin-tooling-metadata.json` |
| Gradle | 8.13 | `kotlin-tooling-metadata.json` |
| Android Gradle Plugin | 8.13.0 | `META-INF/com/android/build/gradle/app-metadata.properties` |
| Java | 17 (source and target compatibility) | `kotlin-tooling-metadata.json` |
| VCS metadata | none embedded | `META-INF/version-control-info.textproto` |

## Libraries and architecture (from the DEX)

| Claim | Value | Source |
| --- | --- | --- |
| UI toolkit | classic Views and XML, no Jetpack Compose | no `androidx/compose` descriptors in smali; manifest uses AppCompat themes and `CoreComponentFactory` |
| Media | platform `MediaSessionManager` + `MediaController`, no media3, no MediaSessionCompat | smali references |
| Storage | SharedPreferences only, no Room, no DataStore | smali references |
| Image loading | no Coil, Glide or Picasso | smali references |
| Networking | `HttpURLConnection` only, no OkHttp | smali references |
| Billing | Google Play Billing 8.0.0 | manifest metadata `com.google.android.play.billingclient.version` |
| OCR | ML Kit text recognition, model declared as a Play Services dependency | manifest metadata `com.google.mlkit.vision.DEPENDENCIES=ocr` |
| Protection | PairIP application wrapper and licence check | manifest `com.pairip.application.Application`, `com/pairip/licensecheck` classes |
| Native code | none | archive inventory has no `lib/*.so` |
| App class package | `com.example.flipwidgethost` (21 top-level classes) | DEX class list |

## The core mechanisms

| Claim | Evidence |
| --- | --- |
| The app reads now playing through notification access, not through its own player | `MediaListenerService extends NotificationListenerService`, `MediaSessionManager.getActiveSessions(ComponentName)` and `addOnActiveSessionsChangedListener` in its `onListenerConnected` |
| It controls playback through the media session | `MediaController.getTransportControls()` references across 48 smali files |
| Widget frames are bitmaps composed in-process | `RemoteViews.setImageViewBitmap` in 56 files; `NowPlayingWidgetProvider` and `WalkmanWidgetProvider` extend `AppWidgetProvider` |
| The deck art is layered from PNGs with runtime compositing | `FullScreenActivity` reads `sand/`, `assets/sand/index.txt` holds position and scale per layer, and rendered frames cache to `cacheDir/sand/rim_v6_d<N>_<key>.png` |
| Deck looks are data driven | `res/raw/walkman_look.json` and `walkman_look_d2..d13.json` carry tone, light, scratches, specks, smudges, dirt, art mode, deck tint, body rust and wear |
| FlipSide ownership unlocks a discount | `EntitlementProvider.query` checks `getCallingPackage()` is `com.dinoster.flipside` or `.demo`, then `PackageManager.hasSigningCertificate` against two SHA-256 certificate hashes, and returns `unlocked` and `purchase_time` |
| The app looks up album info from public music services | URL strings for Spotify oEmbed, Apple iTunes lookup and search, Deezer, SoundCloud oEmbed, Tidal embed, MusicBrainz |
| Settings are plain SharedPreferences | pref names include `onboarding`, `sideb_tour`, `sideb_setup`, `sideb_reinstall`, `unlock`, `trial_start` |

## Asset and layout weight

| Claim | Value | Source |
| --- | --- | --- |
| Code | `classes.dex` 2,678,072 bytes | archive |
| Resources table | `resources.arsc` 641,216 bytes | archive |
| App layouts | about 120, plus Material/AppCompat library layouts; 171 total under `res/layout` | resource table |
| Drawables | about 1600 app resource names, dominated by 1432 `walkman` cassette parts | resource table |
| Largest resource group | `res/drawable-nodpi` 29.6 MB | archive |
| Raw media | `res/raw` 17.1 MB (tour videos, ogg loops, PCM clicks, walkman look JSON) | archive |
| Fonts | 15 files, 10 with OFL licence text in `assets/licenses` | archive |
| Deck sand images | 17 PNGs plus `index.txt` in `assets/sand` | archive |

## Tooling used in this pass

- REA `inspect_apk_signature` for signing structure.
- Android SDK `aapt2 dump xmltree` and `aapt2 dump resources` for the manifest and resource table.
- `apkanalyzer dex packages` for the DEX package inventory.
- Baksmali 3.0.9 (from Android Studio's plugins) for smali, with Guava and JCommander from the SDK.
- A small stdlib Python binary XML reader for cross-checking the manifest.
- `unzip` for the archive inventory.

REA's Android code tools (`inspect_android_package`, `search_android_classes`, `inspect_android_method`) need a caller-supplied JADX MCP jar, and `decode_android_resources` needs apktool. Neither is installed on this machine, so those calls could not run. M0 of [milestones.md](./milestones.md) installs JADX so the next pass can read Java instead of smali.

## Not established

These remain unknown and must not be invented:

- The exact trial length and price. Strings interpolate them (`%1$d-day trial`, `Unlock for %1$s`), so they come from Play Billing at runtime.
- Whether widget animation is driven by the listener process only or also by alarms. The code uses `Handler.postDelayed` inside the provider helpers; runtime behaviour was not observed.
- Exact runtime behaviour on a specific Samsung or Motorola cover screen. No device was used in this pass.
- Whether the original's OCR is bundled or downloaded. The manifest declares it as a Play Services dependency.
- The app's public Play price and rating at a specific date. Search results describe the listing but were not treated as evidence.

---

[Back to README](./README.md)
