# AI_MAINTENANCE.md — how Claude, ChatGPT and Gemini maintain RetroVision together

Goal: RetroVision must stay maintainable even if the owner stops using any one AI platform, the laptop is replaced,
or a future developer has never heard of this project. Rules are in `AGENTS.md`; this file explains the workflow.

## Roles
- **Owner (SefBlood / `FenerHotspur`)** — final say on features, design and releases; approves merges.
- **Coordinator: Claude** — keeps the roadmap, reviews other agents' PRs, cuts releases, runs the on-TV tests
  (Claude can reach the owner's laptop and TV). The project must never *depend* on Claude: every step below can
  be done by any agent with GitHub access plus a person with the TV, using only this repository.
- **Contributors: ChatGPT (Codex / ChatGPT with GitHub), Gemini (Gemini Code Assist / Jules / Gemini CLI)**,
  or any future agent — same rules, same branch/PR workflow.

If the coordinator is unavailable, any agent may take the coordinator's tasks by following this file.

## Session checklist (every agent, every session)
1. `git pull` / open the latest `main`. Read `AGENTS.md`, then the files you will change.
2. Look at open PRs and `ai/*` branches. Do not work on files another open PR changes.
3. Create `ai/<agent>/<topic>` from `main`.
4. Make the change in small commits. Run `./tools/run_tests.sh` (any machine with JDK 17).
5. Push the branch and open a PR with the template. CI runs JVM tests, the Android build, lint and the version check.
6. Fix CI until green. Never claim a TV test you did not run — write "needs on-TV test" instead.
7. After merge: the coordinator (or the owner) builds from `main`, installs on the TV, runs the regression test,
   and releases (`BUILD_GUIDE.md` → Release).

## Avoiding conflicts between agents
- Branch per agent and task, never shared branches; `main` only via PR. Repository ruleset
  `.github/rulesets/protect-main.json` (PR required, CI `jvm-tests` + `android-build` must pass, no force-push,
  no deletion). Owner setup, once: GitHub → Settings → Rules → Rulesets → New ruleset → Import a ruleset → that file.
- Claim work before starting: open a draft PR or an issue titled `[agent] topic` so others can see it.
- Small PRs merge fast and rarely conflict. If two PRs touch the same lines, the later one rebases; nobody
  force-pushes over another agent's branch.
- Big files (`MainActivity.java`, `RetroView.java`) are conflict hot spots — keep edits local and do not
  reformat whole files.

## Platform notes

### Claude (Claude.ai / Claude Code)
- Reads `CLAUDE.md` automatically (it points here and to `AGENTS.md`).
- Project skills in `.claude/skills/` (`retrovision-tv-verify` = build → TV → measure loop).
- Has optional access to the owner's laptop (`C:\Users\Fener\Documents\Projelerim\RetroVisionDanmark`) and can
  run the `scripts\*.bat` TV tests. The laptop copy is a working copy; GitHub `main` stays the source of truth.

### ChatGPT (Codex / ChatGPT connected to GitHub)
- Setup (owner, once): in ChatGPT, connect GitHub and grant access to `FenerHotspur/RetroVision-Danmark`
  (Settings → Connectors / Codex → GitHub). Codex reads `AGENTS.md` automatically.
- Codex environment: JDK 17 is enough for `./tools/run_tests.sh`; the Android build runs in GitHub Actions.
- Codex opens PRs on its own branch; name it `ai/chatgpt/<topic>` when you can choose.

### Gemini (Gemini Code Assist on GitHub, Jules, Gemini CLI)
- Setup (owner, once): install the Gemini Code Assist GitHub app or connect Jules to the repository, limited to
  `RetroVision-Danmark`. Gemini CLI reads `GEMINI.md` (which points to `AGENTS.md`).
- Gemini Code Assist can review PRs automatically — useful as a second reviewer of other agents' work.
- Branch name `ai/gemini/<topic>`.

### Any other agent or developer
Everything above works with plain git + GitHub: clone, branch, `./tools/run_tests.sh`, PR, CI.

## Access and security
- Give each AI app access **only to this repository**, with the smallest permission it needs.
- Never paste secrets into a chat with any AI. The app needs none to build; personal keys (YouTube, TMDB, Plex)
  are entered on the TV, not in the code.
- Signing key: optional GitHub secret `RV_KEYSTORE_B64` (see `BUILD_GUIDE.md`). AI agents never see or handle it.

## Handover
When a session ends mid-task, leave the state in the PR description (done / not done / next step). The next agent,
on any platform, continues from the PR — not from a chat history.
