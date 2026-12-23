# Backup and restoration

- Contents: every setting, favourite, tape, collection, history and learning. Never Plex token, YouTube/TMDB key, passwords or add-on addresses.
- Format: JSON, `{"_schema":16,"prefs":{"<key>":{"t":"s|i|l|b|f|set","v":…}}}`. Written to a temporary file, read back, then renamed.
- Where: app folder on the TV (10 newest days), and on the PC with `scripts/19_backup_til_pc.bat`.
- **Uninstalling the app deletes the backups on the TV.** Run script 19 first.
- The copy fetched over the Wi-Fi has logins inside channel addresses masked, so add an Xtream playlist again after restoring from it.
- Restore: Indstillinger → AI-kontrolrum → Gendan backup. Current logins are kept.
- Test: each night, and with Systemstatus → Reparer nu. The line "Backup" shows when and how many values.
- Upgrades: `Backup.migrate` writes a backup before any change of the data format.
