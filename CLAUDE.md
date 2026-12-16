# CLAUDE.md — RetroVision Danmark

Read this first. Short on purpose; details live in ARCHITECTURE.md, MAINTENANCE.md, KNOWN_ISSUES.md,
PERFORMANCE_BASELINE.md and LEARNING_LOG.md.

## What this is
Android TV app (plus a small web copy in `docs/`). **Plain Java, no third-party libraries, no Compose, no Kotlin.**
The whole menu is drawn by hand on one Canvas (`RetroView`, 1920×1080 design units). Package `dk.sefblood.retrovision`,
minSdk 24, target 34, AGP 8.7.3. Owner: SefBlood (writes Turkish; UI text is Danish).
Separate product from Holte Station / AntTube — never mix code, branding or settings.

## Protected — do not change without explicit permission
- The VHS/CRT filter and the cassette look (spines, covers, shelves). Refactors must give identical pixels.
- The four sidebar categories (Opdag · Se · Mit bibliotek · Mit RetroVision). New screens go inside them.
- Storage keys (see ARCHITECTURE.md). Never rename; add new ones. Secrets (`ptok`, `ytkey`, `tmdbkey`, `addons`)
  never leave the TV (excluded from `/backup`).
- No paid services, no torrent playback, no DRM/platform circumvention, no destructive Plex operations.

## Build and test loop (the only one that is real)
Builds run on the owner's laptop (Windows) — there is no Android SDK in the cloud workspace.
1. Edit in the workspace, `javac` syntax check (android classes are missing there; ignore "cannot find symbol").
2. Copy changed files to `C:\Users\Fener\Documents\Projelerim\RetroVisionDanmark` (device_commit_files).
3. Run a script in `scripts\` by double-clicking it in File Explorer (click-only access; **zoom on the row before
   double-clicking — rows move when files change; re-open the folder to refresh the list**).
   - `1_build.bat` → `test\build_log.txt` ("BUILD OK")
   - `20_regressionstest.bat` → `test\regression_result.txt` (12 checks incl. perf budget and catalog search)
   - `31_tv_maaling.bat` → `test\maaling.txt` (build, install, cold start ×3, gfxinfo + /perf per scenario)
   - `33_foer_efter.bat` → `test\perf2_<label>.txt` (2.0: before/after incl. warm start, zaps, playback memory, Let mode)
   - `22_tv_menu.bat`, `30_tv_katalog.bat` → screenshots `test\tv_*.png` (strip text before `\x89PNG`)
4. The TV: Thomson (MediaTek MT7632, 1.8 GB RAM, 4K panel, app renders 1920×1080), wireless debugging; scripts find
   the port via mDNS and try each one. Diagnostics on the TV: `http://<tv>:8765/log`, `/brain`, `/perf`, `/backup`.
5. Bump `app/build.gradle` (versionCode/Name), `scripts/_env.bat` VER and the "Version" string in MainActivity.
6. Commit to `FenerHotspur/RetroVision-Danmark`, copy the APK to `release/arkiv/` and `docs/`, send the APK in chat.

## Rules learned the hard way
- `JSONObject.optDouble(key)` returns NaN when missing — always pass a default.
- Anything drawn per frame must be cheap on the MT7632: cache text-heavy pieces as bitmaps (see `drawSpine`).
  Measure with `/perf` before and after; the regression budget is p90 onDraw ≤ 50 ms on the VHS shelves.
- Images: cards ask `Img.get(url, view, 480)`; only hero art is decoded large.
- Network never on the UI thread: use `async(...)`/`asyncRows(...)` or `Net.IO`.
- Plex can move IP (DHCP); `Plex.relocate()` finds it again — do not hard-code addresses.
- Report format to the owner (Turkish): Tamamlanan işler / Test sonucu / Kalan sorunlar / Oluşturulan APK / Benden gereken işlem.

## Skills in .claude/skills
`retrovision-tv-verify` (this project's build → TV → measure loop), `anr-audit-and-fix` and `android-profiler`
(Google, Apache-2.0), `security-audit` (liuyi0808/android-review, MIT). Compose/Kotlin skills were evaluated and
not installed: this app has no Compose or Kotlin.
