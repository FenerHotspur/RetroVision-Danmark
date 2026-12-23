@echo off
rem 2.4: the installed version is measured first, then 2.4 is built, installed and measured the same way; then the new functions on the real Chromecast.
chcp 65001 >nul
call "%~dp0_env.bat"
cd /d "%~dp0\.."
set O=test\v24
if not exist %O% mkdir %O%
if exist %O%\before_gfx.txt (if not exist test\v24_foer mkdir test\v24_foer & move /y %O%\before_* test\v24_foer >nul)
del /q %O%\* 2>nul
set CCIP=192.168.1.104
set CCPORT=39509
"%ADB%" connect %CCIP%:%CCPORT% > %O%\connect.txt 2>&1
set D=
for /f "tokens=1" %%D in ('call "%ADB%" devices ^| findstr /c:"%CCIP%" ^| findstr /e /c:"device"') do set D=%%D
if not defined D (echo IKKE FUNDET > %O%\done.txt & exit /b 1)
"%ADB%" -s %D% shell input keyevent 224
"%ADB%" -s %D% shell dumpsys package %PK% | findstr /c:"versionName" /c:"versionCode" /c:"firstInstallTime" > %O%\before_version.txt
call "%~dp01_build.bat"
cd /d "%~dp0\.."
findstr /c:"BUILD OK" test\build_log.txt >nul || (echo BUILD FAILED > %O%\done.txt & exit /b 1)
"%ADB%" -s %D% install -r release\RetroVisionDanmark-%VER%.apk > %O%\install.txt 2>&1
"%ADB%" -s %D% shell dumpsys package %PK% | findstr /c:"versionName" /c:"versionCode" /c:"firstInstallTime" > %O%\after_version.txt
"%ADB%" -s %D% logcat -b crash -c
call :measure after
rem ---- functions
call :start 24
call :act yvonne:0
call :wait 12
call :shot 30_yv_hjem
"%ADB%" -s %D% shell input keyevent 22 22
call :wait 3
call :shot 31_yv_hjem2
"%ADB%" -s %D% shell input keyevent 20
call :wait 3
call :shot 32_yv_raekke2
call :act yvonne:2
call :wait 5
"%ADB%" -s %D% shell input keyevent 22 22 22
call :wait 3
call :shot 33_yv_film
call :act yvonne:4
call :wait 6
call :shot 34_yv_youtube
call :act yvonne:1
call :wait 4
call :shot 35_yv_samling
"%ADB%" -s %D% shell input keyevent 4
"%ADB%" -s %D% shell input keyevent 4
call :act nav:2:
call :wait 10
"%ADB%" -s %D% shell input keyevent 20
call :wait 4
call :shot 36_vhs_butik
"%ADB%" -s %D% shell input keyevent 20
"%ADB%" -s %D% shell input keyevent 20
call :wait 4
call :shot 37_vhs_rygge
call :act health
call :wait 3
call :shot 40_status
"%ADB%" -s %D% shell input keyevent 23
call :wait 14
call :shot 41_repareret
"%ADB%" -s %D% shell input keyevent 4
"%ADB%" -s %D% shell input keyevent 4
curl -s -m 8 "http://%CCIP%:8765/health" > %O%\health.txt
call :act adult
call :wait 3
call :shot 42_voksen_pin
"%ADB%" -s %D% shell input keyevent 4
"%ADB%" -s %D% shell input keyevent 4
rem home: focus after playback of an archive film (Plex may be off)
call :start 26
"%ADB%" -s %D% shell input keyevent 20
"%ADB%" -s %D% shell input keyevent 20
"%ADB%" -s %D% shell input keyevent 22
call :wait 3
call :shot 50_foer
"%ADB%" -s %D% shell input keyevent 23
call :wait 16
call :shot 51_afspil
"%ADB%" -s %D% shell dumpsys activity activities | findstr /c:"Hist " | findstr /c:"%PK%" > %O%\stack.txt
"%ADB%" -s %D% shell input keyevent 4
call :wait 5
call :shot 52_efter
curl -s -m 8 "http://%CCIP%:8765/backup" > %O%\backup_net.json
curl -s -m 8 "http://%CCIP%:8765/log" > %O%\log.txt
"%ADB%" -s %D% logcat -d -b crash > %O%\crash.txt
rem safe mode: two crashes made from outside right after the start, then the third start
for /L %%N in (1,1,2) do (
  "%ADB%" -s %D% shell am start -W -n %PK%/.MainActivity >nul 2>&1
  timeout /t 6 /nobreak >nul
  "%ADB%" -s %D% shell am crash %PK%
  timeout /t 4 /nobreak >nul
)
"%ADB%" -s %D% shell am start -W -n %PK%/.MainActivity >nul 2>&1
call :wait 8
call :shot 60_sikker
"%ADB%" -s %D% shell input keyevent 23
call :wait 12
call :shot 61_normal
curl -s -m 8 "http://%CCIP%:8765/health" > %O%\health2.txt
rem is Plex running on this PC?
(ipconfig | findstr /c:"IPv4" & curl -s -m 5 http://127.0.0.1:32400/identity & echo. & tasklist /fi "imagename eq Plex Media Server.exe" | findstr /c:"Plex") > %O%\plex_pc.txt 2>&1
echo done > %O%\done.txt
exit /b 0

:measure
rem cold start three times, then the shelf scroll of script 65, memory, and how long the Plex lists take after a restart
for /L %%N in (1,1,3) do (
  "%ADB%" -s %D% shell am force-stop %PK%
  timeout /t 3 /nobreak >nul
  "%ADB%" -s %D% shell am start -W -n %PK%/.MainActivity | findstr "TotalTime" >> %O%\%1_start.txt
  timeout /t 9 /nobreak >nul
)
call :start 25
call :act yvonne:2
call :wait 14
"%ADB%" -s %D% exec-out screencap -p > %O%\%1_yvonne.png
curl -s -m 8 "http://%CCIP%:8765/log" > %O%\%1_log.txt
curl -s -m 5 "http://%CCIP%:8765/perf?reset" >nul
"%ADB%" -s %D% shell dumpsys gfxinfo %PK% reset >nul
for /L %%N in (1,1,12) do ("%ADB%" -s %D% shell input keyevent 22 & ping -n 1 -w 500 127.0.0.1 >nul)
"%ADB%" -s %D% shell input keyevent 20
for /L %%N in (1,1,8) do ("%ADB%" -s %D% shell input keyevent 22 & ping -n 1 -w 500 127.0.0.1 >nul)
"%ADB%" -s %D% shell input keyevent 20
"%ADB%" -s %D% shell input keyevent 20
for /L %%N in (1,1,4) do ("%ADB%" -s %D% shell input keyevent 22 & ping -n 1 -w 500 127.0.0.1 >nul)
"%ADB%" -s %D% shell dumpsys gfxinfo %PK% > %O%\%1_gfx.txt
curl -s -m 8 "http://%CCIP%:8765/perf" > %O%\%1_perf.txt
"%ADB%" -s %D% shell dumpsys meminfo %PK% | findstr /c:"TOTAL" > %O%\%1_mem.txt
exit /b 0
:start
"%ADB%" -s %D% shell am force-stop %PK%
"%ADB%" -s %D% shell am start -W -n %PK%/.MainActivity >nul 2>&1
timeout /t %1 /nobreak >nul
exit /b 0
:act
curl -s -m 5 "http://%CCIP%:8765/t?m=act&s=%1" >nul
exit /b 0
:wait
timeout /t %1 /nobreak >nul
exit /b 0
:shot
"%ADB%" -s %D% exec-out screencap -p > %O%\%1.png
exit /b 0
