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
