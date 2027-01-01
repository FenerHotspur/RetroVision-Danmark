# TESTING.md — tests and expected results

Rule: a test counts only if it was actually run and its output seen. Write "not tested" otherwise.

## 1. JVM unit tests (any computer with JDK 17, also in CI)
`./tools/run_tests.sh` compiles the Android-free classes with the tests in `tests/` and runs them.
| Test | Covers | Expected |
|---|---|---|
| `XmlTimeTest` | `XmlTime.parse` (XMLTV times) vs. the old `SimpleDateFormat` code, 200 010 times incl. DST and offsets | `diffs=0` |
| `TxtTest` | `Txt.tidy` (no stray "·" separators, collapsed whitespace) — cases seen on the TV | `fail=0` |
Final line: `ALL JVM TESTS PASSED`. New pure logic → new test in `tests/` + add it to `tools/run_tests.sh`.

## 2. CI (GitHub Actions, every push/PR to main)
`jvm-tests` → `android-build`: wrapper validation, debug + release build, lint (report artifact), version check
(build.gradle = _env.bat = MainActivity), dependency list. Must be green before merge.

## 2a. Android TV emulator in CI (`.github/workflows/tv-test.yml`, every push to `ai/**`)
- `tests/tv/tv_smoke.py`: start, 240 random keys, HOME and back, no crash.
- `tests/tv/tv_play.py` with `tests/tv/fake_plex.py`, a made-up Plex server with a six-minute test film: resume, panel, standby, winding, dropped line, next episode,
  skip intro, sound track, subtitles in Windows-1252, a tape, 12,000 channels. Screenshots are printed in the log as `PLAYSHEET` (base64 JPEG).
- Limits: says nothing about a real TV's decoder, sound or speed, nor about a real Plex. The test build is the release build with `-PrvTest` (debuggable, so the test can write settings).

## 2b. Signing check (before every release, also in CI)
`python3 tools/apk_cert.py <apk>` → must print the SHA-256 in `SIGNING_FINGERPRINT.txt`. Compare with the installed
copies: `scripts\43_hent_installeret_apk.bat` pulls them to `test\installed_<model>.apk`.

## 3. On-TV regression test (before every release)
Laptop: `scripts\20_regressionstest.bat` → `test\regression_result.txt`. Expected — every line PASS:
installation · opstart · fjernbetjening-server svarer · navigation gennem alle faner · kanal 499 Endeløs TV ·
kanalskift i 499 · temakanal 490 · VHS-butik · VHS-hylder ydelse p90 under 50 ms · filmkatalog-søgning ·
diagnostik /brain svarer · ingen nedbrud → `RESULTAT: ALT BESTAAET`. Screenshots `test\reg_*.png`.

Without the laptop scripts (any computer with adb): install the APK, open each sidebar category, play channel 499,
zap with CH+/CH−, open the VHS store, search "dracula" in the film catalogue, then
`adb logcat -b crash -d | grep sefblood` must be empty.

## 3b. Quick sound / Plex / Endless test (2.1, ~15 min)
`scripts\49_hurtig_test.bat`: builds, then per device **one after the other** (Chromecast first, Thomson second):
an AC3 Plex title from 971 s via `/t?m=plexplay` (transcode path on the Chromecast, direct on the Thomson), 4 min of
Endless TV, audio state every 30 s (`dumpsys audio` "state:started"), then the history check (backup before/after a
full restart). Output `test\q_<ip>*.txt`. Result 2026-12-17: both devices played with an active audio player in all
24 samples, no crash, history kept. `45`/`48` (2-hour run) still exist but must not run on both devices at once.

## 4. Performance (on the TV)
- `http://<tv>:8765/perf?reset`, use the app, then `/perf`: p50/p90/p99 onDraw per section. Budget p90 ≤ 50 ms on
  VHS shelves. `?deep` also lists which code requested each redraw.
- `scripts\32_perf2.bat` (cold/warm start, idle, rows, VHS, memory during/after playback) and
  `scripts\37_hvorfor.bat` (idle redraw sources). Compare with `PERFORMANCE_BASELINE.md`.
- Idle check: home screen untouched for 15 s should draw about 1 frame/s plus hero cross-fades (2.0.1: 48 frames).

## 5. Visual check
`scripts\34_design_skaerme.bat` → `test\d01..d14.png` (home, sidebar, rows, details, VHS, guide, player, zap).
Look for: overlapping or cut text, stray separators, focus not visible, anything off-screen.

## 6. Web version (docs/)
Headless Chrome scripts were used in 2.0 (playback reconnect, CORS message, text collisions at 1080p/4K/21:9/4:3);
re-run by serving `docs/` locally and opening it at 1920×1080. Never claim an M3U stream works in browsers
unless it was played: plain-http streams and streams without CORS cannot play on the HTTPS page.

## 59_endless_kontrol.bat (Chromecast, 22.12.2026)
Endless TV 499 is opened via `/t?m=act&s=endless`. Keys are sent over the app's own `/k?c=<code>`, because wireless adb
can drop after the install. Proof is read from `/log` ("endeløs: …" lines).
Result on the Chromecast:
- OK OK → "bliv her" on.
- ▶ → next programme.
- ◀ → back to the previous programme, resumed where it was left (Betty Blue 4516 s → 4547 s).
- OK OK → automatic change on again.
- No crash.

## 60–62 (Chromecast, 22.12.2026): the twelve extras
Passed: information bar, Dagens 5, Dansk kultur, own collection (made, shown, removed again), filter, English on/off,
Plex search in the store, ambient screensaver, night check started by hand, memory, no crash.
Not tested: the night check running by itself at 03:30, "I aften" on screen (19-04 only; its picks were read from the log),
"Se senere" with content (the list is empty on this profile), next-day change of the daily picks.

## 63-65 (Chromecast, 22.12.2026)
Passed: Yvonnes Video opened by remote through Mit bibliotek; Afspil on a Plex film, an episode and an archive film; Game of Thrones with 8 seasons / 73 episodes; Back out of the series to the same tape; background per tape; no crash.
Not tested: that a half-watched series opens at the right episode (Game of Thrones has no progress in Plex, so S1E1 was right).

## 2026-12-23, 2.4.0 on the Chromecast (scripts 67 and 66)
- VERIFIED ON DEVICE: regression 20 all passed, no crash; update keeps data; built = installed APK (SHA-256 a07456b5…c26968d), certificate matches. Yvonnes Video (Hjem, Film, YouTube, Min kassettesamling), VHS-butik, Systemstatus, Reparer nu with 115 values restored from backup and compared, safe mode after two forced crashes and back to normal, PIN question for Voksen 18+, teletext in both looks, guide, close question, search box, focus after playback, refused requests from other sites, 0 tokens in /log and /backup.
- TESTED (automatic): 60 cases in CoreTest, web_test.js 11/11 in Chrome with made-up data.
- NOT VERIFIED: contents of Voksen 18+, list of earlier searches, Rolige bevægelser, rewind screen, restore of a damaged setting, expired Plex login, night run, Thomson TV, real iPad.
