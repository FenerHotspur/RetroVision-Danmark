@echo off
rem Finds the TV's wireless-debugging port by itself (mDNS), installs the newest RetroVision,
rem opens the VHS store and saves screenshots + whether Plex is signed in. Nothing else.
chcp 65001 >nul
call "%~dp0_env.bat"
cd /d "%~dp0\.."
set LOG=%cd%\test\tv_log.txt
echo === %DATE% %TIME% === > "%LOG%"
set TVIP=192.168.1.
"%ADB%" start-server >nul 2>&1
timeout /t 6 /nobreak >nul
"%ADB%" mdns services > test\tv_mdns.txt 2>&1
type test\tv_mdns.txt >> "%LOG%"
set FOUND=
for /f "tokens=*" %%L in ('findstr /c:"_adb-tls-connect" test\tv_mdns.txt ^| findstr /c:"%TVIP%"') do set FOUND=%%L
for /f "tokens=3" %%A in ("%FOUND%") do set TV=%%A
echo TV=%TV% >> "%LOG%"
"%ADB%" connect %TV% >> "%LOG%" 2>&1
set S="%ADB%" -s %TV%
%S% get-state >> "%LOG%" 2>&1
if errorlevel 1 (echo TV NOT REACHABLE - kablosuz hata ayiklama kapali >> "%LOG%" & echo === BITTI === >> "%LOG%" & exit /b 2)
%S% install -r release\RetroVisionDanmark-%VER%.apk >> "%LOG%" 2>&1
%S% logcat -c
%S% shell am force-stop %PK%
%S% shell am start -W -n %PK%/.MainActivity >> "%LOG%" 2>&1
%S% shell run-as %PK% cat shared_prefs/rv.xml | findstr /i "pbase pname" > test\tv_plex.txt 2>&1
timeout /t 12 /nobreak >nul
%S% shell input keyevent 19
timeout /t 1 /nobreak >nul
%S% shell input keyevent 22
%S% shell input keyevent 22
timeout /t 12 /nobreak >nul
%S% shell input keyevent 20
timeout /t 8 /nobreak >nul
%S% exec-out screencap -p > test\tv_vhs1.png
%S% shell input keyevent 22
%S% shell input keyevent 22
%S% shell input keyevent 22
timeout /t 5 /nobreak >nul
%S% exec-out screencap -p > test\tv_vhs2.png
%S% shell input keyevent 20
timeout /t 5 /nobreak >nul
%S% exec-out screencap -p > test\tv_vhs3.png
%S% shell input keyevent 23
timeout /t 4 /nobreak >nul
%S% exec-out screencap -p > test\tv_vhs4.png
%S% logcat -d -b crash -t 40 >> "%LOG%"
echo === BITTI === >> "%LOG%"
