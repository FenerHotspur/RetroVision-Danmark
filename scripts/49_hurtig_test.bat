@echo off
rem 2.1 quick device test (replaces the 2-hour run at the owner's request). ONE device at a time, because the
rem Chromecast sits on the Thomson TV's HDMI input and the TV can only show one of them.
rem Per device: Plex title with AC3 sound from 971 s (transcode path), Endless TV 4 min, sound sampled every 30 s,
rem then the history check (backup before/after a full app restart). Output test\q_<ip>_*.txt. No TV settings changed.
chcp 65001 >nul
call "%~dp01_build.bat"
cd /d "%~dp0\.."
findstr /c:"BUILD OK" test\build_log.txt >nul || (echo BUILD FAILED > test\q_done.txt & exit /b 1)
call "%~dp0_env.bat"
cd /d "%~dp0\.."
"%ADB%" connect 192.168.1.117:5555 >nul 2>&1
timeout /t 3 /nobreak >nul
set CC=
set TVD=
for /f "tokens=1" %%D in ('call "%ADB%" devices ^| findstr /c:"192.168.1.121" ^| findstr /e /c:"device"') do set CC=%%D
for /f "tokens=1" %%D in ('call "%ADB%" devices ^| findstr /c:"192.168.1.117" ^| findstr /e /c:"device"') do set TVD=%%D
if defined CC call :dev %CC% wake
if defined CC "%ADB%" -s %CC% shell input keyevent 3
if defined TVD call :dev %TVD% nowake
echo done > test\q_done.txt
exit /b 0

:dev
for /f "tokens=1 delims=:" %%H in ("%1") do set H=%%H
set L=test\q_%H%.txt
echo === %DATE% %TIME% %1 === > %L%
"%ADB%" -s %1 install -r release\RetroVisionDanmark-%VER%.apk >> %L% 2>&1
"%ADB%" -s %1 shell dumpsys package %PK% | findstr /c:"versionName" >> %L%
if "%2"=="wake" "%ADB%" -s %1 shell input keyevent 224
"%ADB%" -s %1 shell am force-stop %PK%
"%ADB%" -s %1 shell am start -W -n %PK%/.MainActivity >nul 2>&1
timeout /t 25 /nobreak >nul
curl -s -m 20 http://%H%:8765/backup > test\q_%H%_backup_start.json
echo --- A: Plex AC3 fra 971 s >> %L%
curl -s -m 5 "http://%H%:8765/t?m=plexplay&s=3834:971" >nul
for /L %%N in (1,1,4) do call :sample %1 A%%N
"%ADB%" -s %1 shell input keyevent 4
timeout /t 3 /nobreak >nul
echo --- B: Endless TV 499 >> %L%
"%ADB%" -s %1 shell input keyevent 11 16 16
for /L %%N in (1,1,8) do call :sample %1 B%%N
curl -s -m 20 http://%H%:8765/log > test\q_%H%_log.txt
"%ADB%" -s %1 logcat -d -b crash > test\q_%H%_crash.txt
"%ADB%" -s %1 shell dumpsys activity exit-info %PK% > test\q_%H%_exit.txt
echo --- C: historik efter genstart >> %L%
"%ADB%" -s %1 shell input keyevent 4
timeout /t 3 /nobreak >nul
curl -s -m 20 http://%H%:8765/backup > test\q_%H%_backup_foer.json
"%ADB%" -s %1 shell am force-stop %PK%
"%ADB%" -s %1 shell am start -W -n %PK%/.MainActivity >nul 2>&1
timeout /t 25 /nobreak >nul
curl -s -m 20 http://%H%:8765/backup > test\q_%H%_backup_efter.json
goto :eof

:sample
timeout /t 30 /nobreak >nul
echo --- %2 %TIME% >> %L%
"%ADB%" -s %1 shell pidof %PK% >> %L% 2>&1 || echo APP KOERER IKKE >> %L%
"%ADB%" -s %1 shell dumpsys audio | findstr /c:"state:started" >> %L% 2>&1
"%ADB%" -s %1 shell dumpsys activity activities | findstr /c:"topResumedActivity" >> %L% 2>&1
goto :eof
