@echo off
rem 2.1 long playback test, round 2 (after the transcode and VideoView fixes) on ALL devices: build, install, start channel 499 (Endless TV), then every minute for
rem %MIN% minutes record: is the app's player muted by the system (dumpsys audio), the app's own "lyd:" log lines,
rem picks (segment), memory, app alive. Output test\lyd2_<ip>.txt. Changes no TV settings.
chcp 65001 >nul
set MIN=120
call "%~dp01_build.bat"
cd /d "%~dp0\.."
findstr /c:"BUILD OK" test\build_log.txt >nul || exit /b 1
call "%~dp0_env.bat"
cd /d "%~dp0\.."
"%ADB%" connect 192.168.1.117:5555 >nul 2>&1
timeout /t 3 /nobreak >nul
set DEVS=
for /f "tokens=1" %%D in ('call "%ADB%" devices ^| findstr /c:"192.168.1." ^| findstr /e /c:"device"') do call :prep %%D
for /L %%N in (1,1,%MIN%) do call :round %%N
for %%D in (%DEVS%) do call :fin %%D
echo === 48 FAERDIG === > test\lyd2_done.txt
exit /b 0
:prep
set DEVS=%DEVS% %1
for /f "tokens=1 delims=:" %%H in ("%1") do set H=%%H
set L=test\lyd2_%H%.txt
echo === %DATE% %TIME% %1 === > %L%
"%ADB%" -s %1 install -r release\RetroVisionDanmark-%VER%.apk >> %L% 2>&1
"%ADB%" -s %1 shell dumpsys package %PK% | findstr /c:"versionName" /c:"userId=" >> %L%
"%ADB%" -s %1 shell am force-stop %PK%
"%ADB%" -s %1 shell am start -W -n %PK%/.MainActivity >nul 2>&1
timeout /t 20 /nobreak >nul
curl -s -m 5 "http://%H%:8765/perf?reset" >nul
curl -s -m 20 http://%H%:8765/backup > test\lyd2_%H%_backup_start.json
"%ADB%" -s %1 shell input keyevent 11 16 16
goto :eof
:round
for %%D in (%DEVS%) do call :sample %%D %1
timeout /t 55 /nobreak >nul
goto :eof
:sample
for /f "tokens=1 delims=:" %%H in ("%1") do set H=%%H
set L=test\lyd2_%H%.txt
echo --- min %2 %TIME% >> %L%
"%ADB%" -s %1 shell pidof %PK% >> %L% 2>&1 || echo APP KOERER IKKE >> %L%
"%ADB%" -s %1 shell dumpsys audio | findstr /i /c:"retrovision" /c:"muted" /c:"state:started" >> %L% 2>&1
"%ADB%" -s %1 shell dumpsys meminfo %PK% | findstr /c:"TOTAL PSS" >> %L% 2>&1
"%ADB%" -s %1 shell dumpsys activity activities | findstr /c:"mResumedActivity" >> %L% 2>&1
curl -s -m 8 http://%H%:8765/log | findstr /c:"lyd:" /c:"segment " /c:"picture ok" /c:"prepared" /c:"PLEX " /c:"genforbind" /c:"springer" /c:"omkodning" /c:"fanget" /c:"open " >> test\lyd2_%H%_events.txt
goto :eof
:fin
for /f "tokens=1 delims=:" %%H in ("%1") do set H=%%H
curl -s -m 20 http://%H%:8765/log > test\lyd2_%H%_applog.txt
"%ADB%" -s %1 logcat -d -b crash -t 50 > test\lyd2_%H%_crash.txt
"%ADB%" -s %1 shell dumpsys audio > test\lyd2_%H%_audio_slut.txt
"%ADB%" -s %1 shell dumpsys activity exit-info %PK% > test\lyd2_%H%_exit.txt
rem persistent history: the same Endless history must be there after a full app restart
curl -s -m 20 http://%H%:8765/backup > test\lyd2_%H%_backup_foer.json
"%ADB%" -s %1 shell am force-stop %PK%
"%ADB%" -s %1 shell am start -W -n %PK%/.MainActivity >nul 2>&1
timeout /t 25 /nobreak >nul
curl -s -m 20 http://%H%:8765/backup > test\lyd2_%H%_backup_efter.json
goto :eof
