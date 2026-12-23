# AGENTS.md — rules for every AI coding agent (Claude, ChatGPT/Codex, Gemini, others)

This file is the single source of rules for anyone — human or AI — who changes RetroVision Danmark.
`CLAUDE.md` and `GEMINI.md` only point here. Read this file fully before touching anything; then read
`ARCHITECTURE.md` (how the app works) and `AI_MAINTENANCE.md` (how the AI agents work together).
You do not need any earlier conversation: everything needed is in this repository.

## What the project is
Android TV / Google TV app (plus a small web copy in `docs/`, served by GitHub Pages).
**Plain Java, no third-party libraries, no Kotlin, no Compose.** The whole menu is drawn by hand on one Canvas
(`RetroView`, 1920×1080 design units, scaled to the real view size). Package `dk.sefblood.retrovision`,
minSdk 24, target 34, compile 36, AGP 9.5.3, Gradle 9.6.1, JDK 17.
Owner: SefBlood (GitHub `FenerHotspur`). He writes Turkish; the app's UI text is Danish; code and docs are English.
He intends to use this app for decades: reliability and preservation come before new features.

## The non-negotiable rules
1. **Inspect before you modify.** Read the files you will change and the code that calls them.
2. **Preserve existing functionality.** Never remove a feature, screen, setting or source without the owner's
   explicit approval. No redesigns "because it looks better".
3. **Small, verifiable steps.** One topic per branch and per pull request. Each step must build.
4. **Run the tests after every change**: `./tools/run_tests.sh` and the Android build (CI runs both). Changes that
   affect the app's behaviour also need the on-TV regression test (`TESTING.md`) before a release.
5. **Never invent results.** Report a test as passed only if you ran it and saw it pass. Say "not tested on a TV"
   when that is the truth. Measured numbers only — no estimated or simulated benchmarks.
6. **Document every significant change** in `CHANGELOG.md` (and `KNOWN_ISSUES.md` / `ROADMAP.md` when relevant).
7. **No destructive operation without a backup**: no force-push, no history rewrite, no deleting branches, tags,
   releases, `release/arkiv/` APKs or user data. Back up files before structural changes.
8. **Never expose secrets or personal data**: no API keys, Plex tokens, passwords, keystores, IP-camera URLs or
   personal information in code, commits, logs, issues or PRs. Secrets live only on the TV (storage keys
   `ptok`, `ytkey`, `tmdbkey`, `addons`) or in GitHub encrypted secrets.
9. **Never publish an APK signed with another key.** Every APK in `release/`, `docs/` or a GitHub release must match
   `SIGNING_FINGERPRINT.txt` (`python3 tools/apk_cert.py <apk>`). Never create, replace or delete keystores.
10. **Keep GitHub and the installed TV app in sync.** GitHub `main` is the source of truth. A version is only
   "released" when the APK built from that exact commit is installed and verified on the TV (`BUILD_GUIDE.md`).

## Protected — change only with the owner's explicit permission
- The VHS/CRT filter and the cassette look (spines, covers, shelves). Refactors must give identical pixels.
- The four sidebar categories (Opdag · Se · Mit bibliotek · Mit RetroVision). New screens go inside them.
- Storage keys (list in `ARCHITECTURE.md`). Never rename or delete; only add new ones.
- Product identity: name, logo, Danish UI language. RetroVision is a separate product from Holte Station /
  AntTube / KarıncaTube — never mix code, branding or settings.
- Privacy/legal texts, if any are added: never change them automatically.
- No paid services or subscriptions, no torrent playback, no DRM/platform circumvention,
  no destructive Plex operations (RetroVision only reads from Plex), never run untrusted addon code.

## Git workflow (all agents)
- `main` takes changes only through pull requests that pass CI (ruleset `.github/rulesets/protect-main.json`).
  No force-push, no deletion — even where the ruleset is not yet active.
- **One branch per agent and task**: `ai/<agent>/<short-topic>` — e.g. `ai/claude/epg-cache`,
  `ai/chatgpt/fix-guide-focus`, `ai/gemini/teletext-tests`. Humans: `owner/<topic>`.
- Before starting, check open PRs and branches (`gh pr list`, GitHub UI). If another agent already works on the
  same files, do not start a competing change — comment on that PR or pick another task. This is how two agents
  never overwrite each other's work.
- Rebase/merge `main` into your branch before asking for review; never push to another agent's branch.
- PR description: what changed, why, how it was tested (exact commands and results), what was NOT tested.
  Use the template in `.github/pull_request_template.md`.
- Merging: CI green + the owner's approval (or the coordinator's, see `AI_MAINTENANCE.md`). Squash-merge.
- Version bumps happen only in release PRs: `app/build.gradle` (versionCode +1, versionName),
  `scripts/_env.bat` (`VER`), and the `"Version x.y.z"` string in `MainActivity`. CI checks they agree.

## Coding rules learned the hard way
- `JSONObject.optDouble(key)` returns NaN when missing — always pass a default.
- Anything drawn per frame must be cheap on the MediaTek MT7632 TV: cache text-heavy pieces as bitmaps
  (see `drawSpine`); measure with `/perf` before and after. Budget: p90 onDraw ≤ 50 ms on the VHS shelves.
- Never post a delayed redraw from inside `onDraw` without guarding it (one pending tick at a time) — the
  2.0.1 idle-redraw bug kept the home screen at ~27 fps doing nothing.
- Images: cards ask `Img.get(url, view, 480)`; only hero art is decoded large.
- Network never on the UI thread: use `async(...)` / `asyncRows(...)` or `Net.IO`.
- Plex can move IP (DHCP); `Plex.relocate()` finds it again — do not hard-code addresses.
- Pure logic goes in Android-free classes (`XmlTime`, `Txt`) so it can be unit-tested on any JVM (`tests/`).
- Do not add libraries. If one seems necessary, open an issue and ask the owner first.

## Where things are
| Need | File |
|---|---|
| How the app works, source map, storage keys | `ARCHITECTURE.md` |
| Build, sign, release, rebuild without the laptop | `BUILD_GUIDE.md` |
| Tests and expected results | `TESTING.md` |
| Multi-AI collaboration, per-platform setup | `AI_MAINTENANCE.md` |
| Known problems / priorities | `KNOWN_ISSUES.md`, `ROADMAP.md` |
| Problems and fixes | `TROUBLESHOOTING.md` |
| Measured performance | `PERFORMANCE_BASELINE.md` |
| History | `CHANGELOG.md`, `LEARNING_LOG.md` |

## Reporting to the owner
Short and in Turkish, with these headings: **Tamamlanan işler / Test sonucu / Kalan sorunlar / Oluşturulan APK /
Benden gereken işlem.** Always attach a built APK when one was made.
