---
name: retrovision-tv-verify
description: Build RetroVision on the owner's laptop, install it on the real Thomson TV and verify it (screenshots, /perf frame meter, regression test). Use after any change to RetroVision code, before reporting it as done.
---

# Verify a RetroVision change on the real TV

1. Syntax check in the workspace: `javac -d /tmp/jc app/src/main/java/dk/sefblood/retrovision/*.java 2>&1 | grep error: | grep -v "does not exist\|cannot find symbol"` (empty = fine; Android classes are missing there).
2. Bump version in three places (see CLAUDE.md), copy changed files to the laptop project folder.
3. Pick the script:
   - visual change → write or reuse a `scripts\NN_tv_*.bat` that builds (`call 1_build.bat`), installs, sends key events
     (`input keyevent` 19↑ 20↓ 21← 22→ 23 OK 4 BACK) and saves `exec-out screencap -p` to `test\`.
   - performance change → `31_tv_maaling.bat` (gfxinfo + `/perf` per scenario). Compare with PERFORMANCE_BASELINE.md.
   - always before release → `20_regressionstest.bat`; every line must say PASS.
4. Double-click the script in File Explorer (zoom on the row first). Wait; poll `test\*.txt` with device_stage_files.
5. Screenshots: strip bytes before `\x89PNG`, compare with the previous version's screenshot of the same screen.
   Protected look (VHS filter, cassettes) must be unchanged unless the owner asked for it.
6. Record the numbers in PERFORMANCE_BASELINE.md and anything learned in LEARNING_LOG.md.

Never report a test that did not run on the TV as passed. Say "emulator" or "not tested" when that is the truth.
