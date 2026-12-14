# RetroVision Danmark 📺

**Et retro-futuristisk TV fra en alternativ fremtid.** 1970'ernes TV-grafik, 80'ernes VHS-kultur og 90'ernes TV-nostalgi – bygget til Android TV og fjernbetjening.

▶ **Web-version:** https://fenerhotspur.github.io/RetroVision-Danmark/
⬇ **Android TV-app:** [release/RetroVisionDanmark-1.9.1.apk](release/RetroVisionDanmark-1.9.1.apk)

![VHS-butikken](docs/screenshot-vhs.jpg)
![NU – RetroVision-kanaler](docs/screenshot-nu.jpg)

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
