@echo off
rem 2.4: the installed version is measured first, then 2.4 is built, installed and measured the same way; then the new functions on the real Chromecast.
chcp 65001 >nul
call "%~dp0_env.bat"
cd /d "%~dp0\.."
set O=test\v24
if not exist %O% mkdir %O%
del /q %O%\* 2>nul
set CCIP=192.168.1.104
set CCPORT=39509
"%ADB%" connect %CCIP%:%CCPORT% > %O%\connect.txt 2>&1
set D=
for /f "tokens=1" %%D in ('call "%ADB%" devices ^| findstr /c:"%CCIP%" ^| findstr /e /c:"device"') do set D=%%D
if not defined D (echo IKKE FUNDET > %O%\done.txt & exit /b 1)
"%ADB%" -s %D% shell input keyevent 224
"%ADB%" -s %D% shell dumpsys package %PK% | findstr /c:"versionName" /c:"versionCode" /c:"firstInstallTime" > %O%\before_version.txt
call :measure before
call "%~dp01_build.bat"
cd /d "%~dp0\.."
findstr /c:"BUILD OK" test\build_log.txt >nul || (echo BUILD FAILED > %O%\done.txt & exit /b 1)
"%ADB%" -s %D% install -r release\RetroVisionDanmark-%VER%.apk > %O%\install.txt 2>&1
"%ADB%" -s %D% shell dumpsys package %PK% | findstr /c:"versionName" /c:"versionCode" /c:"firstInstallTime" > %O%\after_version.txt
"%ADB%" -s %D% logcat -b crash -c
call :measure after
rem ---- functions
call :start 22
call :act yvonne:0
call :wait 3
"%ADB%" -s %D% shell input keyevent 4
call :act teletext
call :wait 6
call :shot 10_ttx_index
"%ADB%" -s %D% shell input keyevent 20 20
call :wait 1
"%ADB%" -s %D% shell input keyevent 23
call :wait 2
call :shot 11_ttx_nyheder
"%ADB%" -s %D% shell input keyevent 23
call :wait 1
call :shot 12_ttx_artikel
"%ADB%" -s %D% shell input keyevent 4
"%ADB%" -s %D% shell input keyevent 4
call :wait 1
"%ADB%" -s %D% shell input keyevent 20 20 20 20 20 20 20
"%ADB%" -s %D% shell input keyevent 23
call :wait 1
call :shot 13_ttx_moderne
"%ADB%" -s %D% shell input keyevent 20 20
"%ADB%" -s %D% shell input keyevent 23
call :wait 1
call :shot 14_ttx_moderne_vejr
"%ADB%" -s %D% shell input keyevent 4
"%ADB%" -s %D% shell input keyevent 20 20 20 20 20 20 20
"%ADB%" -s %D% shell input keyevent 23
"%ADB%" -s %D% shell input keyevent 4
call :wait 1
call :act guide
call :wait 8
call :shot 15_guide
"%ADB%" -s %D% shell input keyevent 4
call :wait 2
rem focus comes back after playback
"%ADB%" -s %D% shell input keyevent 20 20 22 22
call :wait 3
call :shot 20_foer_afspil
"%ADB%" -s %D% shell input keyevent --longpress 23
call :wait 14
call :shot 21_afspil
"%ADB%" -s %D% shell dumpsys activity activities | findstr /c:"Hist " | findstr /c:"%PK%" > %O%\stack.txt
"%ADB%" -s %D% shell input keyevent 4
call :wait 5
call :shot 22_efter_afspil
"%ADB%" -s %D% shell input keyevent 4
"%ADB%" -s %D% shell input keyevent 4
"%ADB%" -s %D% shell input keyevent 4
call :wait 1
call :shot 23_menu
"%ADB%" -s %D% shell input keyevent 4
call :wait 1
call :shot 24_luk
"%ADB%" -s %D% shell input keyevent 4
call :act search_all
call :wait 3
call :shot 25_soeg
"%ADB%" -s %D% shell input keyevent 4
"%ADB%" -s %D% shell input keyevent 4
call :wait 1
call :shot 26_efter_soeg
rem ---- the diagnostics server
set U=http://%CCIP%:8765
(
echo own page:
curl -s -m 5 -o nul -w "%%{http_code}\n" %U%/
echo address bar log:
curl -s -m 5 -o nul -w "%%{http_code}\n" %U%/log
echo own origin:
curl -s -m 5 -o nul -w "%%{http_code}\n" -H "Origin: http://%CCIP%:8765" %U%/log
echo other site:
curl -s -m 5 -o nul -w "%%{http_code}\n" -H "Origin: https://example.com" %U%/log
echo cross-site image:
curl -s -m 5 -o nul -w "%%{http_code}\n" -H "Sec-Fetch-Site: cross-site" "%U%/k?c=0"
echo rebound name:
curl -s -m 5 -o nul -w "%%{http_code}\n" -H "Host: example.com:8765" %U%/backup
echo tokens in log and backup:
curl -s -m 8 %U%/log | findstr /i /r /c:"Token=[A-Za-z0-9]" | find /c /v ""
curl -s -m 8 %U%/backup | findstr /i /r /c:"Token=[A-Za-z0-9]" | find /c /v ""
) > %O%\server.txt 2>&1
curl -s -m 8 %U%/log > %O%\log.txt
"%ADB%" -s %D% logcat -d -b crash > %O%\crash.txt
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
