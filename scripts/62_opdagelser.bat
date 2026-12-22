@echo off
rem 2.3 daily/evening picks only. Was: second round (upright box, comparable scroll test as in 58, cleans up the test collection): home shelves + info bar, memory before/after playback, collections, filter, English, ambient, night check, Plex search.
chcp 65001 >nul
if not exist "%~dp0..\test\ekstra3" mkdir "%~dp0..\test\ekstra3"
call "%~dp01_build.bat"
cd /d "%~dp0\.."
findstr /c:"BUILD OK" test\build_log.txt >nul || (echo BUILD FAILED > test\ekstra3\done.txt & exit /b 1)
call "%~dp0_env.bat"
cd /d "%~dp0\.."
set CCIP=192.168.1.104
"%ADB%" connect %CCIP%:39509 >nul 2>&1
set D=
for /f "tokens=1" %%D in ('call "%ADB%" devices ^| findstr /c:"%CCIP%" ^| findstr /e /c:"device"') do set D=%%D
if not defined D (echo IKKE FUNDET > test\ekstra3\done.txt & exit /b 1)
"%ADB%" -s %D% install -r release\RetroVisionDanmark-%VER%.apk > test\ekstra3\install.txt 2>&1
"%ADB%" -s %D% logcat -b crash -c
"%ADB%" -s %D% shell input keyevent 224
"%ADB%" -s %D% shell am force-stop %PK%
"%ADB%" -s %D% shell am start -W -n %PK%/.MainActivity >nul 2>&1
timeout /t 25 /nobreak >nul
"%ADB%" -s %D% shell input keyevent 20 20
timeout /t 3 /nobreak >nul
"%ADB%" -s %D% exec-out screencap -p > test\ekstra3\01_opdagelser.png
curl -s -m 5 "http://%CCIP%:8765/t?m=act&s=extras_log" >nul
timeout /t 8 /nobreak >nul
curl -s -m 8 "http://%CCIP%:8765/log" > test\ekstra3\log.txt
"%ADB%" -s %D% logcat -d -b crash > test\ekstra3\crash.txt
echo done > test\ekstra3\done.txt
