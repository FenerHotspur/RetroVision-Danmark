# Performance baseline — RetroVision on the real TV

Device: Thomson TV, MediaTek MT7632 ("m7632"), 1.8 GB RAM, 3840×2160 panel, app renders at 1920×1080, 60 Hz.
Method: `scripts\31_tv_maaling.bat` (cold start ×3, then scripted remote input per scenario; `dumpsys gfxinfo`
= whole pipeline incl. GPU; `/perf` = our own onDraw time). Same app data (Plex + Cinemeta) for all runs.

## 2026-12-15 — 1.19 (before) → 1.20 (after spine cache + redraw coalescing)

| Scenario | Metric | 1.19 | 1.20 |
|----------|--------|------|------|
| Cold start | `am start -W` TotalTime (3 runs) | 1486 / 1469 / 1455 ms | 1384 / 1352 / 1468 ms |
| VHS store: 6 shelves down, 15 tapes right | gfxinfo p50 / p90 / janky | 250 / 350 ms / 100 % | 69 / 81 ms / 54 % |
| same | `/perf` onDraw p50 / p90 | 103 / 131 ms (first 1.20 build, before key fix) | **3.6 / 16.1 ms** |
| Home (cinema) rows: 6 down, 12 right, 6 up | gfxinfo p50 / p90 / janky | 97 / 150 ms / 97 % (1.20 build 1) | 73 / 89 ms / 61 % |
| same | `/perf` onDraw p50 / p90 | 46 / 86 ms (1.20 build 1) | 17 / 31 ms |
| Sidebar open, 10 down, 10 up | gfxinfo p50 / p90 | 117 / 150 ms (6 frames only) | 69 / 81 ms |
| Memory | TOTAL PSS / Graphics | 181 MB / 82 MB | 229 MB / 116 MB |
| CPU idle | top | 0.0 % | 0.0 % |

Notes
- In 1.19 the home-scroll and idle gfxinfo runs reported 0 frames (measurement artifact) — that is why `/perf` exists.
- gfxinfo stays at ~70 ms while our onDraw is ~4–17 ms: the rest is RenderThread/GPU work (bitmap draws, layers,
  upscaling to the 4K panel). Next target, together with the face-out covers (~23 ms of the remaining row time).
- Memory grew with the spine bitmaps (16 MB cap) and image cache (64 MB cap); watch for low-memory kills.
- Idle VHS store still redraws ~20×/s after start while images load; to be confirmed with an image-cache counter.

## Regression run 2026-12-15 02:52 (1.20): 12/12 PASS
- VHS shelves `/perf` p50 5.6 / p90 13.4 ms (budget OK).
- INFO home rows right after a cold start (images still loading): p50 69 / p90 93 ms — roadmap item 4.

## Budgets (checked by `20_regressionstest.bat`)
- `/perf` p90 onDraw ≤ 50 ms while scrolling the VHS shelves.
