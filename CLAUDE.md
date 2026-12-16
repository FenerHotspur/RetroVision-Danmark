# CLAUDE.md — RetroVision Danmark

**Read `AGENTS.md` first** — it holds all rules (protected areas, git workflow, coding rules, reporting format).
This file only adds what is specific to Claude. Claude is the project coordinator (`AI_MAINTENANCE.md`).

## Claude-specific: the owner's laptop and TV loop
There is no Android SDK in the cloud workspace; builds and TV tests run on the owner's laptop (Windows, Nitro 5).
1. Edit in the workspace clone of `FenerHotspur/RetroVision-Danmark`; run `./tools/run_tests.sh`; `javac` syntax
   checks of Android classes print "cannot find symbol" — ignore those.
2. Copy changed files to `C:\Users\Fener\Documents\Projelerim\RetroVisionDanmark` (device_commit_files; stage a file
   first and pass its mtime when overwriting).
3. Run a script in `scripts\` by double-clicking it in File Explorer (click-only access; **zoom on the row before
   double-clicking — rows move when files change; refresh the folder to see new files**).
   - `1_build.bat` → `test\build_log.txt` ("BUILD OK")
   - `20_regressionstest.bat` → `test\regression_result.txt` (12 checks incl. perf budget and catalog search)
   - `32_perf2.bat`, `37_hvorfor.bat` (redraw sources), `34_design_skaerme.bat` (screenshots `test\d*.png`,
     strip the text before `\x89PNG`), `41_chromecast.bat` (pair/install on the Chromecast).
4. Devices: Thomson TV (MediaTek MT7632, 1.8 GB, UI capped at 1080p by firmware; classic adb on port 5555) and
   Chromecast with Google TV 4K "sabrina" (paired over wireless debugging). Scripts find devices via mDNS.
   Diagnostics on the device: `http://<ip>:8765/log`, `/brain`, `/perf` (`?reset`, `?deep`), `/backup`.
5. Release steps: `BUILD_GUIDE.md` → Release. Send the APK in chat.

## Skills in .claude/skills
`retrovision-tv-verify` (build → TV → measure), `anr-audit-and-fix` and `android-profiler` (Google, Apache-2.0),
`security-audit` (liuyi0808/android-review, MIT). Compose/Kotlin skills are not installed: the app has neither.
