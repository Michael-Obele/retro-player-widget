# Retro Player rebuild: working folder

This is the standalone working repo for the Retro Player rebuild, kept next to AI-Plans in `~/Documents/GitHub/retro-player-widget`. The plan was copied here from `AI-Plans/plans/retro-player-widget/` and extended.

## Layout

| Path | What it is |
| --- | --- |
| [plan/](./plan/README.md) | The complete plan, copied from `AI-Plans/plans/retro-player-widget/` and extended with implementation notes and design improvements |
| `android/` | The Kotlin Android project, scaffolded and ready for M1 and M2 |

## Start here

1. Read [plan/README.md](./plan/README.md) for the summary.
2. Read [plan/implementation-notes.md](./plan/implementation-notes.md) for the code concepts you will meet first.
3. Read [plan/design-improvements.md](./plan/design-improvements.md) for where the rebuild is better than the original on purpose.
4. Open `android/` in Android Studio and run the app, or use the commands below.

## Commands

```bash
cd android
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n com.michaelobele.retroplayer/.ui.MainActivity
```

The Android SDK is at `/home/node/Android/Sdk`, the JDK at `/opt/android-studio/jbr`, and the Gradle 8.14.3 distribution is already cached, so the wrapper should not need to download anything.
