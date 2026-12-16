# RetroVision Danmark 📺

**Et retro-futuristisk TV fra en alternativ fremtid.** 1970'ernes TV-grafik, 80'ernes VHS-kultur og 90'ernes TV-nostalgi – bygget til Android TV og fjernbetjening.
*A retro-futuristic television for Android TV / Google TV — plain Java, no third-party libraries, built to last.*

▶ **Web-version:** https://fenerhotspur.github.io/RetroVision-Danmark/
⬇ **Android TV-app:** [latest GitHub release](https://github.com/FenerHotspur/RetroVision-Danmark/releases/latest) · all versions in [`release/arkiv/`](release/arkiv/)
[![CI](https://github.com/FenerHotspur/RetroVision-Danmark/actions/workflows/ci.yml/badge.svg)](https://github.com/FenerHotspur/RetroVision-Danmark/actions/workflows/ci.yml)

![VHS-butikken](docs/screenshot-vhs.jpg)
![NU – RetroVision-kanaler](docs/screenshot-nu.jpg)

## Project status
A lifetime project: the owner intends to use RetroVision for decades. Reliability, preservation and the ability to
rebuild it without the original computer or any particular AI assistant come first. Tested devices: Thomson 4K
Android TV (MediaTek MT7632) and Chromecast with Google TV 4K (Android 14).

## Documentation map
| For | Read |
|---|---|
| Anyone changing the code (human or AI) | [`AGENTS.md`](AGENTS.md) — rules, workflow, protected areas |
| Claude / ChatGPT / Gemini collaboration | [`AI_MAINTENANCE.md`](AI_MAINTENANCE.md) · [`CLAUDE.md`](CLAUDE.md) · [`GEMINI.md`](GEMINI.md) |
| How the app works | [`ARCHITECTURE.md`](ARCHITECTURE.md) |
| Build, signing, release, recovery without the laptop | [`BUILD_GUIDE.md`](BUILD_GUIDE.md) |
| Tests and expected results | [`TESTING.md`](TESTING.md) |
| Backups, rollback | [`MAINTENANCE.md`](MAINTENANCE.md) |
| Problems and fixes | [`TROUBLESHOOTING.md`](TROUBLESHOOTING.md) · [`KNOWN_ISSUES.md`](KNOWN_ISSUES.md) |
| Priorities | [`ROADMAP.md`](ROADMAP.md) · history [`CHANGELOG.md`](CHANGELOG.md) · measurements [`PERFORMANCE_BASELINE.md`](PERFORMANCE_BASELINE.md) |

## Quick start
```
./tools/run_tests.sh          # unit tests, JDK 17 only
gradle assembleRelease        # Gradle 8.14.3 + Android SDK 34  (or let GitHub Actions build it)
adb install -r app/build/outputs/apk/release/app-release.apk
```
Signing matters for updates — see `BUILD_GUIDE.md` → Signing.

## Hvad kan den?

| | Android TV | Web |
|---|:-:|:-:|
| Egne døgnkanaler RV1 Bio, RV2 TV, RV3 Tegnefilm + RV4 "Min kanal" af dine favoritter (06:00–01:00, testbillede om natten) | ✅ | ✅ |
| Reklamepauser med ægte reklamer fra arkivet + RetroVision-ident mellem programmerne | ✅ | ✅ |
| Tekst-TV (side 100–700): RV nu & næste, vejret i København, DR-nyheder og sport, ugens TV | ✅ | ✅ ² |
| Live-forhåndsvisning i den store skærm, kanalvalg med taltaster, sov-timer | ✅ | ✅ |
| TV-guide med påmindelser (⏰) | ✅ | ✅ |
| VHS-butik med rigtige hylder, kassetteryg, forsider, gratis leje i 48 timer og "spol tilbage" | ✅ | ✅ |
| Dine egne Plex-film som VHS-bånd: originalplakat som forside, rigtigt studie og aldersgrænse på ryggen, scenebilleder på bagsiden | ✅ | ✅ |
| Endeløs TV (kanal 499): tilfældigt indhold fra Plex, DANISH TV, live TV og RV1–RV3, startet et tilfældigt sted – kanalknappen giver nyt indhold hver gang – med stations-ident, programskilt og kanallogo – gentager ikke det, du lige har set | ✅ | – |
| DANISH TV (kanal 600+): offentlige videoer fra officielle danske YouTube-kanaler via YouTubes egne kanal-feeds og indlejrede afspiller; tilføj selv flere kanaler | ✅ | – |
| Plex TV: hvert film- og TV-bibliotek på din Plex som døgnkanal (du lander midt i en film), plus "Plex Zap" med tilfældige minutter fra dine film | ✅ | – |
| Temaer: Klassisk, Polarstation, Rumskib, 90'er-jul og Vilde Vesten (farver, rammer, pynt og sektionsnavne) | ✅ | – |
| Live TV fra din egen M3U-playliste (standard: iptv-org's offentlige liste for Danmark) | ✅ | ✅ ¹ |
| Film, serier, musik, dokumentar og arkiv fra Internet Archive (public domain) | ✅ | ✅ |
| Favoritter, "Fortsæt hvor du slap" | ✅ | ✅ |
| Plex (login med kode) | ✅ | ✅ ³ |
| XMLTV-guide til M3U-kanaler | ✅ | ✅ ³ |
| Undertekster, profiler med børnelås og daglig skærmtid for børn | ✅ | – |
| RetroVision-kanaler på Android TV's startskærm | ✅ | – |
| Installerbar som app (telefon, iPad, PC) | – | ✅ |
| Telefon-fjernbetjening, lokale videoer/USB, pauseskærm | ✅ | – |

¹ Browsere kan ikke afspille kanaler, der kun sender via usikker `http://` – det kan Android TV-appen.
² DR's nyheder og sport kan kun hentes i Android TV-appen; browseren blokerer dem.
³ Plex-serveren skal kunne nås via https (plex.direct), og XMLTV-adressen skal tillade adgang fra browseren.

Ingen kanaler er opfundet: hvad kilden ikke leverer, vises ikke. Studio-navnene på VHS-kassetterne er fiktive.

## Betjening (web)

Piletaster = D-pad · Enter = OK · Esc = Tilbage · M = detaljer · 0–9 = kanalvalg · i afspilleren: ▲▼ skifter kanal, M = 4:3 CRT · i Tekst-TV: tast sidenummer, R/G/Y/B = farveknapper. Mus og touch virker også (klik to gange for at åbne, højreklik for detaljer).

## Byg Android-appen

Ren Java uden biblioteker (minSdk 24, targetSdk 34). `scripts\1_build.bat` bygger med Unity's Android-SDK; ellers virker `gradlew assembleRelease` med en almindelig Android-SDK. APK'en lander i `release\`.

---
Lavet af **SefBlood** · [Global Journeys](https://www.youtube.com/@sjourneydk) · [BA. Dågæn](https://www.youtube.com/@3405kmtilHolte)
