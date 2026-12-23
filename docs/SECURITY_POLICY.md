# Security

- No secrets in the repository. Keys and tokens live in the app's private settings; backups leave them out.
- `Redact` removes tokens, passwords, Xtream logins and Google keys from everything logged or shown on the diagnostics pages (tests/CoreTest.java).
- The phone remote and diagnostics (port 8765) run only while the app is open, answer private network addresses only, and refuse requests from other web sites and foreign host names. **Anyone on the home Wi-Fi can use them**; there is no password.
- Voksen 18+ needs the PIN each time, doesn't exist in child profiles, and leaves nothing in the app's history. Plex keeps its own history.
- Cleartext http is allowed because a local Plex server uses it.
- No analytics, no accounts, no data sent to third parties beyond the services the viewer uses.
