# Yvonnes Video Store — final report (branch `ai/claude/design-2.2`, 21.12.2026)

Checkpoint before this work: git tag `yv-before-master`.

## What changed
- **Placement:** Yvonnes Video is an entry under **Mit bibliotek** (`Cinema.cats()`). The app has 4 main categories again.
- **Layout:** measured from the owner's reference picture: a header with the logo, tabs, ⌕ and the REC badge; the turned 3D VHS sleeve; title, meta and description; the buttons; wooden boards.
- **Shelves** (`Yvonne.fill()`) hold real items only, built from the rows the app already loads (Plex, catalogue, archive, YouTube) and from the owner's own lists:
  - **Hjem:** Fortsæt med at se · Anbefalet til dig · Populære film · Senest tilføjet · Nye YouTube-opdagelser.
  - **Min kassettesamling (cassette room):** Optaget på kassette (REC) · Film / Serier / YouTube på kassette · Mine lejede bånd.
  - **Film:** genre shelves from real metadata (Action & spænding, Komedie, Drama, Science fiction, Gyser & noir, Familie) · Klassikere (year < 1975) · Senest tilføjet · the remaining film rows.
  - **Serier:** Fortsæt med at se (episodes only) · the series rows.
  - **YouTube:** Gemte · Set for nylig · the YouTube rows. Each row is rotated daily and deduplicated across shelves.
  - **Senest tilføjet:** rows that are themselves "recently added" (Plex sorts these by its own added date).
- **Board filling:** the empty end of a board gets empty rental cases (some carry a "UDLEJET/RETUR" slip) and tape stacks. They are decoration only and cannot be focused or played. Each lower board has a small painted category sign, and each tape has a title sticker.
- **Recommendations:** genres from watch history, favourites and REC tapes, weighted; only loaded titles the user has not had yet are shown. If nothing matches, there is no shelf.
- **Search (⌕ in the header):** searches films, series, episodes, YouTube and the user's own tapes (including their custom names). Results appear as the first shelf. Back clears the search.
- **REC** (`Store.addRec/removeRec/renameRec`, key `yvrec`):
  - Saves a catalogue entry: title, poster, source, playback id, date, category, runtime and an optional own cassette name.
  - About 1.4 s camcorder animation (blinking REC, counter, tracking lines), then a "GEMT PÅ KASSETTE" plate. The toast says it is a catalogue card and that **nothing is recorded**.
  - REC on a saved tape asks first: "tryk REC igen" within 3 s removes it. This prevents duplicates and accidental removal.
- **Cassette room:** extra buttons **Omdøb** (own cassette name) and **Sortér** (date / title / category).
- **Remote:**
  - OK on a shelf tape opens it into the hero (focus moves to Afspil). PLAY plays it directly.
  - Back steps out: buttons/shelves → header → clear search → close the store.
- **Animations:** eased lift of the selected tape (160 ms), shelf scrolling and the REC sequence. They redraw only while they run.
- **Performance:** fitted labels are cached, which removed about 30 ms per frame of text measuring.
- **Poster fallback:** while a poster loads, the hero shows a coloured shop sleeve with the title and a VHS mark instead of a grey slab.

## Tests performed (Chromecast with Google TV 4K, 192.168.1.104, scripts 57 and 58)

| # | Test | Result |
|---|---|---|
| 1–3 | Build, install, launch | BUILD OK, installed, started |
| 4–5 | Open Yvonnes Video | Opened via the `yvonne` action, the same action the Mit bibliotek entry runs. **The sidebar path itself was not clicked by remote.** |
| 6 | Every tab | Screenshots 01–06 |
| 7 | D-pad on shelves | Left/right/down along Film; screenshot 07 |
| 8 | Open a cassette | OK → hero buttons; screenshot 08 |
| 9 | Afspil | **NOT TESTED in this run.** It is the same `onActivate` as everywhere in the app. |
| 10 | Læg på kassette | Tested in the earlier run (script 56), not again here |
| 11 | REC | Animation (09), saved (10); entry present in `/backup` (`backup_1`) |
| 12–13 | Restart → tape still there | Entry present in `backup_2` after force-stop + restart; shown in the room (12) |
| 14 | Duplicate guard | Second REC → "Allerede optaget" (11), still exactly one entry |
| 15 | Removal | REC + REC → removed (16); `backup_3` has `yvrec = {}` |
| — | Rename / sort | Dialog (13) → "Fredagsfilm" (14); sort by title (15) |
| 16 | Search | "chaplin" → Søgeresultater shelf (17) |
| 17–18 | Shelves with few and many items | Few: cassette room (12); many: Film (19) |
| 19 | YouTube shelves | Shown (05). **The daily rotation was not observed across days.** |
| 20 | Rest of RetroVision | Back ×2 → home screen with Plex rows works (18); no crash (`crash58.txt` empty) |

## Performance (Chromecast, moving along Film shelves, 132 frames)
- RetroView onDraw: p50 6.7 ms · p90 19.6 ms · p99 83.5 ms (during first poster decoding).
- gfxinfo: janky 15 %, frame p50 32 ms / p90 65 ms, GPU p50 9 ms / p90 13 ms.
- Before the label cache (script 57): frame p50 48 ms, janky 47 %.
- Still not 60 fps while scrolling: posters decode while the shelf moves.

## Screenshots
- On the laptop: `test\yvonne\*.png` (full 1080p from the device).
- In the repo: `screenshots/yvonne/*.jpg`.

## Known limitations / not done
- No video is ever recorded or downloaded. REC is a catalogue entry and the UI says so.
- Custom collections beyond the fixed shelves are not implemented. Neither is filtering beyond search and sort.
- Series seasons and episodes come from the existing Plex rows; there is no season browser inside the store.
- "Senest tilføjet" only uses rows the sources already mark as new. Items carry no added timestamp of their own.
- The UI is drawn at 1080p and scaled by the device. It is not native 4K (the Chromecast UI layer is 1080p).
- No release APK was made (needs approval).
