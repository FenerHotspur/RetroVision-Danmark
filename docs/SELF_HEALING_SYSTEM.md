# Self-healing: what the app checks and repairs by itself (2.4)

Code: `HealthCore.java` (rules, unit-tested), `Health.java` (engine), `HealthActivity.java` (Mit RetroVision → Systemstatus),
`http://<tv>:8765/health` (same data as text, home network only). Nothing is sent off the device. The app never changes its own code
and never deletes favourites, tapes, history or settings.

## States
| State | Meaning |
|---|---|
| HEALTHY | works |
| WARNING | failed once or twice |
| RECOVERING | is being retried or repaired |
| DEGRADED | an outside service failed three times in a row |
| CRITICAL | app, data, backup, playback or storage failed three times in a row |

An outside service (Plex, YouTube, live TV, network) can never make the whole app worse than WARNING.

## Failure → what happens
| Failure | Recovery | Where |
|---|---|---|
| Crash right after start, twice in a row | third start is the safe mode: no screen extras, no autoplay, picture and list caches emptied, dialog "Prøv normalt igen" | `Health.start` |
| Settings file lost | newest backup is restored | `Health.data` |
| One damaged setting | value fetched from the newest backup that has it whole; the damaged text is kept as `<key>_skadet` | `Health.data` |
| Backup unusable | every night a backup is restored into a separate file and compared value by value | `Health.testBackup` |
| Plex away | requests fail at once for 2, 8, 20, then 60 s; saved lists are shown; shelves retry by themselves; new address searched for | `Backoff`, `Plex`, `Pages` |
| Plex login expired | the shelf says so and OK opens the login | `MainActivity.run` |
| Picture fails | tape with printed title instead; tried again after a minute; damaged files removed | `Img`, `VhsArt`, `Health.images` |
| Live channel drops | 3 reconnects (2/4/8 s), then a message with OK = try again | `PlayerActivity` |
| Endless TV title fails | next title; the source rests | `PlayerActivity.skipSeg`, `Brain.markFailed` |
| YouTube quota used up | saved shelves until the quota returns | `YtApi` |
| Less than 200 MB free | picture cache emptied, event written | `Health.storage` |

## Schedule (inside the existing night job, 03:30)
Every night: sources, data check, storage, backup and restore test. Sundays: picture files. The 1st: number of serious events.

## Not possible in an app
Installing an older version of itself: Android refuses a downgrade. See RECOVERY_PROCEDURES.md.
