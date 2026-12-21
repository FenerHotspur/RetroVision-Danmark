@echo off
rem Read-only: Plex on this laptop answering? laptop IP, and the Chromecast app log.
cd /d "%~dp0\.."
curl -s -m 5 http://127.0.0.1:32400/identity > test\plex_nu.txt 2>&1
ipconfig | findstr /c:"IPv4" >> test\plex_nu.txt
curl -s -m 10 http://192.168.1.104:8765/log > test\cc_applog.txt 2>&1
echo done >> test\plex_nu.txt
