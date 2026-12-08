# Getting Retro Player Widget onto F-Droid

Research notes, not yet acted on. Sources are at the bottom.

## What F-Droid needs from the app

1. **A public source repo with a FOSS licence file.** The GitHub repo is private today and
   there is no `LICENSE` file. Both are blockers: the repo must be public and a recognised
   licence (GPL-3.0, Apache-2.0, MIT, ...) must be added. The licence choice is the owner's.
2. **Only FOSS dependencies and build tools.** We use AndroidX + Material Components
   (Apache-2.0) and the Android SDK/Gradle. No Google Play Services, Firebase, Crashlytics or
   analytics. The app has no `INTERNET` permission, so it has no Anti-Features at all.
3. **No proprietary assets.** Code-drawn art and system fonts are fine. Reusing the original
   B-Sider artwork, fonts or sounds would be a copyright/anti-feature problem - one more
   reason the rebuild stays our own.
4. **A `versionName`/`versionCode` F-Droid can read.** Our version lives in `version.txt`
   and is applied by Gradle, and F-Droid does not run Gradle to discover versions, so the
   recipe must use `UpdateCheckData` pointed at `version.txt` (regex).
5. **Tags for every release.** release-please creates `vX.Y.Z` tags, which is exactly what
   `UpdateCheckMode: Tags` wants.
6. **Fastlane metadata in the repo** (`fastlane/metadata/android/en-US/...`):
   `short_description.txt`, `full_description.txt`, `images/icon.png`,
   `images/phoneScreenshots/*.png`, and `changelogs/<versionCode>.txt` for every release.

## The fdroiddata recipe (sketch)

```yaml
Categories:
  - Multimedia
License: GPL-3.0-only            # whatever we choose
SourceCode: https://github.com/Michael-Obele/retro-player-widget
IssueTracker: https://github.com/Michael-Obele/retro-player-widget/issues
RepoType: git
Repo: https://github.com/Michael-Obele/retro-player-widget.git

Builds:
  - versionName: 0.1.0
    versionCode: 100
    commit: v0.1.0
    subdir: android
    gradle:
      - assembleRelease
    # our signing config is optional, so F-Droid builds an unsigned APK fine

AutoUpdateMode: Version
UpdateCheckMode: Tags
UpdateCheckData: version.txt||(\d+\.\d+\.\d+)
CurrentVersion: 0.1.0
CurrentVersionCode: 100
```

`versionCode` is derived as `major*10000 + minor*100 + patch`, so it always rises with the
version file.

## Signing question

By default F-Droid signs its own builds with an F-Droid key, which means users cannot switch
between the GitHub APK and the F-Droid one without uninstalling. For a new app F-Droid
recommends reproducible builds: they rebuild our tag, compare it with our signed APK, and
publish our signature (`AllowedAPKSigningKeys` + `Binaries`). Our APK is signed by us, so this
is the better path and should be decided before the first F-Droid release.

Known reproducibility traps that apply to us (from F-Droid's docs):
- use `apksigner` from build-tools 34 for signature copying (>= 35 produces unverifiable APKs);
- R8 optimisations and the resource shrinker can be non-deterministic (both are enabled in
  our release build);
- `android:versionCode` in the manifest must match the recipe.

## Other notes

- F-Droid prefers apps that have been public for 3+ months (or that have users or an author
  with other F-Droid apps), so going public is also a timing decision.
- Submission is a merge request to `fdroiddata` on GitLab, with a `New App` label.
- We can test the metadata locally with the fdroidserver build container, or with the
  GitLab CI on a fork of `fdroiddata`.
- The app id (`com.michaelobele.bsider`) is what F-Droid keys everything on; the repo name
  (`retro-player-widget`) does not matter to them. If the app id is renamed later, do it
  before the first F-Droid release.

## Checklist before we can submit

- [ ] Decide and add a LICENSE
- [ ] Make the GitHub repo public
- [ ] Fastlane metadata + screenshots
- [ ] A tagged release (v0.1.0)
- [ ] Decide: F-Droid-signed or reproducible (our signature)
- [ ] Fork fdroiddata, add `metadata/com.michaelobele.bsider.yml`, open the MR

## Sources

- Submitting to F-Droid quick start: https://f-droid.org/en/docs/Submitting_to-F-Droid_Quick_Start_Guide/
- Inclusion policy: https://f-droid.org/en/docs/Inclusion_Policy/
- Reproducible builds: https://f-droid.org/en/docs/Reproducible_Builds/
- Build metadata reference: https://f-droid.org/en/docs/Build_Metadata_Reference/
- Description, graphics and screenshots: https://f-droid.org/en/docs/All_About_Descriptions_Graphics_and_Screenshots/
