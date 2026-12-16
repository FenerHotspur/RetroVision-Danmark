# TROUBLESHOOTING.md — common problems and fixes

| Problem | Cause | Fix |
|---|---|---|
| `INSTALL_FAILED_UPDATE_INCOMPATIBLE` / "signatures do not match" | APK signed with a different key than the installed app (e.g. a CI build) | Use the APK signed with the owner's key (`BUILD_GUIDE.md` → Signing), or back up (`/backup`), uninstall, install, restore |
| `INSTALL_FAILED_VERSION_DOWNGRADE` | Installing an older version | `adb install -r -d <apk>` |
| Scripts say "TV NOT FOUND" | Wireless debugging off, IP/port changed, or laptop not paired | TV: Settings → Developer options → Wireless debugging ON. New device: "Pair device with pairing code" (`41_chromecast.bat` shows how). Thomson also answers on classic adb port 5555 |
| `failed to authenticate` on port 5555 | TV asks to allow the computer | Accept the dialog on the TV ("always allow") |
| Plex shelves empty / "Plex Server çalışmıyor" | Plex PC got a new IP (DHCP) or Plex not running | App finds it again (`Plex.relocate()`, at most once per minute); start Plex Media Server on the PC; re-login in Indstillinger if needed |
| No sound | TV audio output / volume, not the app (seen 2026-12-15) | Check TV volume and output device |
| Live channel shows "Genforbinder… (n/3)" then an error | Stream down or network lost | Automatic 3 retries (2/4/8 s); after that the stream is really unavailable — try another channel |
| Live TV list says "(gemt kopi · offline)" | Playlist could not be downloaded; last good copy used | Check internet / playlist URL; it refreshes by itself |
| Web version: channel does not play | Plain-http stream or no CORS on an HTTPS page | Browser limit; use the Android TV app |
| Menu feels slow on the Thomson TV | Weak MT7632 GPU | Indstillinger → Ydelse: Balanceret or Let; see ROADMAP #1 |
| UI looks soft on a 4K TV | Firmware renders all apps at 1920×1080 (`ro.surface_flinger.max_graphics_*`) — on both the Thomson and the Chromecast | Not fixable in the app; video still plays in 4K |
| App crashed | — | `adb logcat -b crash -d`, `/brain` → Diagnostik; report with the log in an issue (no secrets) |
| Lost settings after reinstall | Data is local to the app | Restore: AI-kontrolrum → "Gendan backup" (daily backups) or the PC copy from `scripts\19_backup_til_pc.bat` |
| CI fails on a Dependabot PR | Breaking update (e.g. AGP 9) | Do not merge; close with a note; plan it in ROADMAP |
