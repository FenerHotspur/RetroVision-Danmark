@echo off
rem 2.2 Chromecast (PRIMARY device) design + performance check: device facts, build, install, wake (HDMI-CEC puts
rem the TV on the Chromecast input), screenshots of home / focused row / rows view, /perf while pressing the remote,
rem gfxinfo frame stats. Output test\cc_*.txt / test\cc_g*.png. Changes no settings.
chcp 65001 >nul
call "%~dp01_build.bat"
cd /d "%~dp0\.."
findstr /c:"BUILD OK" test\build_log.txt >nul || (echo BUILD FAILED > test\cc_done.txt & exit /b 1)
call "%~dp0_env.bat"
cd /d "%~dp0\.."
set CCIP=192.168.1.104
set CCPORT=39509
"%ADB%" connect %CCIP%:%CCPORT% > test\cc_connect.txt 2>&1
timeout /t 3 /nobreak >nul
set D=
for /f "tokens=1" %%D in ('call "%ADB%" devices ^| findstr /c:"%CCIP%" ^| findstr /e /c:"device"') do set D=%%D
if not defined D ("%ADB%" mdns services > test\cc_mdns.txt 2>&1 & echo CHROMECAST IKKE FUNDET > test\cc_done.txt & exit /b 1)
set I=test\cc_info.txt
echo === %DATE% %TIME% %D% === > %I%
for %%P in (ro.product.manufacturer ro.product.model ro.product.device ro.product.name ro.build.version.release ro.build.version.sdk ro.build.id ro.build.version.security_patch ro.build.fingerprint ro.hardware ro.board.platform ro.soc.model ro.hardware.egl) do (
  echo %%P: >> %I%
  "%ADB%" -s %D% shell getprop %%P >> %I%
)
"%ADB%" -s %D% shell cat /proc/meminfo | findstr /c:"MemTotal" /c:"MemAvailable" >> %I%
"%ADB%" -s %D% shell dumpsys SurfaceFlinger | findstr /c:"GLES:" /c:"refresh-rate" /c:"vsync" >> %I%
"%ADB%" -s %D% shell dumpsys display | findstr /c:"mActiveMode" /c:"DisplayModeRecord" /c:"mDefaultModeId" >> %I%
"%ADB%" -s %D% shell dumpsys package com.google.android.apps.tv.launcherx | findstr /c:"versionName" >> %I%
"%ADB%" -s %D% install -r release\RetroVisionDanmark-%VER%.apk >> %I% 2>&1
"%ADB%" -s %D% shell dumpsys package %PK% | findstr /c:"versionName" >> %I%
"%ADB%" -s %D% shell input keyevent 224
"%ADB%" -s %D% shell am force-stop %PK%
"%ADB%" -s %D% shell am start -W -n %PK%/.MainActivity >> %I% 2>&1
timeout /t 25 /nobreak >nul
"%ADB%" -s %D% exec-out screencap -p > test\cc_g1_hjem.png
"%ADB%" -s %D% shell input keyevent 22 22
timeout /t 2 /nobreak >nul
"%ADB%" -s %D% exec-out screencap -p > test\cc_g0_rec.png
"%ADB%" -s %D% shell input keyevent 21 21
timeout /t 1 /nobreak >nul
"%ADB%" -s %D% shell input keyevent 20
timeout /t 3 /nobreak >nul
"%ADB%" -s %D% exec-out screencap -p > test\cc_g2_raekke.png
curl -s -m 5 "http://%CCIP%:8765/perf?reset" >nul
"%ADB%" -s %D% shell dumpsys gfxinfo %PK% reset >nul
for /L %%N in (1,1,6) do ("%ADB%" -s %D% shell input keyevent 22 & timeout /t 1 /nobreak >nul)
"%ADB%" -s %D% shell input keyevent 20
timeout /t 2 /nobreak >nul
"%ADB%" -s %D% exec-out screencap -p > test\cc_g3_raekker.png
for /L %%N in (1,1,6) do ("%ADB%" -s %D% shell input keyevent 21 & timeout /t 1 /nobreak >nul)
"%ADB%" -s %D% shell input keyevent 19
timeout /t 1 /nobreak >nul
curl -s -m 8 "http://%CCIP%:8765/perf" > test\cc_perf.txt
"%ADB%" -s %D% shell dumpsys gfxinfo %PK% > test\cc_gfx.txt
"%ADB%" -s %D% shell dumpsys meminfo %PK% | findstr /c:"TOTAL PSS" /c:"Graphics" >> test\cc_perf.txt
echo done > test\cc_done.txt
