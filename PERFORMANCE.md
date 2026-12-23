# PERFORMANCE.md — measured on the real devices

Only numbers measured on hardware are recorded here. The older Thomson TV history is in `PERFORMANCE_BASELINE.md`.
Tools: `/perf` (`?reset`, `?deep`) on port 8765, `dumpsys gfxinfo`, `/t?m=gfx&s=<bits>` (GPU bisect, not saved).

## Chromecast with Google TV 4K "sabrina" (primary device; Amlogic S905D3, Mali-G31, 2 GB; UI layer 1080p)

| Screen / action | Before | After | Change |
|---|---|---|---|
| Home (cinema), browsing rows | janky 21 %, GPU p50 20 ms | janky 6–7.5 %, GPU p50 17 / p90 25 ms | backdrop bake, scrims folded in, no redraw while baking |
| Yvonnes Video, moving along shelves | frame p50 48 ms, janky 47 % | onDraw p50 6.7 / p90 19.6 ms; frame p50 32 ms, janky 15 %; GPU p50 9 / p90 13 ms | label fit cache |

Things that were tried and measured, but did not help:
- Backdrop crossfade cut to 220 ms: worse (janky 10.3 %), reverted to 450 ms.

GPU bisect result: the GPU floor is about 13 ms per frame. The two-bitmap backdrop crossfade is the main extra cost.

## Not reached yet
- Steady 60 fps while scrolling Yvonnes shelves: posters decode while the shelf moves.
- See ROADMAP.md P1 items.

## 22.12.2026, after the twelve extras (Chromecast, same scroll test as script 58)
| | Script 58 (21.12) | Script 61 (22.12) |
|---|---|---|
| Yvonne shelves: onDraw p50 / p90 | 6.7 / 19.6 ms | 6.5 / 10.5 ms |
| Frame p50 / p90 | 32 / 65 ms | 28 / 38 ms |
| Janky frames | 15.2 % | 11.6 % |
| GPU p50 / p90 | 9 / 13 ms | 8 / 12 ms |

- One run each; 18 of 31 covers came from the new disk cache.
- Information bar scrolling: 577 frames in 10 s, janky 0.35 %.
- Memory (TOTAL PSS): 255 MB before playback, 220 MB during, 200 MB after (script 60).
- Still open: p99 onDraw 87 ms, when a cover is seen for the first time.

### Later the same day (scripts 63-65, 24 key presses along Film shelves)
| | 63 (before) | 64 (text fix) | 65 (+ background, one refill) |
|---|---|---|---|
| onDraw p90 / p99 | 16.0 / 63.2 ms | 9.5 / 21.8 ms | 9.0 / 26.6 ms |
| Slowest frame | 131 ms | 130 ms | 58 ms |

Script 65, gfxinfo: 282 frames, janky 3.2 %, frame p50 / p90 31 / 34 ms, GPU 10 / 12 ms. The key sequence differs a little from script 61 (11.6 %).

## 23.12.2026: 2.3.0 against 2.4.0 (Chromecast, shelves in Yvonnes Video)
| | 2.3.0 (script 67) | 2.4.0 (script 66) |
|---|---|---|
| onDraw p50 / p90 / p99 / max | 5.2 / 8.2 / 16.7 / 31 ms | 4.1 / 6.7 / 23.5 / 135 ms |
| Janky frames | 9.0 % | 2.5 % |
| Frame p50 / p90 | 27 / 32 ms | 23 / 34 ms |
| GPU p50 / p90 | 8 / 10 ms | 14 / 16 ms |
| Memory (PSS) in the store | 208 MB | 313 MB |
| Memory (PSS) at home | not measured | 172 MB |
| Start (warm, best) | 947 ms | 1076 ms |

Not a clean comparison: Plex didn't answer during the 2.3.0 run, so fewer covers were loaded, and the number of key presses differs.
Open: one frame of about 130 ms when the store opens; memory in the store.
