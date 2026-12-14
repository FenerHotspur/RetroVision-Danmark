@echo off
rem Addon-protokol proever: henter rigtige svar fra Cinemeta og OpenSubtitles v3 (kun laesning).
cd /d "%~dp0\.."
curl -s -m 15 https://v3-cinemeta.strem.io/manifest.json > test\addon_cm_manifest.json
curl -s -m 15 "https://v3-cinemeta.strem.io/catalog/movie/top.json" > test\addon_cm_top.json
curl -s -m 15 "https://v3-cinemeta.strem.io/catalog/movie/top/skip=50.json" > test\addon_cm_top50.json
curl -s -m 15 "https://v3-cinemeta.strem.io/catalog/movie/top/genre=Horror.json" > test\addon_cm_horror.json
curl -s -m 15 "https://v3-cinemeta.strem.io/catalog/movie/top/search=nosferatu.json" > test\addon_cm_search.json
curl -s -m 15 "https://v3-cinemeta.strem.io/meta/movie/tt0013442.json" > test\addon_cm_meta.json
curl -s -m 15 https://opensubtitles-v3.strem.io/manifest.json > test\addon_os_manifest.json
curl -s -m 20 "https://opensubtitles-v3.strem.io/subtitles/movie/tt0013442.json" > test\addon_os_subs.json
echo done > test\addon_done.txt
