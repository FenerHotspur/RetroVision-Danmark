@echo off
rem 2.2 design check: build, install on both devices, then on the Thomson TV (the screen the TV shows by itself):
rem screenshots of home (hero), a focused row and the rows view + /perf of home rows while pressing the remote.
rem Output test\g_*.png (strip text before PNG header), test\g_perf.txt. Changes no TV settings.
chcp 65001 >nul
call "%~dp01_build.bat"
cd /d "%~dp0\.."
findstr /c:"BUILD OK" test\build_log.txt >nul || (echo BUILD FAILED > test\g_done.txt & exit /b 1)
call "%~dp0_env.bat"
cd /d "%~dp0\.."
"%ADB%" connect 192.168.1.117:5555 >nul 2>&1
timeout /t 3 /nobreak >nul
for /f "tokens=1" %%D in ('call "%ADB%" devices ^| findstr /c:"192.168.1.121" ^| findstr /e /c:"device"') do "%ADB%" -s %%D install -r release\RetroVisionDanmark-%VER%.apk > test\g_install_cc.txt 2>&1
set D=192.168.1.117:5555
"%ADB%" -s %D% install -r release\RetroVisionDanmark-%VER%.apk > test\g_install_tv.txt 2>&1
"%ADB%" -s %D% shell input keyevent 224
"%ADB%" -s %D% shell am force-stop %PK%
"%ADB%" -s %D% shell am start -W -n %PK%/.MainActivity >nul 2>&1
timeout /t 25 /nobreak >nul
"%ADB%" -s %D% exec-out screencap -p > test\g_1_hjem.png
"%ADB%" -s %D% shell input keyevent 20
timeout /t 3 /nobreak >nul
"%ADB%" -s %D% exec-out screencap -p > test\g_2_raekke.png
curl -s -m 5 "http://192.168.1.117:8765/perf?reset" >nul
for /L %%N in (1,1,6) do ("%ADB%" -s %D% shell input keyevent 22 & timeout /t 1 /nobreak >nul)
"%ADB%" -s %D% shell input keyevent 20
timeout /t 2 /nobreak >nul
"%ADB%" -s %D% exec-out screencap -p > test\g_3_raekker.png
for /L %%N in (1,1,6) do ("%ADB%" -s %D% shell input keyevent 21 & timeout /t 1 /nobreak >nul)
curl -s -m 8 "http://192.168.1.117:8765/perf" > test\g_perf.txt
echo done > test\g_done.txt
