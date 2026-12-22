@echo off
rem 2.3 second round (upright box, comparable scroll test as in 58, cleans up the test collection): home shelves + info bar, memory before/after playback, collections, filter, English, ambient, night check, Plex search.
chcp 65001 >nul
if not exist "%~dp0..\test\ekstra2" mkdir "%~dp0..\test\ekstra2"
call "%~dp01_build.bat"
cd /d "%~dp0\.."
findstr /c:"BUILD OK" test\build_log.txt >nul || (echo BUILD FAILED > test\ekstra2\done.txt & exit /b 1)
call "%~dp0_env.bat"
cd /d "%~dp0\.."
set CCIP=192.168.1.104
"%ADB%" connect %CCIP%:39509 >nul 2>&1
set D=
for /f "tokens=1" %%D in ('call "%ADB%" devices ^| findstr /c:"%CCIP%" ^| findstr /e /c:"device"') do set D=%%D
if not defined D (echo IKKE FUNDET > test\ekstra2\done.txt & exit /b 1)
"%ADB%" -s %D% install -r release\RetroVisionDanmark-%VER%.apk > test\ekstra2\install.txt 2>&1
"%ADB%" -s %D% logcat -b crash -c
"%ADB%" -s %D% shell input keyevent 224
"%ADB%" -s %D% shell am force-stop %PK%
"%ADB%" -s %D% shell am start -W -n %PK%/.MainActivity >nul 2>&1
timeout /t 25 /nobreak >nul
"%ADB%" -s %D% shell input keyevent 20 20
timeout /t 3 /nobreak >nul
"%ADB%" -s %D% exec-out screencap -p > test\ekstra2\01_opdagelser.png
curl -s -m 5 "http://%CCIP%:8765/t?m=act&s=extras_log" >nul
curl -s -m 5 "http://%CCIP%:8765/t?m=act&s=yvonne:2" >nul
timeout /t 12 /nobreak >nul
curl -s -m 5 "http://%CCIP%:8765/perf?reset" >nul
"%ADB%" -s %D% shell dumpsys gfxinfo %PK% reset >nul
for /L %%N in (1,1,12) do ("%ADB%" -s %D% shell input keyevent 22 & ping -n 1 -w 500 127.0.0.1 >nul)
"%ADB%" -s %D% shell input keyevent 20
for /L %%N in (1,1,8) do ("%ADB%" -s %D% shell input keyevent 22 & ping -n 1 -w 500 127.0.0.1 >nul)
"%ADB%" -s %D% shell dumpsys gfxinfo %PK% > test\ekstra2\gfx.txt
curl -s -m 8 "http://%CCIP%:8765/perf" > test\ekstra2\perf.txt
timeout /t 3 /nobreak >nul
"%ADB%" -s %D% exec-out screencap -p > test\ekstra2\02_kasse.png
curl -s -m 5 "http://%CCIP%:8765/t?m=act&s=yvonne:1" >nul
timeout /t 5 /nobreak >nul
"%ADB%" -s %D% exec-out screencap -p > test\ekstra2\03_kassetterum.png
"%ADB%" -s %D% shell input keyevent 23
"%ADB%" -s %D% shell input keyevent 22 22 22 22
"%ADB%" -s %D% shell input keyevent 23
timeout /t 2 /nobreak >nul
"%ADB%" -s %D% exec-out screencap -p > test\ekstra2\04_dialog.png
"%ADB%" -s %D% shell input keyevent 23
timeout /t 2 /nobreak >nul
"%ADB%" -s %D% exec-out screencap -p > test\ekstra2\05_ryddet.png
"%ADB%" -s %D% shell input keyevent 4 4
timeout /t 1 /nobreak >nul
curl -s -m 5 "http://%CCIP%:8765/t?m=act&s=saver_now" >nul
timeout /t 20 /nobreak >nul
"%ADB%" -s %D% exec-out screencap -p > test\ekstra2\06_ambient.png
"%ADB%" -s %D% shell input keyevent 4
curl -s -m 8 "http://%CCIP%:8765/log" > test\ekstra2\log.txt
curl -s -m 8 "http://%CCIP%:8765/backup" > test\ekstra2\backup.json
"%ADB%" -s %D% logcat -d -b crash > test\ekstra2\crash.txt
echo done > test\ekstra2\done.txt
