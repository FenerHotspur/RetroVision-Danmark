@echo off
rem Design audit: skaermdata (wm size/density/display modes) + 14 skaermbilleder test\d01..d14 af den installerede app. Installerer intet.
chcp 65001 >nul
call "%~dp0_env.bat"
cd /d "%~dp0\.."
call "%~dp01_build.bat"
cd /d "%~dp0\.."
set LOG=%cd%\test\tv_log.txt
type test\build_log.txt > test\tv_log_build.txt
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
if errorlevel 1 (echo TV NOT REACHABLE - kablosuz hata ayiklama kapali >> "%LOG%" & echo === BITTI === >> "%LOG%" & exit /b 2)
for /f "tokens=1 delims=:" %%H in ("%TV%") do set TVH=%%H
echo --- skaerm: >> "%LOG%"
%S% shell wm size >> "%LOG%"
%S% shell wm density >> "%LOG%"
%S% shell dumpsys display | findstr /c:"mBaseDisplayInfo" /c:"supportedModes" /c:"mActiveModeId" >> "%LOG%"
%S% shell dumpsys package %PK% | findstr /c:"versionName" >> "%LOG%"
%S% shell am force-stop %PK%
%S% shell am start -W -n %PK%/.MainActivity >> "%LOG%" 2>&1
timeout /t 25 /nobreak >nul
call :shot d01_hjem
%S% shell input keyevent 21
timeout /t 2 /nobreak >nul
call :shot d02_sidemenu
%S% shell input keyevent 20 20
timeout /t 2 /nobreak >nul
call :shot d03_sidemenu_se
%S% shell input keyevent 22
timeout /t 4 /nobreak >nul
call :shot d04_side
%S% shell input keyevent 20
timeout /t 3 /nobreak >nul
call :shot d05_raekke_fokus
%S% shell input keyevent 22 22 22
timeout /t 3 /nobreak >nul
call :shot d06_raekke_hoejre
%S% shell input keyevent 82
timeout /t 4 /nobreak >nul
call :shot d07_detaljer
%S% shell input keyevent 4
timeout /t 2 /nobreak >nul
curl -s -m 8 "http://%TVH%:8765/t?m=search&s=dracula" >nul
timeout /t 12 /nobreak >nul
call :shot d08_vhs_soeg
%S% shell input keyevent 20 20
timeout /t 3 /nobreak >nul
call :shot d09_vhs_hylde
%S% shell input keyevent 172
timeout /t 6 /nobreak >nul
call :shot d10_guide
%S% shell input keyevent 4
timeout /t 3 /nobreak >nul
%S% shell input keyevent 11 16 16
timeout /t 20 /nobreak >nul
call :shot d11_afspil_499
%S% shell input keyevent 23
timeout /t 2 /nobreak >nul
call :shot d12_afspil_osd
%S% shell input keyevent 166
timeout /t 3 /nobreak >nul
call :shot d13_kanalskift
%S% shell input keyevent 4
timeout /t 3 /nobreak >nul
%S% shell input keyevent 4
timeout /t 3 /nobreak >nul
call :shot d14_tilbage
%S% logcat -d -b crash -t 40 >> "%LOG%"
echo === BITTI === >> "%LOG%"
exit /b 0
:shot
%S% exec-out screencap -p > test\%1.png
echo shot %1 >> "%LOG%"
goto :eof
