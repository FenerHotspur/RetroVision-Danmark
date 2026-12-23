# Recovery procedures

1. **Something doesn't work:** Mit RetroVision → Systemstatus → Reparer nu.
2. **The app won't start:** start it three times; the third start is the safe mode.
3. **A new version is bad:** source state before each release is a branch `backup/<version>` (2.3.0: `backup/2.3.0`), APKs are in `release/arkiv/`.
   - Keeps all data: `git checkout backup/2.3.0`, raise `versionCode` above the installed one, build with `scripts/1_build.bat`, install as an update.
   - Without building: run script 19 (backup to PC), uninstall, install the archived APK, restore. Plex and YouTube logins must be entered again.
4. **Web page:** revert the merge commit on `main` with a pull request; GitHub Pages publishes the older page.
5. **Signing key lost:** no update can be installed any more. Keep a copy of `debug.keystore` (BUILD_GUIDE.md).
