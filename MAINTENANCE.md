# RetroVision Danmark — Maintenance guide

Build, signing, versioning and the release checklist: **`BUILD_GUIDE.md`**. Tests: **`TESTING.md`**.

## Rollback

See `BUILD_GUIDE.md` → Rollback. Data is kept: keys are never renamed, and newer data formats are read tolerantly.
If needed, restore a backup (below).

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
