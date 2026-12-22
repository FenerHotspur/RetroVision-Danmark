# ASSET_CATALOG.md — what each visual asset is for

RetroVision draws almost everything as vectors in Canvas code, so there are few bitmap files.
This keeps the APK small and stays sharp at any scale.

## Bitmap files
| File | Purpose | Notes |
|---|---|---|
| `app/src/main/res/drawable/banner.png` | Android TV launcher banner | 320×180 (TV launcher requirement) |
| `app/src/main/res/drawable/icon.png` | App icon | |
| `docs/icon-192.png`, `docs/icon-512.png`, `docs/icon.png` | Web/PWA icons (GitHub Pages) | |
| `docs/banner.png`, `docs/screenshot-*.jpg` | Website imagery | |
| `screenshots/yvonne/*.jpg` | Real Chromecast screenshots (test evidence, not shipped) | 1280×720 JPEG |

## Drawn in code (no files)
| Asset | Where | Purpose |
|---|---|---|
| REC cassette icon (vector VHS + red lamp) | `Cinema.recIcon()` | Hero "Gem på kassette" |
| REC badge, camcorder REC animation, "GEMT" plate | `Yvonne.header()`, `Yvonne.recFx()` | Store REC identity |
| 3D VHS sleeve (perspective, spine, poster-less sleeve) | `Yvonne.cassetteBox()` | Store hero |
| Shelf tapes, title stickers, empty "UDLEJET" cases, tape stacks, board signs | `Yvonne.cassette/emptyCase/stack` | Store shelves (decoration is never focusable) |
| Film-slate (film-clapper) fallback card | `RetroView.slate()` | Card without artwork |
| Spine bitmaps (cached) | `RetroView` VHS store | VHS shelf |
| CRT/VHS filter | `RetroView` | Protected look — do not change |

## Rules
- Real artwork comes from the sources: Plex, TMDB and YouTube thumbnails. It is loaded at the size it is drawn
  (`Img.get(url, view, px)`) and cached in memory (64 MB cap; `/perf` shows its use).
- No upscaled artwork is presented as UHD. The UI layer is 1080p on both TVs.
