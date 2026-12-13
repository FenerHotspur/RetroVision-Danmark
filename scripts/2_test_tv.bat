@echo off
rem Installs ONLY dk.sefblood.retrovision on the Thomson TV and walks through the sections. Touches nothing else.
chcp 65001 >nul
call "%~dp0_env.bat"
cd /d "%~dp0\.."
set LOG=%cd%\test\test_log.txt
set S="%ADB%" -s %TV%
echo === %DATE% %TIME% === > "%LOG%"
"%ADB%" connect %TV% >> "%LOG%" 2>&1
%S% get-state >> "%LOG%" 2>&1
if errorlevel 1 (echo TV NOT REACHABLE >> "%LOG%" & echo === BITTI === >> "%LOG%" & exit /b 2)
%S% install -r release\RetroVisionDanmark-%VER%.apk >> "%LOG%" 2>&1
%S% logcat -c
%S% shell am force-stop %PK%
echo --- cold start >> "%LOG%"
%S% shell am start -W -n %PK%/.MainActivity >> "%LOG%" 2>&1
timeout /t 9 /nobreak >nul
%S% exec-out screencap -p > test\01_nu.png
%S% shell input keyevent 20
%S% shell input keyevent 20
%S% shell input keyevent 22
timeout /t 2 /nobreak >nul
%S% exec-out screencap -p > test\02_nu_rows.png
%S% shell input keyevent 4
%S% shell input keyevent 22
timeout /t 8 /nobreak >nul
%S% exec-out screencap -p > test\03_live.png
%S% shell input keyevent 22
timeout /t 8 /nobreak >nul
%S% shell input keyevent 20
%S% shell input keyevent 20
%S% shell input keyevent 20
timeout /t 2 /nobreak >nul
%S% exec-out screencap -p > test\04_vhs.png
%S% shell input keyevent 82
timeout /t 2 /nobreak >nul
%S% exec-out screencap -p > test\05_vhs_detail.png
%S% shell input keyevent 4
%S% shell input keyevent 4
%S% shell input keyevent 22
timeout /t 7 /nobreak >nul
%S% shell input keyevent 20
timeout /t 1 /nobreak >nul
%S% exec-out screencap -p > test\06_film.png
%S% shell input keyevent 23
timeout /t 15 /nobreak >nul
%S% exec-out screencap -p > test\07_player_film.png
%S% shell input keyevent 4
timeout /t 2 /nobreak >nul
%S% shell input keyevent 4
for /l %%i in (1,1,7) do %S% shell input keyevent 22
timeout /t 2 /nobreak >nul
%S% exec-out screencap -p > test\08_settings.png
%S% shell input keyevent 4
timeout /t 1 /nobreak >nul
%S% shell input keyevent 22
timeout /t 6 /nobreak >nul
%S% shell input keyevent 20
%S% shell input keyevent 23
timeout /t 15 /nobreak >nul
%S% exec-out screencap -p > test\09_player_live.png
%S% shell input keyevent 19
timeout /t 10 /nobreak >nul
%S% exec-out screencap -p > test\10_player_zap.png
%S% shell input keyevent 4
timeout /t 2 /nobreak >nul
echo --- gfx >> "%LOG%"
%S% shell dumpsys gfxinfo %PK% | findstr /i "Total.frames Janky.frames: 50th.percentile 90th.percentile" >> "%LOG%"
%S% shell dumpsys meminfo %PK% | findstr /i /c:"TOTAL PSS" /c:"TOTAL:" >> "%LOG%"
echo --- crash >> "%LOG%"
%S% logcat -d -b crash -t 80 >> "%LOG%"
%S% logcat -d -s AndroidRuntime:E MediaPlayer:E >> "%LOG%"
echo --- alive >> "%LOG%"
%S% shell pidof %PK% >> "%LOG%"
echo === BITTI === >> "%LOG%"
