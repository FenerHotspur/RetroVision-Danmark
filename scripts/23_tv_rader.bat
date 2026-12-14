@echo off
rem Finds the TV's wireless-debugging port by itself (mDNS), installs the newest RetroVision,
rem 1.18: builds, installs and checks the home rows (tv_m01, tv_m12). Changes nothing else.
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
for /f "tokens=3 delims=	" %%A in ('findstr /c:"_adb-tls-connect" test\tv_mdns.txt ^| findstr /c:"%TVIP%"') do call :tryTV %%A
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
findstr /c:"BUILD OK" test\build_log.txt >nul || (echo BUILD FAILED >> "%LOG%" & echo === BITTI === >> "%LOG%" & exit /b 1)
%S% install -r release\RetroVisionDanmark-%VER%.apk >> "%LOG%" 2>&1
%S% shell am force-stop %PK%
%S% shell am start -W -n %PK%/.MainActivity >> "%LOG%" 2>&1
timeout /t 25 /nobreak >nul
%S% exec-out screencap -p > test\tv_m01.png
%S% shell input keyevent 20 20 20
timeout /t 6 /nobreak >nul
%S% exec-out screencap -p > test\tv_m12.png
timeout /t 2 /nobreak >nul
%S% exec-out screencap -p > test\tv_m13.png
timeout /t 2 /nobreak >nul
%S% exec-out screencap -p > test\tv_m14.png
%S% shell dumpsys meminfo %PK% | findstr /c:"TOTAL" >> "%LOG%"
%S% logcat -d -b crash -t 40 >> "%LOG%"
echo === BITTI === >> "%LOG%"
