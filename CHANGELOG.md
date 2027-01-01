# Changelog — RetroVision Danmark

## 2.5.0 — not released (2027-01-01), tested on an Android TV 14 emulator, not yet on the Chromecast
Work under the surface first: playback that keeps its place whatever happens.
### Fixed
- Coming back to a film after standby, or after a dropped line, started it where it was first opened. It continues where it was.
- A film that lost its connection gave up or jumped back. It is opened again at the same place, three times (1, 3 and 7 s), before an error is shown; OK then tries again from there.
- The place in a film was saved only on pause and exit. Now every 30 seconds, here and in Plex.
- Playlists with thousands of channels could not be handed to the player (Android's 1 MB limit). Tested with 12,000.
- After a film the menu greeted you with the screen saver.
- A settings or assistant panel paused the film for good; it goes on when the panel closes.
- Danish letters in subtitle files saved as Windows-1252.
- Play waited in line behind slow shelves; the player has its own threads, and a shelf waiting for a retry no longer holds one.
- Long titles ran out of the picture in the player. The description on the home screen touched the buttons. Episode shelves piled up.
- Android's player now and then ignored the jump to the saved place and played from the start. The place is checked and the jump repeated.
### New
- Timeline: press or hold ◀ ▶, faster the longer it is held, one jump when let go, Back regrets. Time left and when it ends. Plex's own thumbnails when the server has made them.
- Next episode: a card at the end credits (or the last 20 s), starts after 12 s. OK = now, Back = stay. Asks after three hours without a key. Off in settings and in the player's menu.
- "Spring intro over" where Plex knows the intro.
- Sound language, subtitle size and timing in the player's menu (MENU).
- The system knows what is playing (media session), for Assistant, the TV's own remote and headphones. The play key on a card plays it.
- Tapes start with the recorder's blue screen, label and counter while they load, settle with a little tracking noise, and tear while winding. Off with "Rolige bevægelser". The VHS/CRT filter is unchanged.
- Watched mark (✓) from Plex; favourites have a heart. A series opens at the episode to watch now.
- TalkBack: what is in focus in the menu and in Yvonnes Video is spoken. Not tried with TalkBack yet.
### Lighter
- HOME or standby gives back the decoder, the network and the Plex conversion. A paused film lets the TV's screen saver in after 5 minutes.
- The overlay isn't redrawn while a film just plays (it was, twice a second). Tapes give back in-between pictures at once and share the case picture.
### Web
- The page fits phone screens. Letters with tails (p, g) were cut off in big titles.

## Unreleased — new icon (2026-12-24)
- New launcher icon, TV banner and web icons, drawn as vector and exported from the owner's icon set. The old files are in the history at commit `e8f9d62`.
- No new APK yet: it has to be built and signed on the owner's laptop.
- Not tested on a TV yet. The banner now shows the whole name; the old one was cut off at the right edge.
## Web 2.4.1 — 2026-12-23
- Phones: the page was wider than the screen and cut off at both sides (size was read from `innerWidth`). Now it fits, also after turning the phone. The TV app is unchanged (2.4.0).

## 2.4.0 — 2026-12-23
### Tapes
- Every tape is now photorealistic: rental case, cassette with reels and handwritten label, home tapes and wooden shelves are own 3D models rendered in Blender (`art/vhs`). Film artwork is printed into them in its own shape; stills and video pictures get the shop's own sleeve with the title. Yvonnes Video, VHS-butik, rewind screen and web version.
- Archive films get their real poster in Yvonnes Video too (Wikipedia). Catalogue posters are no longer cropped.
### Voksen 18+
- Mit bibliotek → Voksen 18+: films from the own Plex library with an erotic genre or X rating, or in an own Plex collection called 18+/Voksen/Erotik. PIN every time, not in child profiles, leaves no trace on the shared shelves. Never shows anything animated, for families or about minors.
- One exploitation film about a child is removed from all archive shelves (app and web).
### Health and recovery
- Mit RetroVision → Systemstatus: nine parts with states, events, "Reparer nu". Safe mode after two crashes at start. Damaged settings come back from backup. Backups are restored and compared every night. See docs/SELF_HEALING_SYSTEM.md.
- Plex away: fails at once instead of waiting 8 s, saved lists are shown, shelves retry by themselves, expired login says so.
### Security
- Logins in channel addresses could be read in /log and /backup on the home network. They are masked now, and requests from other web sites are refused.
### Remote and comfort
- Teletext works with the Chromecast remote (▲ ▼ OK), has a modern look on page 800, and says that it isn't DR's. The guide says where each plan comes from.
- Earlier searches, "Rolige bevægelser", question before closing, holding OK or Back counts once, no video twice on one screen.

## 2.3.0 — 2026-12-22 · Yvonnes Video, cinema look, faster (tested on the Chromecast)
Includes everything from the unreleased 2.2 work (amber cinema design, fewer dropped frames on the home screen).

### Yvonnes Video store (ai/claude/design-2.2)
- Yvonnes Video moved into Mit bibliotek. Real shelves for every tab, recommendations, search, the cassette room (REC catalogue tapes with rename, sort and remove, duplicate guard, kept after restart), REC animation, filled boards, perf fix (label cache). See YVONNES_VIDEO_STORE_FINAL_REPORT.md.

### YouTube variety + Endless TV controls
- DK YouTube categories: picks now go through Variety (channel first, channel cooldown, title history, exploration).
  The old pick was a random one of the top 20, which meant the same few big channels.
- Endless TV:
  - Pausing no longer eats the programme. Before, the auto change fired right after resuming.
  - OK while the info bar is up toggles "bliv her" (automatic change off, remembered).
  - ◀ goes back to the previous programme, where you left it; pressing it again goes back and forth.
  - The info bar shows the controls and the hold state.
- tests/VarietyTest: DK YouTube ranking simulation (same channel within 3 picks 384 → 0, channels in 30 picks 4 → 24).

### twelve extras (22.12.2026)
- Pictures: 60 MB disk cache, failed covers retried after a minute (before: gone until restart), smaller memory use while the player is open.
- Home: shelves are kept when returning from the player instead of being emptied and fetched again. New shelves: Dagens 5 opdagelser, I aften (19-04), Dansk kultur.
- Information bar at the top of Hjem (weather with measuring time, DR Kultur, Good News Network, each with source and date). Own small view, so the big screen is not redrawn. Off in settings.
- Yvonnes Video: the big VHS box stands upright (it had four uneven corners). Own collections, filter, search in the whole Plex library, place kept when shelves update.
- Se senere: favourites and REC tapes sorted by ikke startet / i gang / åbnet før.
- Ambient screensaver from Plex artwork (only titles with a rating, none rated for adults); the old one is the fallback.
- English for menu, shelves and buttons (`L.java`); longer texts are still Danish.
- Natkontrol (`NightJob`): once a night all sources are tried; report under AI-kontrolrum. Live channels that fail twice rest and come back by themselves.

### Yvonnes Video: living background, seasons (22.12.2026)
- The wall takes the picture of the selected tape (soft, dark, 0.5 s fade) when the focus rests for 260 ms.
- Series open season shelves inside the store. Before, "Afspil" on a series added the episodes to the hidden home screen, so nothing seemed to happen.
- Back goes one step at a time: buttons, shelf, series, header.
- Empty boards get rental cases.
- Smoother: box texts are worked out once per tape and cut in one measuring pass (was up to 127 ms), new rows are collected into one refill while the focus rests (was ~86 ms each).

### Web version (GitHub Pages) for PC, tablet and phone
- Same look as the TV app: cinema home with side menu, information bar (weather and what RetroVision sends now), Yvonnes Video with tapes, seasons, REC cards, collections, filter, search and living background, Se senere, daily and evening picks, English.
- Keyboard, mouse and touch. The page fills tablets and phones instead of leaving black bars. "Biograf-layout: FRA" gives the classic look.
- Not on the web, because a browser can't: Danish YouTube shelves and Endless TV with YouTube, DR/Good News lines in the bar, the night check. Live channels that only send http or block browsers don't play. The lists live in each browser and are not shared with the TV.

Verified: regression 20 all passed on the Chromecast (2.3.0 / versionCode 30, installed as an update, data kept), APK SHA-256 4fae805f...c9fb7dfa, certificate bbecf482...7115f431. Web: tests/web_test.js in Chrome with test data. Not tested on the Thomson TV.

## 2.1.0 — 2026-12-17 · variety, sound and Plex transcode fixes (tested on both devices)
- **Endless TV variety** (`Variety.java`, new history key `ehistg`): picks a channel first, then a title; a channel
  rests for min(12, channels/2) picks; 20 % exploration toward the least-shown channels. Simulation (30 channels,
  20 × 400 picks, `tests/VarietyTest.java`): distinct channels per 20 picks 16.0 → 18.2, same channel within 3 picks
  8.3 → 0.0, top-4 share 24.4 % → 18.3 %. On the devices: the last 13 (Thomson) and 10 (Chromecast) segments came
  from 13/13 and 10/10 different channels; 300 / 131 history entries, no repeat.
- **Sound** (`AudioGuard.java`): the app now holds audio focus itself, logs every focus change ("lyd: …") and asks
  again after a loss (not while YouTube's own player has it); the YouTube player is unmuted and checked after 3 s.
  Plex audio the device cannot decode (here: AC3 on the Chromecast, which has no AC3 decoder) is converted to AAC by
  Plex while the picture is copied.
- **Plex transcode start fixed** (found in the device test, proven in the Plex server log): with `&offset=` Plex
  sends one blank segment per skipped second, and MediaPlayer never got prepared (Andor from 971 s: nothing after
  20 s, the segment was skipped). Now the stream opens from 0 and the app seeks after prepare: prepared in 2.1 s,
  picture in 3.5 s, sound playing for 2 min (Chromecast). Leftover transcode sessions are stopped when we leave them
  ("PLEX omkodning stoppet"); a rejected `X-Plex-Client-Profile-Extra` was removed.
- **Crash fixed** (Chromecast 00:55, `IllegalStateException` in Android's own `VideoView.onPrepared` when two
  segments start 5 s apart): exactly this framework race is caught and the player moves on to the next segment;
  every other exception still crashes as before (`Stats.guardLooper`).
- Plex response times in `/log` ("PLEX <ms> ms <KB> KB <path>", token removed) and a 2-min memo for library lists.
  Measured: Thomson median 70 ms (largest list 1.1 MB in 1.2 s), Chromecast median 389 ms; direct play start
  (prepared / picture) Thomson 2.0–3.0 s / 2.9–5.6 s, Chromecast 2.3–3.1 s / 3.2–4.7 s.
- Test tools: `/t?m=plexplay&s=<id>:<sec>` (play one exact Plex title from scripts), scripts 44–49,
  `tools/analyze_longtest.py`.
- Verified 2026-12-17 01:56: BUILD OK, regression ALT BESTAAET (12/12), APK SHA-256 4defb7b7…75fd17a4 signed with
  the known certificate (bbecf482…7115f431), installed as an update (no uninstall, data kept) on the Thomson TV and
  the Chromecast: versionName 2.1.0 / versionCode 28. Endless history (`ehist`, `ehistg`) survived force-stops.

## 2.0.2 — 2026-12-16 · lifetime preservation & multi-AI collaboration
- GitHub Actions CI on every push/PR: JVM unit tests, Gradle wrapper validation, debug + release build, lint report,
  version-consistency check (build.gradle = _env.bat = MainActivity), dependency list, APK artifacts (90 days).
  First run green in 2 min 18 s. Release workflow on tags `v*` attaches a CI-built APK.
- Dependabot (weekly; GitHub Actions + Gradle, majors ignored). Its first PRs: Actions bumped to checkout v7,
  setup-java v6, upload-artifact v7, gradle/actions v6 (all passed CI); AGP 9.5.3 failed CI and Gradle 9.9.4 was not
  really tested — both closed with an explanation (ROADMAP "Toolchain plan").
- Gradle wrapper (`gradle-wrapper.jar` + properties, 8.14.3) committed so the build is reproducible anywhere.
- Optional owner signing in CI (`RV_KEYSTORE_B64` secret); keystores are git-ignored.
- `Txt` (pure Java) holds the text clean-up from 2.0.1; `tests/` + `tools/run_tests.sh` test the real classes.
- New docs: AGENTS.md (rules for all AI agents), AI_MAINTENANCE.md (Claude/ChatGPT/Gemini workflow, branches
  `ai/<agent>/<topic>`), GEMINI.md, BUILD_GUIDE.md, TESTING.md, ROADMAP.md, TROUBLESHOOTING.md; README rewritten;
  PR template; CODEOWNERS; branch ruleset for `main` (PR + green CI, no force-push, no deletion) prepared in
  `.github/rulesets/protect-main.json` — the owner imports it once (the API is blocked from Claude's session).
- Chromecast with Google TV 4K added as a test device (paired, 2.0.1 installed, measured); same 1080p UI cap.
- Scripts: `41_chromecast.bat` (pair + install), `42_frigiv_test.bat` (build → regression → install on all devices).
- **Release status (2026-12-16 23:45):** merged to `main` (#7, #10). Verified APK = `release/arkiv/RetroVisionDanmark-2.0.2.apk`
  (SHA-256 8317c9c2…f3c1a2, certificate bbecf482…7115f431 = `SIGNING_FINGERPRINT.txt`, byte-identical to the copies
  pulled from both devices). GitHub release `v2.0.2`, its git tag and the `main` ruleset are **not yet created**: Claude's
  session may not create releases, tags or rulesets (HTTP 403). The owner creates them (BUILD_GUIDE.md → Release).
- Verified 2026-12-16 23:20: laptop build BUILD OK; regression test ALT BESTAAET (12/12, run on the Chromecast);
  the same APK (SHA-256 8317c9c2…f3c1a2) installed on the Thomson TV and the Chromecast, both report
  versionName 2.0.2 / versionCode 27. Laptop source = this commit (checked file by file).

## 2.0.1 — 2026-12-16 · measured on the Thomson TV
- Idle redraw bug fixed: the cinema hero posted a new 1-s tick on every frame, so every frame scheduled another
  one and the home screen kept redrawing at ~27 fps doing nothing. One tick at a time now.
  TV, home idle 15 s: 377 frames → 48 frames (`37_hvorfor.bat`, reproduced twice).
- Text clean-up seen on TV screenshots: no stray separators ("Film · · 125 min" → "Film · 125 min", "· 87 min" → "87 min"),
  hero no longer repeats the meta line when a title has no description, tabs/space runs in feed titles collapsed
  (`RetroView.tidy`, `tools/TidyTest.java`), card second line 20 → 22 px, row titles drawn whole or not at all
  (no half-cut label at the screen edge), sidebar dims the screen behind more (0x70 → 0xA8).
- /perf: `?deep` also lists which code asked for each redraw (found the bug above); off by default.
- Scripts: `32`/`34` also find the TV over classic adb (`_adb._tcp`, port 5555) when TLS pairing fails.
- Display audit (TV): panel 3840×2160 physical, but the system runs with `wm size` override 1920×1080 at density 320,
  so every app — RetroView included — is composed at 1080p and scaled by the panel. RetroView itself draws at the
  real view size (scale = getWidth()/1920), so it would draw native 4K if the override were removed. Not changed:
  it is a system-wide TV setting.
- 2.0 on TV (perf2_2.0.txt): cold start 1309/1208/1181 ms (1.20 on 15.12: 1384/1352/1468), warm 104–125 ms,
  PSS menu 120 MB, after playback 218 MB, back in menu 171 MB.

## 2.0 — 2026-12-16 · performance & stability engine
- XMLTV guide: new `XmlTime` parser replaces two `SimpleDateFormat` objects per time (4 per programme).
  Same result on 200 010 test times incl. DST (`tools/XmlTimeTest.java`); 0.18 µs vs 2.0 µs per time on a desktop JVM.
- M3U playlist kept on disk (`cache/m3u`, file name is a hash, never the URL): < 30 min old → no network at start;
  network failure → last good copy with "(gemt kopi · offline)" instead of an empty list.
- Live TV reconnect: error, end of stream, 15 s stall or 25 s tune-in timeout → reopen the same channel up to 3 times
  (2/4/8 s) before the error screen. Logged on /log.
- Quality mode (Indstillinger → Billede & system → Ydelse): Fuld (default, identical pixels) · Balanceret
  (calmer theme/screensaver animation) · Let (rows snap, no glide/boot/theme animation, no menu scanlines).
  The player's CRT filter still follows only the user's CRT switch. Key `quality` (int). Test hook `/t?m=quality&s=0|1|2`.
- /perf also counts image loads, cache evictions and redraw requests (to find idle redraws).
- Web (docs/): hls.js recovers network (3x) and media (2x) errors, live reconnect 3x (2/4/8 s), 15 s stall watchdog,
  25 s tune-in timeout, honest CORS message. Service worker cache rv-2.0.
  Measured in headless Chrome with a local HLS stream: 6 s outage while tuning 1.3 = error after 1.2 s → 2.0 = playing
  after 9 s; dead channel 0.2 s → 14.5 s (3 retries); channel switch ~0.85 s both; page load ~110 ms, heap 4 MB.
- Scripts: `32_perf2.bat` (cold/warm start, idle, rows, VHS, trim-memory, channel 499 + zaps, 3 min playback memory),
  `33_foer_efter.bat` (measure installed → build → install → measure Fuld and Let).
- NOT yet verified on the Thomson TV (wireless debugging was off): Android numbers follow in PERFORMANCE_BASELINE.md.

## 1.20 — 2026-12-15 · measured performance + engineering baseline
- Spine bitmap cache: each VHS spine is drawn once to a bitmap and blitted (key built once per item). VHS store onDraw
  p50 103 → 3.6 ms, p90 131 → 16 ms on the Thomson TV; screenshots pixel-identical (mean diff 0.12/255).
- Image loads coalesce redraws (max one per 120 ms) instead of one full redraw per picture.
- New in-app frame meter (`Perf`, http://<tv>:8765/perf, `/perf?reset`): onDraw p50/p90/p99 and per-section times per tab.
- Regression test: +2 checks (VHS shelf perf budget p90 ≤ 50 ms, film-catalog search); fixed host bug
  (`192.168.1.` prefix was used instead of the TV's address); new `31_tv_maaling.bat` measurement script.
- Engineering docs: CLAUDE.md, KNOWN_ISSUES.md (+ roadmap), PERFORMANCE_BASELINE.md, LEARNING_LOG.md;
  project skills in `.claude/skills` (retrovision-tv-verify, anr-audit-and-fix, android-profiler, security-audit).

## 1.19 — 2026-12-15 · film catalog (Stremio/Nuvio addon protocol)
- New `Addons`: client for the open addon protocol (Stremio; Nuvio reads the same manifests): manifest, catalog
  (genre/search/skip), meta, stream, subtitles. Install/remove/test in Indstillinger → Tilføjelser or from the phone page.
  Only JSON is read; no addon code runs. Defaults: Cinemeta (catalogs + metadata, no key) and OpenSubtitles v3.
- VHS-butik: "Katalog" shelves as real tapes (Populære film/serier, Nye, Bedst bedømte, Gys, Komedie, Sci-fi, Action,
  Animation, Krimi); endless shelves (next page 8 tapes before the end, cached 6 h).
- Opening a catalog tape: description, cast, director, runtime, IMDb rating, then only legitimate ways to watch:
  the user's own Plex, a public-domain copy on archive.org, the official trailer, direct http(s) streams from addons
  the user installed. Torrent results are never used (counted and shown).
- Subtitles from subtitle addons in the player for anything opened from the catalog (Danish auto-selected).
- Global search and the phone page ("Søg film & serier", "Tilføj addon", "TMDB-nøgle") include the catalog.
- Optional TMDB (`Tmdb`): trending/top-rated shelves once the user enters a free key; the key is kept out of backups.
- Sidebar: Opdag → Filmkatalog, Mit RetroVision → Tilføjelser; sidebar jumps keep their row while slower shelves load.
- Overlay buttons slide sideways when there are many.
- New keys: `addons`, `tmdbkey` (both left out of backups). Regression test 10/10.

## 1.18 — 2026-12-15 · four-category sidebar
- Sidebar reduced to four categories that fold open when selected: Opdag (Hjem, Trending, Anbefalet, Dansk opdagelse),
  Se (Endeløs TV, Film, Serier, YouTube, Live TV, Børn, Musik, Dokumentar), Mit bibliotek (Plex-bibliotek, VHS-butik,
  Ønskeliste, Fortsæt med at se, Historik, Arkiv), Mit RetroVision (AI-hjernen, Personalisering, Dagens briefing,
  Systemstatus, Indstillinger). Profile and search are small controls at the top. Every earlier screen is still reachable.
- Entries open their screen at the right row (rows are found by title), so nothing is duplicated.
- Glass panel: blurred copy of the backdrop, deep-blue tint, thin rim, soft shadow; light pill for the focused item.
- Hero buttons: Afspil/Fortsæt, Mere info, Ønskeliste (+/✓), Næste; focused button white, others dark glass.
  Director shown on the right when Plex has it.
- Cards in the cinema layout: no gold frames; the focused card lifts with a shadow and light rim; "Trending i Danmark"
  numbered like a top chart. Taller rows so titles no longer touch the row below.
- Fix: card pictures are decoded small (480 px, RGB_565) and the image cache is larger, so rows no longer flash while pictures are dropped and reloaded.
- Fix: Plex finds its server again when the PC gets a new IP address from the router (local search, then plex.tv); saved picture addresses follow (key `pbase_prev`).
- New: real watch history (key `whist`, per profile, 60 titles, only after 45 s of watching), shown under Bibliotek.

## 1.17 — 2026-12-14 · Biograf layout
- New default layout: full-screen cinematic home screen (artwork, big title, meta, Play/Fortsæt, +, info, next,
  carousel dots, rows underneath) and a sliding deep-blue glass sidebar on the left (profile, clock, 15 sections).
- Remote: LEFT opens the sidebar, UP from the first row to the hero buttons, BACK to the top and then the sidebar.
- Home rows: Fortsæt med at se, Anbefalet til dig (Hjernen), Nyligt tilføjet, Trending i Danmark, Dansk YouTube nyt i dag,
  Endeløs TV-kanaler, RetroVision-kanaler. Global search (Plex, Danish YouTube, TOP 100, archive).
- Settings: "Biograf-layout" TIL/FRA (the classic menu is kept), "VHS/CRT-linjer" TIL/FRA.
- Scripts: TV discovery now tries every advertised port and uses the one that answers.

## 1.16 — 2026-12-14 · stability, learning and long-term care
- Learning kept across restarts and updates (same keys as 1.15; old data migrated, backup first).
- Learns per part of the day; avoids the same show/YouTube channel back to back.
- Failing sources rest (6 h / 24 h / 7 days; 30 days if YouTube says removed) and return by themselves;
  a Plex outage no longer blames titles. A title that plays fine is cleared.
- YouTube: quota protection, saved shelves used when the API fails, new shelf "Friskt fra i dag",
  discovered channels recorded with first-seen time (fixes 1.15 recording only a few).
- Plex: last index kept when the server does not answer.
- Themed channels rebuild their pool every 30 min, including a rotating six TOP 100 channels.
- Programme preview (the real plan the player follows), real statistics, insights, discoveries, diagnostics.
- Daily backups, restore, `/backup` + PC backup script, crash recording, adaptive image cache.
- Regression test script; ARCHITECTURE.md and MAINTENANCE.md.

## Earlier
- 1.15: RetroVisions hjerne – lærer af seervaner, vægtet Endeløs TV med begrundelse, 7 temakanaler 490–496, blokér/fastgør, døde kilder fjernes, daglig opdagelse + briefing, AI-kontrolrum, /brain-status
- 1.14: TOP 100 DANSK – 100 danske YouTube-kanaler fundet og verificeret via YouTube Data API (dansk, aktiv, feed svarer), 10 kategorier, søgning, favoritter, senest sete, ugentlig opdatering
- 1.12: DK YOUTUBE – ny fane med automatisk opdagelse af dansk YouTube (officiel YouTube Data API): Trending DK + 9 kategorier, rangering efter popularitet/engagement/friskhed, nye kanaler huskes, endeløse kategorikanaler 620+
- 1.11: Kanalskift viser animerede farvebjælker i stedet for sne, blød stationslyd, taktile knapper, blødere fokusramme, skarpere billeder og gradienter (60 fps animation)
- 1.10: Børne-tv synlig + Plex børnefilm, lysende fane-pille, 'På hylden nu'-liste, glaspaneler (Polar/Rumskib), husker sidste sektion, skjuler Plex-fragmenter og rydder filnavne
- 1.9.3: Videobutik – Plex film+serier øverst med forsider udad, hele plakaten uden beskæring, titelbånd, ægte filmplakater (Wikipedia) til arkivbånd
- 1.9.2: XviD/DivX-AVI, WMV og andre gamle formater omkodes altid via Plex (lyd uden billede rettet)
- 1.9.1: menuen overlapper ikke titlen; DANISH TV får Nyheder & aktuelt (P3 Essensen, TV 2 Kosmopol, TV 2 Fyn); TV-test finder selv porten
- 1.9: billedtjek – lyd uden billede skifter automatisk til Plex-omkodning (H.264); Dolby Vision omkodes på TV uden DV; log på :8765/log
- 1.8: fire nye temaer (Polarstation, Rumskib, 90'er-jul, Vilde Vesten) under Indstillinger
- 1.7: kanalknap på kanal 499 skifter til nyt tilfældigt indhold (Plex, DANISH TV, live TV, RV)
- 1.6: Endeløs TV (kanal 499) og DANISH TV (YouTube-kanaler via officielle feeds og indlejret afspiller)
- 1.5: Plex TV – Plex-biblioteker som døgnkanaler under LIVE TV + Plex Zap
- 1.4 APK
- 1.4: Plex-film i VHS-butikken med originalplakater, studie, aldersgrænse og scenebilleder
- RetroVision Danmark 1.3: Tekst-TV, reklamepauser, RV4 Min kanal, live-forhåndsvisning, taltaster, sov-timer, påmindelser, startskærm-kanaler, ugens TV, børnetid
- Web 1.3: Tekst-TV, TV-guide med påmindelser, Plex-login, reklamepauser og ident, RV4 Min kanal, kanalvalg med tal, sov-timer, live-forhåndsvisning, ugens TV, installerbar (PWA)
- Web: menu og afspiller-tekst overlapper ikke længere
- RetroVision Danmark 1.2: Android TV-app + web-version (GitHub Pages i docs/)
