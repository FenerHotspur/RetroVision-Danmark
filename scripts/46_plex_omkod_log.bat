@echo off
rem Read-only: the Plex Media Server log lines about transcoding (decisions, errors, timings) -> test\plex_tc_log.txt.
rem Tokens are blanked. Changes nothing in Plex.
chcp 65001 >nul
cd /d "%~dp0\.."
set "PL=%LOCALAPPDATA%\Plex Media Server\Logs\Plex Media Server.log"
powershell -NoProfile -Command "Get-Content -LiteralPath $env:PL -Tail 20000 | Select-String -Pattern 'rv-|transcode/universal|MDE|Streaming Brain|Transcoder.*(error|exit|start)|ERROR|WARN' | ForEach-Object { $_.Line -replace 'X-Plex-Token=[^&\s]+','X-Plex-Token=***' -replace 'token=[^&\s]+','token=***' } | Select-Object -Last 4000 | Set-Content -Encoding UTF8 test\plex_tc_log.txt"
dir "%LOCALAPPDATA%\Plex Media Server\Logs" > test\plex_tc_logs_dir.txt
echo done > test\plex_tc_done.txt
