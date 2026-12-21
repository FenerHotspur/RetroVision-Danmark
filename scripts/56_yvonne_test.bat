@echo off
rem 2.3 Yvonnes Video on the Chromecast: build, install, open the room, screenshots of shelves / buttons / tabs,
rem gfxinfo while moving along a shelf. Output test\yv_*.png, test\yv_gfx.txt, test\yv_log.txt.
chcp 65001 >nul
call "%~dp01_build.bat"
cd /d "%~dp0\.."
findstr /c:"BUILD OK" test\build_log.txt >nul || (echo BUILD FAILED > test\yv_done.txt & exit /b 1)
call "%~dp0_env.bat"
cd /d "%~dp0\.."
set CCIP=192.168.1.104
"%ADB%" connect %CCIP%:39509 >nul 2>&1
set D=
for /f "tokens=1" %%D in ('call "%ADB%" devices ^| findstr /c:"%CCIP%" ^| findstr /e /c:"device"') do set D=%%D
if not defined D (echo IKKE FUNDET > test\yv_done.txt & exit /b 1)
"%ADB%" -s %D% install -r release\RetroVisionDanmark-%VER%.apk > test\yv_install.txt 2>&1
"%ADB%" -s %D% shell input keyevent 224
"%ADB%" -s %D% shell am force-stop %PK%
"%ADB%" -s %D% shell am start -W -n %PK%/.MainActivity >nul 2>&1
timeout /t 22 /nobreak >nul
curl -s -m 5 "http://%CCIP%:8765/t?m=act&s=yvonne:5" >nul
timeout /t 10 /nobreak >nul
"%ADB%" -s %D% exec-out screencap -p > test\yv_1.png
"%ADB%" -s %D% shell dumpsys gfxinfo %PK% reset >nul
for /L %%N in (1,1,5) do ("%ADB%" -s %D% shell input keyevent 22 & timeout /t 1 /nobreak >nul)
"%ADB%" -s %D% shell input keyevent 20
timeout /t 1 /nobreak >nul
for /L %%N in (1,1,4) do ("%ADB%" -s %D% shell input keyevent 22 & timeout /t 1 /nobreak >nul)
"%ADB%" -s %D% shell dumpsys gfxinfo %PK% > test\yv_gfx.txt
"%ADB%" -s %D% exec-out screencap -p > test\yv_2.png
"%ADB%" -s %D% shell input keyevent 19 19 22
timeout /t 2 /nobreak >nul
"%ADB%" -s %D% exec-out screencap -p > test\yv_3_knap.png
"%ADB%" -s %D% shell input keyevent 23
timeout /t 2 /nobreak >nul
"%ADB%" -s %D% exec-out screencap -p > test\yv_4_gemt.png
"%ADB%" -s %D% shell input keyevent 23
"%ADB%" -s %D% shell input keyevent 19 21 21 21 21
timeout /t 2 /nobreak >nul
"%ADB%" -s %D% shell input keyevent 23
timeout /t 4 /nobreak >nul
"%ADB%" -s %D% exec-out screencap -p > test\yv_5_samling.png
curl -s -m 8 "http://%CCIP%:8765/log" > test\yv_log.txt
"%ADB%" -s %D% logcat -d -b crash > test\yv_crash.txt
echo done > test\yv_done.txt
