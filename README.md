# RetroVision Danmark 📺

**Et retro-futuristisk TV fra en alternativ fremtid.** 1970'ernes TV-grafik, 80'ernes VHS-kultur og 90'ernes TV-nostalgi – bygget til Android TV og fjernbetjening.

▶ **Web-version:** https://fenerhotspur.github.io/RetroVision-Danmark/
⬇ **Android TV-app:** [release/RetroVisionDanmark-1.2.apk](release/RetroVisionDanmark-1.2.apk)

![VHS-butikken](docs/screenshot-vhs.jpg)
![NU – RetroVision-kanaler](docs/screenshot-nu.jpg)

## Hvad kan den?

| | Android TV | Web |
|---|:-:|:-:|
| Egne døgnkanaler RV1 Bio, RV2 TV, RV3 Tegnefilm (06:00–01:00, testbillede om natten) | ✅ | ✅ |
| VHS-butik med rigtige hylder, kassetteryg, forsider, gratis leje i 48 timer og "spol tilbage" | ✅ | ✅ |
| Live TV fra din egen M3U-playliste (standard: iptv-org's offentlige liste for Danmark) | ✅ | ✅ ¹ |
| Film, serier, musik, dokumentar og arkiv fra Internet Archive (public domain) | ✅ | ✅ |
| Favoritter, "Fortsæt hvor du slap" | ✅ | ✅ |
| Plex (login med kode), TV-guide (XMLTV), undertekster, profiler med børnelås | ✅ | – |
| Telefon-fjernbetjening, lokale videoer/USB, pauseskærm | ✅ | – |

¹ Browsere kan ikke afspille kanaler, der kun sender via usikker `http://` – det kan Android TV-appen.

Ingen kanaler er opfundet: hvad kilden ikke leverer, vises ikke. Studio-navnene på VHS-kassetterne er fiktive.

## Betjening (web)

Piletaster = D-pad · Enter = OK · Esc = Tilbage · M = detaljer · i afspilleren: ▲▼ skifter kanal, M = 4:3 CRT. Mus og touch virker også (klik to gange for at åbne, højreklik for detaljer).

## Byg Android-appen

Ren Java uden biblioteker (minSdk 24, targetSdk 34). `scripts\1_build.bat` bygger med Unity's Android-SDK; ellers virker `gradlew assembleRelease` med en almindelig Android-SDK. APK'en lander i `release\`.

---
Lavet af **SefBlood** · [Global Journeys](https://www.youtube.com/@sjourneydk) · [BA. Dågæn](https://www.youtube.com/@3405kmtilHolte)
