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
