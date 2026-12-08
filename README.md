# Retro Player Widget

A cassette "now playing" widget for Android. It does not play music - it watches
whatever player is already playing through notification access, draws the cassette
as a home-screen widget, and sends play, pause, next and previous back to that player.

- Spinning reels and a progress bar that follow the track
- Track and artist on a paper label, album art as a sticker on the deck
- Full and wide widget sizes
- No internet permission, no analytics, nothing leaves your device

## Build and run

The app lives in [`android/`](./android).

```bash
cd android
./gradlew test assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n com.michaelobele.retroplayer/.ui.MainActivity
```

Grant notification access when the app asks (it is the gateway permission for
reading media sessions), then add the widget from your home screen.

Release builds are signed when `android/keystore.properties` (or the
`ANDROID_KEYSTORE_*` env vars) is present; otherwise they build unsigned.

## Testing

Unit tests cover the pure rules (`./gradlew test`). The debug build ships a fake
media player and an in-app widget host so the whole pipeline can be exercised on
an emulator or device without a music app. See [AGENTS.md](./AGENTS.md) for the
adb recipes.

## Versioning

Versions live in [`version.txt`](./version.txt) and are bumped by
release-please from commit messages: everything is a patch, `!` marks a minor.

## License

[MIT](./LICENSE)
