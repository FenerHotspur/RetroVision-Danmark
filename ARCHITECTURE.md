# RetroVision Danmark — Architecture

A retro television for Android TV / Google TV. Plain Java, **no third-party libraries**, one APK.
Everything below is meant to be understood by a developer who has never seen the project.

## Design principles (the "golden rule")

1. **No single point of failure.** No AI model, cloud account or paid service is required. Each external
   source is optional and has a fallback:
   - Plex down → the last saved Plex index is used; titles are not blamed for an outage.
   - YouTube Data API missing / quota spent / changed → cached shelves are used, and the public RSS feeds
     (`youtube.com/feeds/videos.xml`) still feed DANISH TV.
   - archive.org / M3U lists are independent of both.
2. **Never destroy user data.** Settings, favourites, history and learning live in one SharedPreferences file
   (`rv`). Keys are never renamed; format changes go through `Backup.migrate()` with a backup first.
3. **Never modify Plex.** RetroVision only reads from Plex (and asks Plex to transcode on the fly).
4. **Stability before features.** Every release must pass `scripts/20_regressionstest.bat` on a real TV.

## Source map (`app/src/main/java/dk/sefblood/retrovision/`)

| Area | Files | What it does |
|---|---|---|
| UI | `MainActivity`, `RetroView`, `Cinema` (Biograf layout: hero + four-category sidebar, 1.17–1.18; sidebar entries open a tab and a row found by title via `MainActivity.navTo`), `Theme`, `GuideActivity`, `TeletextActivity` | The whole menu is drawn on one Canvas (`RetroView`, 1920×1080 design units, scaled). D-pad navigation, tabs, rows, overlays. `Theme` holds the 5 themes. |
| Playback | `PlayerActivity`, `Play` (pure decisions, tested), `Session` (media session), `Subs`, `Sfx` | VideoView for Plex/archive/live, a WebView with YouTube's official IFrame player for YouTube. The OSD (channel ident, lower thirds, colour-bar zap) is drawn on a canvas. |
| Sources | `Plex`, `PlexTV`, `Archive`, `M3U`, `Epg`, `DanishTV`, `YtApi`, `Top100`, `Posters`, `Addons` (Stremio/Nuvio addon protocol client, 1.19), `Tmdb` (optional, 1.19) | One class per source. All network goes through `Net`. Addons: JSON only, disk cache in cache/addon, playback limited to Plex / archive.org / YouTube trailers / direct http(s); torrents ignored. |
| Channels | `Schedule` (RV1–RV4), `PlexTV` (500+), `Endless` (499, 490–496, 600+, 620+, 700+) | `Endless` builds segments (a title + where to start + how long) and keeps a **plan** per channel; the programme preview shows exactly that plan. |
| Brain | `Brain`, `Hunter`, `Stats`, `Backup` | See below. |
| Infra | `Store` (all persistence), `Net`, `Img` (image cache), `Remote` (phone remote + diagnostics HTTP on port 8765), `Alerts`, `TvHome`, `Perf` (frame meter `/perf`), `Q` (quality mode Fuld/Balanceret/Let) |
| Pure Java (unit-tested, no Android classes) | `XmlTime` (XMLTV time parser), `Txt` (display-text clean-up) | Tested by `tests/` via `tools/run_tests.sh` and CI. Put new pure logic here. |

## The brain (1.15+)

- **Brain** — learning and choice. Minutes watched raise the tags of an item (source, category/genre,
  channel, type); a zap within 45 s lowers them; 3 % fades per day. Learned twice: overall and per part of
  day (morgen/dag/aften/nat). `weight()` = taste × (pinned ×3) × (same show/channel as the last 6 ×0.12);
  blocked or resting → 0. `why()` explains each choice. Failing titles **rest** (6 h → 24 h → 7 days;
  30 days if YouTube says removed) and come back by themselves; a title that plays fine is cleared.
- **Hunter** — the daily unattended run (max once per 20 h, background): Plex index, Trending DK and
  "Friskt fra i dag", channel harvest (first-seen time), TOP 100 weekly, feed validation of a rotating sample,
  backup, briefing. Every step can fail on its own.
- **Stats** — measured numbers only: minutes per source, segments, quick zaps, YouTube API units (search = 100,
  else 1, YouTube's published costs), API errors, crashes (uncaught-exception hook), memory.
- **Backup** — schema version (`schema` key), migrations, daily JSON backups in the app's external folder
  (10 kept), `/backup` endpoint for the PC copy. Secrets (Plex token, YouTube key) are never exported.

## Storage keys (stable — do not rename)

`brain_taste`, `brain_block`, `brain_pin`, `brain_dead`, `brain_log`, `brain_daily`, `brain_brief`, `stats`,
`ytfound2` (discovered channels), `ytkey` (secret), `ptok` (secret), `pbase`, `pname`, `theme`, `fav*`, `ytcrec*`,
`ehist`, `whist` (1.18), `pbase_prev` (1.18), `addons` & `tmdbkey` (1.19, secret), `schema`, `crash_last`, `crash_n`, `nav_tab`, `nav_row`, `quality` (2.0, int 0–2), `autonext`, `subsz` (int 0–3), `audlang` (2.5). Profile-specific keys get a `_<profile>` suffix (see `Store.pfx`).

## External endpoints (one place each)

- YouTube Data API v3: `YtApi.API` · RSS: `DanishTV.feed()` · IFrame player: `PlayerActivity.playYt()`
- Plex: base URL from the user's login (`Store.plexBase`), sign-in via plex.tv PIN (`Plex`)
- Wikipedia posters: `Posters.lookup()` · archive.org: `Archive`

If a provider changes its API, only that class needs changing; the rest of the app keeps working.

## Diagnostics on the TV

`http://<tv-ip>:8765/` phone remote · `/brain` health + statistics + log · `/yt` YouTube status ·
`/top100` channel list · `/log` player log · `/backup` data backup (no secrets) · `/perf` frame meter (`?reset`, `?deep`).

Caches on disk: `cache/m3u` (last good playlist, file name = hash, used offline), `cache/addon` (addon JSON).
Build & CI: `.github/workflows/ci.yml` (tests, build, lint, version check), `release.yml` (tag `v*`).
