# BUILD_GUIDE.md — reproducible builds, signing, releases, recovery

## Toolchain (pinned)
| Tool | Version | Where it is set |
|---|---|---|
| JDK | 17 | `app/build.gradle` compileOptions; CI `setup-java` |
| Gradle | 9.6.1 | `gradle/wrapper/gradle-wrapper.properties`; CI `setup-gradle` |
| Android Gradle Plugin | 9.5.3 | `build.gradle` |
| compileSdk / targetSdk / minSdk | 36 / 34 / 24 | `app/build.gradle` |
| Third-party libraries | none | verified by CI (`dependencies.txt` artifact) |

## Build anywhere (Linux/macOS/Windows with JDK 17 + Android SDK 34)
```
git clone https://github.com/FenerHotspur/RetroVision-Danmark.git && cd RetroVision-Danmark
./tools/run_tests.sh                       # pure-Java unit tests, needs only a JDK
gradle assembleRelease                     # or gradlew.bat assembleRelease on Windows; Gradle 9.6.1
# -> app/build/outputs/apk/release/app-release.apk
```
Set `sdk.dir=<path to Android SDK>` in `local.properties` (not committed) if `ANDROID_HOME` is not set.

## Build without any computer: GitHub Actions
Every push to `main` builds debug + release APKs in GitHub Actions (`.github/workflows/ci.yml`). Download them from
the run's **Artifacts** (kept 90 days). "Run workflow" on the CI page starts a build by hand at any time.
This is the recovery path if the laptop disappears.

## The owner's laptop (current daily build)
`scripts\1_build.bat` (Windows; uses the Android SDK/JDK that came with Unity) → `release\RetroVisionDanmark-<VER>.apk`,
log in `test\build_log.txt`. `scripts\_env.bat` holds SDK/ADB paths and `VER`.

## Signing — read this, it decides whether updates keep your data
Android only installs an update over an existing app if both are signed with **the same key**.
- Today the app is signed with the laptop's debug key: `C:\Users\Fener\.android\debug.keystore`
  (standard debug passwords: store `android`, alias `androiddebugkey`, key `android`).
- **Back this file up** (USB stick + a private cloud folder). If it is lost, the next version can only be installed
  after uninstalling the old one — settings, favourites and the brain's learning are lost unless restored from a
  backup (`MAINTENANCE.md` → Backups).
- To let GitHub Actions build APKs that update the installed app, the owner adds repository secrets
  (Settings → Secrets and variables → Actions): `RV_KEYSTORE_B64` = the keystore file in base64
  (`certutil -encode debug.keystore ks.txt` on Windows, keep only the base64 lines), optionally `RV_STORE_PASS`,
  `RV_KEY_ALIAS`, `RV_KEY_PASS`. Without the secret, CI APKs are signed with the runner's own key: they prove the
  code builds but cannot be installed over the TV's copy (uninstall first).
- Never commit a keystore (`.gitignore` blocks `*.keystore`, `*.jks`).
- **The certificate's public SHA-256 fingerprint is pinned in `SIGNING_FINGERPRINT.txt`**
  (`bbecf482…7115f431`, CN=Android Debug, valid until 2056). Check any APK with `python3 tools/apk_cert.py <apk>`
  (no SDK needed; reads APK Signature Scheme v2/v3 — `keytool -printcert -jarfile` shows nothing because the APKs have
  no v1 signature). CI fails if `docs/RetroVisionDanmark.apk` or the newest `release/arkiv` APK does not match; the
  Release workflow attaches a CI APK only when the owner's key is configured and the fingerprint matches.
- Never regenerate or replace the debug keystore. If it is ever lost: keep using the installed app, ask the owner,
  plan a key change deliberately (backup via `/backup` → uninstall → install new key → restore) — never by accident.

## Versioning
`versionName` = MAJOR.MINOR.PATCH, `versionCode` +1 every release. Three places must agree (CI checks):
`app/build.gradle`, `scripts/_env.bat` (`VER`), `MainActivity` (`"Version x.y.z"`). Git tag `v<versionName>`.

## Release (checklist)
1. Release PR: version bump + `CHANGELOG.md` entry. CI green, merged to `main`.
2. Build the APK from that exact `main` commit (laptop `1_build.bat`, or CI with the signing secret).
3. Install on the TV and run `scripts\20_regressionstest.bat` — every line PASS (`TESTING.md`).
4. Check the version on the device: `adb shell dumpsys package dk.sefblood.retrovision | findstr versionName`.
5. Copy the APK to `release/arkiv/RetroVisionDanmark-<ver>.apk` and `docs/RetroVisionDanmark.apk`, commit.
6. `python3 tools/apk_cert.py <apk>` must print the fingerprint in `SIGNING_FINGERPRINT.txt`; pull the installed copy
   (`scripts\43_hent_installeret_apk.bat`) and check it too.
7. Tag `v<ver>` and create the GitHub release with the verified APK (owner: GitHub → Releases → Draft a new release →
   tag `v<ver>` on the release commit → attach `release/arkiv/RetroVisionDanmark-<ver>.apk` → paste the CHANGELOG entry).
   Claude's session cannot create releases/tags (HTTP 403); ChatGPT/Gemini/owner can. The Release workflow adds a CI-built APK
   (`*-ci-build.apk`) only if the owner's signing secret exists and its fingerprint matches.

## Rollback
Every APK is in `release/arkiv/` and on the GitHub releases. Install an older one with `adb install -r -d <apk>`
(`-d` allows a lower version; same signing key required). Data keys are never renamed, so data survives.

## Future Android versions (migration procedure)
1. When Google raises the minimum target SDK (or a new Android TV version appears): on a branch, raise
   `compileSdk`/`targetSdk`, read the Android "behavior changes" page for that level, search the code for the
   affected APIs, build, run `./tools/run_tests.sh` + CI, then the on-TV regression test.
2. AGP/Gradle major upgrades (Dependabot ignores majors on purpose): upgrade AGP and Gradle together following the
   AGP compatibility table, fix the build, run all tests. Done on 2026-12-23: AGP 9.5.3 + Gradle 9.6.1 (the 2026-12-16 Dependabot attempt failed only because Gradle was not raised with it).
3. Never upgrade and add features in the same PR.
