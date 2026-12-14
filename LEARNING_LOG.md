# Learning log — RetroVision Danmark

What a development cycle taught us, so the next one starts smarter. Newest first. Each entry: what happened → rule.

## 2026-12-15 · 1.20 performance cycle
- **Measure on the TV, not by feel.** `dumpsys gfxinfo` showed 100 % janky frames in the VHS store (p50 250 ms).
  Rule: every visual/perf change is measured with `31_tv_maaling.bat` before and after; numbers go into PERFORMANCE_BASELINE.md.
- **gfxinfo alone was misleading** (two scenarios reported 0 frames). The in-app meter (`Perf`, `/perf`) times our own
  onDraw per section and per tab. Rule: trust `/perf` for "where", gfxinfo for "how it felt".
- **Text is the expensive part on the MT7632.** Hundreds of rotated, auto-sized spine titles per frame dominated.
  Rule: anything text-heavy that does not change per frame is drawn once to a bitmap (spines → `drawSpine`), keyed
  without per-frame string building (`Item.spineKey`). Verified pixel-identical (mean diff 0.12/255).
- **Redraw storms.** Every finished image load called `postInvalidate()`; 100 covers = 100 full frames.
  Rule: background events coalesce redraws (`Img.inval`, max one per 120 ms).
- **Test scripts can be wrong too.** The regression test called `http://192.168.1.:8765` (prefix, not the TV's IP).
  Rule: derive hosts from the connected `TV` variable (`TVH`); a check that cannot fail is not a check.

## 2026-12-15 · 1.18–1.19
- Plex "stopped working" because the laptop got a new DHCP address → `Plex.relocate()` (GDM, then plex.tv).
- Sidebar jumps landed on the wrong row because slower async shelves above it loaded later → `renav()` keeps the
  target for 20 s unless the viewer moves.
- Images: decode cards small (480 px, RGB_565). Full-size decodes overflowed the cache and made rows flash.
- "No sound" was the TV's audio routing, not the app: check `dumpsys audio` players before changing code.

## Earlier
- `JSONObject.optDouble(key)` → NaN when missing; learning data silently never saved (1.15). Always give a default.
- Explorer rows move when file times change; zoom on the row before double-clicking a script.
