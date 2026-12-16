# Known issues — RetroVision Danmark

Measured or seen on the real Thomson TV unless marked otherwise. Newest first. Remove an entry when it is fixed and
verified; note the fix in CHANGELOG.md.

| # | Area | Issue | Evidence | Severity |
|---|------|-------|----------|----------|
| 1 | Performance | Menu frames are slow on the MT7632: even after the 1.20 fixes a frame costs ~25–100 ms on screen-filling VHS shelves and ~45 ms on the cinema home rows. Target is ≤ 16 ms; realistic target on this chip ≤ 33 ms. | `/perf`, `dumpsys gfxinfo` (PERFORMANCE_BASELINE.md) | High |
| 2 | Performance | Face-out cover row and cinema cards are drawn from scratch each frame (posters + text). Candidate for the same bitmap cache as the spines. | `/perf` sections "bånd-forsider", "rækker" | Medium |
| 3 | Memory | Total PSS ~180–225 MB with ~110 MB "Graphics" on a 1.8 GB TV. Image cache 64 MB + spine cache 16 MB are caps, not usage; watch for low-memory kills. | `dumpsys meminfo` | Medium |
| 4 | Code health | `MainActivity` (~1,850 lines) and `RetroView` (~1,600 lines) do too much. Split only with tests in place; never as a big-bang rewrite. | line counts | Medium |
| 5 | Tests | No unit tests; verification is the on-TV script suite (`20_regressionstest.bat`, `31_tv_maaling.bat`, screenshots). Pure-Java helpers (Addons URL building, Subs parsing, Perf) could get JVM unit tests. | — | Medium |
| 6 | Network | `usesCleartextTraffic=true` is needed for local Plex over http; keep it, but never send keys/tokens to non-local http hosts. | manifest | Low |
| 7 | Features | Jellyfin not implemented (no server to test against). TMDB implemented but untested on the TV (needs the owner's free key). | — | Low |
| 8 | Release | GitHub Releases cannot be created from the cloud workspace (no `gh` auth); APKs are archived in `release/arkiv/` instead. | — | Low |

## Improvement roadmap (ranked 2026-12-15: user impact · visual quality · technical importance · performance · risk)

| Rank | Improvement | Why | Risk |
|------|-------------|-----|------|
| 1 | ✅ 1.20 Spine bitmap cache | VHS store went from 2–4 fps to smooth; pixel-identical | Low |
| 2 | ✅ 1.20 In-app frame meter `/perf` + perf budget in regression test | Every later change is measured | None |
| 3 | ✅ 1.20 Redraw coalescing for image loads + fixed regression host bug | Fewer wasted frames; checks that can fail | Low |
| 4 | Cache face-out covers and cinema cards as bitmaps once their picture is loaded | ~23 ms of the remaining row time | Low |
| 5 | Find and stop the idle redraws (~20/s) — image-cache counters in `/perf` first | CPU, heat, smoothness | Low |
| 6 | Reduce RenderThread/GPU cost (gfxinfo ~70 ms vs onDraw 4–17 ms): fewer full-screen layers, smaller blur, check hardware layer use | Real perceived smoothness | Medium |
| 7 | JVM unit tests for pure logic (Addons URLs, Subs parser, Perf, Store migrations) | Catches regressions without the TV | Low |
| 8 | Series detail page (seasons/episodes, like the Apple TV reference) inside the existing four categories | Big UX gain for Plex series | Medium |
| 9 | Split MainActivity into per-tab row builders, step by step with tests | Maintainability | Medium |
| 10 | Jellyfin source (when a server exists) + TMDB test with the owner's key | Feature completeness | Low |

## Display: the Thomson UI is capped at 1080p by firmware (tested 2026-12-16)
`ro.surface_flinger.max_graphics_width/height = 1920/1080` (read-only vendor property). SurfaceFlinger's framebuffer is
1920×1080 and the hardware composer scales it to the 3840×2160 panel ("src 1920x1080 dst 3840x2160"). `wm size reset`
cannot lift it: the override comes back as 1920×1080. Video uses its own plane and still reaches the panel natively.
Native 4K UI on this TV is not possible without new firmware/root — for any app. RetroView already draws at the real
view size, so it would follow automatically on a TV without the cap. State after the test = state before
(Override 1920×1080, `display_size_forced` null). Scripts: `38_4k_test`, `39_tilbage_1080p`, `40_gendan_og_aarsag`.
Next performance target seen in the same run: home rows while pressing the remote p90 onDraw 100 ms, image cache full
(48 MB, 18 evictions while scrolling).
