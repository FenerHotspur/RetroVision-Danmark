@echo off
chcp 65001 >nul
call "%~dp01_build.bat"
rem Finds the TV's wireless-debugging port by itself (mDNS), installs the newest RetroVision,
rem 2.0.1: bygger, installerer og maaler HVAD der beder om nye billeder i tomgang. : kold/varm start, tomgang, menu-ydelse, kanalskift, hukommelse under afspilning, lav-hukommelse-signal, 5 min afspilning. Aendrer intet (installerer ikke).
chcp 65001 >nul
call "%~dp0_env.bat"
cd /d "%~dp0\.."
set LOG=%cd%\test\hvorfor.txt
echo === %DATE% %TIME% === > "%LOG%"
set TVIP=192.168.1.
"%ADB%" start-server >nul 2>&1
timeout /t 6 /nobreak >nul
"%ADB%" mdns services > test\tv_mdns.txt 2>&1
type test\tv_mdns.txt >> "%LOG%"
set FOUND=
set TV=
for /f "tokens=3 delims=	" %%A in ('findstr /c:"_adb-tls-connect" /c:"_adb._tcp" test\tv_mdns.txt ^| findstr /c:"%TVIP%"') do call :tryTV %%A
goto :tvdone
:tryTV
if defined TV goto :eof
"%ADB%" connect %1 > test\tv_try.txt 2>&1
type test\tv_try.txt >> "%LOG%"
findstr /c:"connected to" test\tv_try.txt >nul && set TV=%1
goto :eof
:tvdone
echo TV=%TV% >> "%LOG%"
"%ADB%" connect %TV% >> "%LOG%" 2>&1
set S="%ADB%" -s %TV%
%S% get-state >> "%LOG%" 2>&1
for /f "tokens=1 delims=:" %%H in ("%TV%") do set TVH=%%H
"%ADB%" -s %TV% install -r release\RetroVisionDanmark-%VER%.apk >> "%LOG%" 2>&1
%S% shell dumpsys package %PK% | findstr /c:"versionName" >> "%LOG%"
%S% shell am force-stop %PK%
%S% shell am start -W -n %PK%/.MainActivity >nul 2>&1
timeout /t 25 /nobreak >nul
%S% shell dumpsys gfxinfo %PK% reset >nul
curl -s -m 5 "http://%TVH%:8765/perf?reset&deep" >nul
timeout /t 15 /nobreak >nul
echo --- hjem tomgang 15 s: >> "%LOG%"
%S% shell dumpsys gfxinfo %PK% | findstr /c:"Total frames" /c:"Janky frames" /c:"90th percentile" >> "%LOG%"
curl -s -m 5 http://%TVH%:8765/perf >> "%LOG%"
curl -s -m 8 "http://%TVH%:8765/t?m=search&s=dracula" >nul
timeout /t 15 /nobreak >nul
%S% shell dumpsys gfxinfo %PK% reset >nul
curl -s -m 5 "http://%TVH%:8765/perf?reset&deep" >nul
timeout /t 15 /nobreak >nul
echo --- VHS tomgang 15 s: >> "%LOG%"
%S% shell dumpsys gfxinfo %PK% | findstr /c:"Total frames" /c:"Janky frames" /c:"90th percentile" >> "%LOG%"
curl -s -m 5 http://%TVH%:8765/perf >> "%LOG%"
%S% shell input keyevent 20 20
timeout /t 8 /nobreak >nul
%S% shell dumpsys gfxinfo %PK% reset >nul
curl -s -m 5 "http://%TVH%:8765/perf?reset&deep" >nul
timeout /t 15 /nobreak >nul
echo --- VHS hylde tomgang 15 s: >> "%LOG%"
%S% shell dumpsys gfxinfo %PK% | findstr /c:"Total frames" /c:"Janky frames" /c:"90th percentile" >> "%LOG%"
curl -s -m 5 http://%TVH%:8765/perf >> "%LOG%"
%S% exec-out screencap -p > test\hvorfor.png
echo === BITTI === >> "%LOG%"
