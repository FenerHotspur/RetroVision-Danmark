# Integrations: what each is used for, and what happens without it

| Service | Code | Key | Without it |
|---|---|---|---|
| Plex Media Server | `Plex`, `PlexTV`, `Pages` | own login | saved lists; archive, YouTube and live TV go on |
| YouTube Data API v3 | `YtApi` | own free key | open channel feeds (`DanishTV`) |
| YouTube player | `PlayerActivity` (official IFrame) | none | YouTube titles are skipped |
| Internet Archive | `Archive`, `Schedule` | none | own channels and VHS store are empty; saved plan is used |
| M3U / Xtream | `M3U` | own | offline copy of the list |
| XMLTV | `Epg` | none | the guide shows own channels only |
| Cinemeta, OpenSubtitles add-ons | `Addons` | none | no film catalogue |
| Wikipedia | `Posters` | none | the archive picture on the shop's sleeve |
| Open-Meteo, DR and Good News RSS | `Ticker`, `TeletextActivity` | none | pages say that the source doesn't answer |
| TMDB | `Tmdb` | own free key | optional |

Each provider returns the same `Item`, so one can be replaced without touching the screens.
Holte Station, AntTube One and Future Television are separate products; RetroVision shares no code or data with them.
