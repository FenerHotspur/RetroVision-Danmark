# RetroVision Danmark — Maintenance guide

## Build

Windows laptop, `scripts\1_build.bat` (uses the Android SDK/JDK bundled with Unity, Gradle 8.14.3, AGP 8.7.3).
Output: `release\RetroVisionDanmark-<version>.apk`, log in `test\build_log.txt`.
Version: `app/build.gradle` (`versionCode`, `versionName`), `scripts\_env.bat` (`VER`), the "Version" line in `MainActivity`.

## Install and test on the TV

1. On the TV: Settings → Developer options → Wireless debugging ON (pair once with the laptop).
2. `scripts\7_tv_kur.bat` — finds the TV by itself (mDNS), installs, starts.
3. `scripts\20_regressionstest.bat` — **run before every release.** Writes `test\regression_result.txt`;
   every line must say PASS. Screenshots in `test\reg_*.png`.

## Release

1. Bump version (three places above), build, run the regression test.
2. Copy the APK to `release/arkiv/`, commit and push (optionally also a GitHub release `v<version>`).
3. Update `CHANGELOG.md`.

## Rollback

Every version's APK is kept in `release/arkiv/` (and in git history). To go back: download the older APK and install it
with `adb install -r -d <apk>` (`-d` allows a lower version). Data is kept: keys are never renamed, and
newer data formats are read tolerantly. If needed, restore a backup (below).

## Backups

- Automatic: daily on the TV (Hunter), 10 kept, in the app's external files folder.
- Off the TV: `scripts\19_backup_til_pc.bat` copies the latest data to `backups\tv-data-<date>.json`.
- Restore: AI-kontrolrum → "Gendan backup" (keeps the current Plex login and YouTube key).
- A backup is written automatically before any data migration.

## Keeping it alive for years

- **No dependencies** beyond the Android SDK. When Google raises the minimum target SDK for TV apps,
  raise `compileSdk/targetSdk` in `app/build.gradle`, build, run the regression test.
- **YouTube**: if the Data API changes or is unavailable, DANISH TV keeps working on RSS; only the DK YOUTUBE
  discovery shelves pause. Each user needs their own free API key (Google Cloud project "RetroVision").
- **Plex**: uses only stable, documented endpoints (`/library/sections`, `/library/metadata`, the universal
  transcoder). If the server moves, log in again in Settings.
- **Low-power TVs**: the image cache adapts to the memory limit (1/6 of the heap, max 40 MB); the brain keeps
  its data in memory instead of re-reading it.
- **Crashes** are recorded (Diagnostik in the AI-kontrolrum, and `/brain`).
