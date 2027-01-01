# Known issues — RetroVision Danmark

Measured or seen on the real Thomson TV unless marked otherwise. Newest first. Remove an entry when it is fixed and
verified; note the fix in CHANGELOG.md.

| # | Area | Issue | Evidence | Severity |
|---|------|-------|----------|----------|
| 1 | Performance | Menu frames are slow on the MT7632: even after the 1.20 fixes a frame costs ~25–100 ms on screen-filling VHS shelves and ~45 ms on the cinema home rows. Target is ≤ 16 ms; realistic target on this chip ≤ 33 ms. | `/perf`, `dumpsys gfxinfo` (PERFORMANCE_BASELINE.md) | High |
| 2 | Performance | Face-out cover row and cinema cards are drawn from scratch each frame (posters + text). Candidate for the same bitmap cache as the spines. | `/perf` sections "bånd-forsider", "rækker" | Medium |
| 3 | Memory | Total PSS ~180–225 MB with ~110 MB "Graphics" on a 1.8 GB TV. Image cache 64 MB + spine cache 16 MB are caps, not usage; watch for low-memory kills. | `dumpsys meminfo` | Medium |
| 4 | Code health | `MainActivity` (~1,850 lines) and `RetroView` (~1,600 lines) do too much. Split only with tests in place; never as a big-bang rewrite. | line counts | Medium |
| 5 | Tests | JVM unit tests exist only for `XmlTime` and `Txt` (2.0.2, run in CI); the rest is covered by the on-TV script suite. More pure logic should move to Android-free classes with tests (ROADMAP #3). | `tools/run_tests.sh` | Medium |
| 6 | Network | `usesCleartextTraffic=true` is needed for local Plex over http; keep it, but never send keys/tokens to non-local http hosts. | manifest | Low |
| 7 | Features | Jellyfin not implemented (no server to test against). TMDB implemented but untested on the TV (needs the owner's free key). | — | Low |
| 10 | Release | Claude's cloud session cannot create GitHub releases, tags or rulesets (HTTP 403). The owner (or another agent with those rights) does it; Claude prepares everything. v2.0.2 release + tag + `main` ruleset pending as of 2026-12-16. | gh 403 | Medium |
| 8 | Release | CI-built APKs are signed with the runner's key unless the owner adds the `RV_KEYSTORE_B64` secret; they cannot update the installed app. The laptop's `debug.keystore` is the only copy of the signing key — back it up (BUILD_GUIDE.md). | — | High |
| 9 | Memory | Chromecast: app memory ~369 MB right after 3 min playback, ~297 MB back in the menu (Thomson: 218/171 MB). | `32_perf2.bat` 2026-12-16 | Medium |
| 10 | Plex | When a title has a default text subtitle in Plex, a transcode (only for sound/picture formats the device cannot play) burns that subtitle into the picture, which makes Plex re-encode the video (software x264 on the laptop) instead of copying it. Start is still ~2 s; `subtitles=none` in the URL is ignored by this Plex version. Fix on the owner's side: turn the default subtitle off in Plex. | Plex log 2026-12-17 01:36 | Low |
| 11 | Testing | The Chromecast is on the Thomson TV's HDMI input: the TV shows one of them at a time, and HDMI-CEC can switch input. Test the two devices one after the other (`49_hurtig_test.bat`), never at the same time. | 2026-12-17 01:05 / 01:27 | Info |
| 12 | Sound | Only the focus/mute side of "sound drops" is fixed and logged; a 2-hour listening run was not done (owner chose the 15-min test). If a drop happens, `/log` lines starting with "lyd:" show why. | — | Medium |
| 13 | Testing | Port 8765 on the Chromecast may belong to another own app. RetroVision then uses 8766 and up; scripts 20, 66 and 67 look for the right one. Older scripts don't. | 2026-12-23 | Low |
| 14 | Health | Not tested on a device: restoring a damaged setting, an expired Plex login, low storage, the night run, and the 18+ shelf's contents (needs the owner's PIN). | 2026-12-23 | Medium |
| 15 | Player | 2.5 is not tested on a real TV: sound track change, thumbnails and markers from a real Plex, media session with the Chromecast remote, memory and frame times, TalkBack. Thumbnails need "video preview thumbnails" switched on in Plex; intro and credits need a server that has found them. | emulator only, 2027-01-01 | Medium |
| 16 | Player | Choosing the app's icon after HOME opens the menu, not the film (Android closes the player). The film is on "Fortsæt med at se". | `singleTask`, not tested | Low |

Roadmap and priorities moved to `ROADMAP.md` (2.0.2).

## Display: the Thomson UI is capped at 1080p by firmware (tested 2026-12-16)
`ro.surface_flinger.max_graphics_width/height = 1920/1080` (read-only vendor property). SurfaceFlinger's framebuffer is
1920×1080 and the hardware composer scales it to the 3840×2160 panel ("src 1920x1080 dst 3840x2160"). `wm size reset`
cannot lift it: the override comes back as 1920×1080. Video uses its own plane and still reaches the panel natively.
Native 4K UI on this TV is not possible without new firmware/root — for any app. RetroView already draws at the real
view size, so it would follow automatically on a TV without the cap. State after the test = state before
(Override 1920×1080, `display_size_forced` null). Scripts: `38_4k_test`, `39_tilbage_1080p`, `40_gendan_og_aarsag`.
Next performance target seen in the same run: home rows while pressing the remote p90 onDraw 100 ms, image cache full
(48 MB, 18 evictions while scrolling).
