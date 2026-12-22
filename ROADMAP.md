# ROADMAP.md — long-term priorities

Philosophy: reliability, performance, compatibility, security, user experience, maintainability, preservation —
in that order. No fashionable features. RetroVision stays recognisably RetroVision.

## Done (verified)
- 1.20 spine bitmap cache (VHS store smooth, pixel-identical) · `/perf` frame meter + perf budget in regression test
- 2.0 XMLTV parser 9× faster · M3U disk cache with offline copy · live reconnect (Android + web) · quality modes
- 2.0.1 idle redraw bug (home idle 377 → 48 frames / 15 s on the TV) · clean meta text
- 2.0.2 CI, JVM tests, Dependabot, multi-AI workflow, preservation docs

## Next (ranked)
| # | Item | Why | Risk |
|---|---|---|---|
| 1 | Home rows on the Thomson TV: p90 onDraw 100 ms while pressing the remote; image cache full (48 MB) with evictions. Cache cinema cards/face-out covers as bitmaps; check cache size vs. visible cards | Smoothness on the main TV | Low |
| 2 | Chromecast: app memory stays ~300 MB after playback (369 MB right after). Release player/video buffers and trim image cache on `onTrimMemory` | Long-session stability | Low |
| 3 | More JVM tests: M3U parser, Addons URL building, Subs parser, Store migrations (move pure parts to Android-free classes first) | Safety net for all agents | Low |
| 4 | RenderThread/GPU cost (gfxinfo frames much slower than onDraw on the MT7632) | Perceived smoothness | Medium |
| 5 | Split `MainActivity` (~1,900 lines) into per-tab row builders, step by step with tests | Maintainability, fewer merge conflicts | Medium |
| 6 | Series detail page (seasons/episodes) inside the existing categories | UX for Plex series | Medium |
| 7 | Jellyfin source (when a server exists) · TMDB test with the owner's key | Completeness | Low |

## Master mission 22.12.2026: prioritised remaining work
| P | Item | Status |
|---|---|---|
| P1 | DK YouTube categories repeat the same channels | **Done.** `YtApi.pick` goes through Variety (simulation: 4 → 24 channels in 30 picks) |
| P1 | Endless TV: changed channel by itself right after a pause | **Done.** The segment clock stops while paused |
| P1 | Endless TV controls | **Done.** OK while the info bar is up = "bliv her" (auto change off, remembered); ◀ = previous programme |
| P1 | Plex: artwork delay, request count, memory after playback (item 2 below) | **Done.** Disk cache for pictures, home shelves kept for 5 min, picture cache trimmed while the player is in front (Chromecast 255 MB before, 200 MB after playback) |
| P1 | 60 fps shelf scrolling on the Chromecast (poster decode off the frame) | Open |
| P2 | Cassette room: custom collections, filters | **Done** (Samling…, Vis: …) |
| P3 | Information bar on home | **Done** (`Ticker.java`): Open-Meteo, DR Kultur, Good News Network; dated, hourly, cached, off in settings |
| P4 | Ambient screensaver, five daily discoveries, evening shelf, Danish culture, "Se senere" by status, English, Plex search in the store, night check | **Done** |

## Toolchain plan
- Stay on AGP 8.7.3 / Gradle 8.14.3 / SDK 34 while they build and install fine.
- AGP 9.x: failed CI on 2026-12-16 (Dependabot PR #6). Upgrade AGP + Gradle together on a branch when targetSdk 35+
  becomes necessary, following `BUILD_GUIDE.md` → "Future Android versions".
- targetSdk 35 (Android 15) brings edge-to-edge and other behaviour changes; test on both TV devices first.

## Not planned (on purpose)
Third-party libraries, Compose/Kotlin rewrite, paid services, cloud accounts, torrent playback, DRM workarounds.
