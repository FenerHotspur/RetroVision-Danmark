@echo off
rem 2.3 extras: home shelves + info bar, memory before/after playback, collections, filter, English, ambient, night check, Plex search.
chcp 65001 >nul
if not exist "%~dp0..\test\ekstra" mkdir "%~dp0..\test\ekstra"
call "%~dp01_build.bat"
cd /d "%~dp0\.."
findstr /c:"BUILD OK" test\build_log.txt >nul || (echo BUILD FAILED > test\ekstra\done.txt & exit /b 1)
call "%~dp0_env.bat"
cd /d "%~dp0\.."
set CCIP=192.168.1.104
"%ADB%" connect %CCIP%:39509 >nul 2>&1
set D=
for /f "tokens=1" %%D in ('call "%ADB%" devices ^| findstr /c:"%CCIP%" ^| findstr /e /c:"device"') do set D=%%D
if not defined D (echo IKKE FUNDET > test\ekstra\done.txt & exit /b 1)
"%ADB%" -s %D% install -r release\RetroVisionDanmark-%VER%.apk > test\ekstra\install.txt 2>&1
"%ADB%" -s %D% logcat -b crash -c
"%ADB%" -s %D% shell input keyevent 224
"%ADB%" -s %D% shell am force-stop %PK%
"%ADB%" -s %D% shell am start -W -n %PK%/.MainActivity > test\ekstra\start.txt 2>&1
timeout /t 30 /nobreak >nul
"%ADB%" connect %CCIP%:39509 >nul 2>&1
"%ADB%" -s %D% exec-out screencap -p > test\ekstra\01_hjem_infobaand.png
"%ADB%" -s %D% shell dumpsys gfxinfo %PK% reset >nul
timeout /t 10 /nobreak >nul
"%ADB%" -s %D% shell dumpsys gfxinfo %PK% > test\ekstra\gfx_infobaand.txt
curl -s -m 5 "http://%CCIP%:8765/k?c=20" >nul
timeout /t 1 /nobreak >nul
curl -s -m 5 "http://%CCIP%:8765/k?c=20" >nul
timeout /t 1 /nobreak >nul
curl -s -m 5 "http://%CCIP%:8765/k?c=20" >nul
timeout /t 1 /nobreak >nul
curl -s -m 5 "http://%CCIP%:8765/k?c=20" >nul
timeout /t 1 /nobreak >nul
timeout /t 3 /nobreak >nul
"%ADB%" connect %CCIP%:39509 >nul 2>&1
"%ADB%" -s %D% exec-out screencap -p > test\ekstra\02_hylder.png
curl -s -m 5 "http://%CCIP%:8765/k?c=20" >nul
timeout /t 1 /nobreak >nul
curl -s -m 5 "http://%CCIP%:8765/k?c=20" >nul
timeout /t 1 /nobreak >nul
curl -s -m 5 "http://%CCIP%:8765/k?c=20" >nul
timeout /t 1 /nobreak >nul
curl -s -m 5 "http://%CCIP%:8765/k?c=20" >nul
timeout /t 1 /nobreak >nul
timeout /t 3 /nobreak >nul
"%ADB%" connect %CCIP%:39509 >nul 2>&1
"%ADB%" -s %D% exec-out screencap -p > test\ekstra\03_hylder.png
"%ADB%" -s %D% shell dumpsys meminfo %PK% > test\ekstra\mem_foer.txt
curl -s -m 5 "http://%CCIP%:8765/t?m=act&s=endless" >nul
timeout /t 30 /nobreak >nul
"%ADB%" -s %D% shell dumpsys meminfo %PK% > test\ekstra\mem_under.txt
curl -s -m 5 "http://%CCIP%:8765/k?c=4" >nul
timeout /t 1 /nobreak >nul
timeout /t 8 /nobreak >nul
"%ADB%" -s %D% shell dumpsys meminfo %PK% > test\ekstra\mem_efter.txt
"%ADB%" connect %CCIP%:39509 >nul 2>&1
"%ADB%" -s %D% exec-out screencap -p > test\ekstra\04_tilbage.png
curl -s -m 5 "http://%CCIP%:8765/t?m=act&s=yvonne:2" >nul
timeout /t 12 /nobreak >nul
"%ADB%" -s %D% shell dumpsys gfxinfo %PK% reset >nul
curl -s -m 5 "http://%CCIP%:8765/perf?reset" >nul
curl -s -m 5 "http://%CCIP%:8765/k?c=22" >nul
ping -n 1 -w 500 127.0.0.1 >nul
curl -s -m 5 "http://%CCIP%:8765/k?c=22" >nul
ping -n 1 -w 500 127.0.0.1 >nul
curl -s -m 5 "http://%CCIP%:8765/k?c=22" >nul
ping -n 1 -w 500 127.0.0.1 >nul
curl -s -m 5 "http://%CCIP%:8765/k?c=22" >nul
ping -n 1 -w 500 127.0.0.1 >nul
curl -s -m 5 "http://%CCIP%:8765/k?c=22" >nul
ping -n 1 -w 500 127.0.0.1 >nul
curl -s -m 5 "http://%CCIP%:8765/k?c=22" >nul
ping -n 1 -w 500 127.0.0.1 >nul
curl -s -m 5 "http://%CCIP%:8765/k?c=22" >nul
ping -n 1 -w 500 127.0.0.1 >nul
curl -s -m 5 "http://%CCIP%:8765/k?c=22" >nul
ping -n 1 -w 500 127.0.0.1 >nul
curl -s -m 5 "http://%CCIP%:8765/k?c=22" >nul
ping -n 1 -w 500 127.0.0.1 >nul
curl -s -m 5 "http://%CCIP%:8765/k?c=22" >nul
ping -n 1 -w 500 127.0.0.1 >nul
curl -s -m 5 "http://%CCIP%:8765/k?c=22" >nul
ping -n 1 -w 500 127.0.0.1 >nul
curl -s -m 5 "http://%CCIP%:8765/k?c=22" >nul
ping -n 1 -w 500 127.0.0.1 >nul
"%ADB%" -s %D% shell dumpsys gfxinfo %PK% > test\ekstra\gfx_yvonne.txt
curl -s -m 8 "http://%CCIP%:8765/perf" > test\ekstra\perf.txt
curl -s -m 5 "http://%CCIP%:8765/t?m=act&s=yvonne:1" >nul
timeout /t 5 /nobreak >nul
curl -s -m 5 "http://%CCIP%:8765/k?c=23" >nul
timeout /t 1 /nobreak >nul
curl -s -m 5 "http://%CCIP%:8765/k?c=22" >nul
timeout /t 1 /nobreak >nul
curl -s -m 5 "http://%CCIP%:8765/k?c=22" >nul
timeout /t 1 /nobreak >nul
curl -s -m 5 "http://%CCIP%:8765/k?c=22" >nul
timeout /t 1 /nobreak >nul
curl -s -m 5 "http://%CCIP%:8765/k?c=22" >nul
timeout /t 1 /nobreak >nul
curl -s -m 5 "http://%CCIP%:8765/k?c=23" >nul
timeout /t 1 /nobreak >nul
"%ADB%" connect %CCIP%:39509 >nul 2>&1
"%ADB%" -s %D% exec-out screencap -p > test\ekstra\05_samling_dialog.png
timeout /t 1 /nobreak >nul
"%ADB%" -s %D% shell input keyevent 20 20 20 20
"%ADB%" -s %D% shell input keyevent 23
timeout /t 2 /nobreak >nul
"%ADB%" -s %D% shell input text Testsamling
timeout /t 1 /nobreak >nul
"%ADB%" -s %D% shell input keyevent 66
"%ADB%" -s %D% shell input keyevent 66
timeout /t 2 /nobreak >nul
"%ADB%" connect %CCIP%:39509 >nul 2>&1
"%ADB%" -s %D% exec-out screencap -p > test\ekstra\06_samling.png
curl -s -m 5 "http://%CCIP%:8765/k?c=22" >nul
timeout /t 1 /nobreak >nul
curl -s -m 5 "http://%CCIP%:8765/k?c=23" >nul
timeout /t 1 /nobreak >nul
timeout /t 1 /nobreak >nul
"%ADB%" connect %CCIP%:39509 >nul 2>&1
"%ADB%" -s %D% exec-out screencap -p > test\ekstra\07_filter.png
curl -s -m 5 "http://%CCIP%:8765/k?c=4" >nul
timeout /t 1 /nobreak >nul
curl -s -m 5 "http://%CCIP%:8765/k?c=4" >nul
timeout /t 1 /nobreak >nul
curl -s -m 5 "http://%CCIP%:8765/t?m=act&s=tg:en" >nul
timeout /t 3 /nobreak >nul
curl -s -m 5 "http://%CCIP%:8765/t?m=act&s=yvonne:1" >nul
timeout /t 3 /nobreak >nul
"%ADB%" connect %CCIP%:39509 >nul 2>&1
"%ADB%" -s %D% exec-out screencap -p > test\ekstra\08_english.png
curl -s -m 5 "http://%CCIP%:8765/t?m=act&s=tg:en" >nul
timeout /t 2 /nobreak >nul
curl -s -m 5 "http://%CCIP%:8765/k?c=4" >nul
timeout /t 1 /nobreak >nul
curl -s -m 5 "http://%CCIP%:8765/k?c=4" >nul
timeout /t 1 /nobreak >nul
curl -s -m 5 "http://%CCIP%:8765/t?m=act&s=yvonne:2" >nul
timeout /t 3 /nobreak >nul
curl -s -m 5 "http://%CCIP%:8765/k?c=19" >nul
timeout /t 1 /nobreak >nul
curl -s -m 5 "http://%CCIP%:8765/k?c=19" >nul
timeout /t 1 /nobreak >nul
curl -s -m 5 "http://%CCIP%:8765/k?c=22" >nul
timeout /t 1 /nobreak >nul
curl -s -m 5 "http://%CCIP%:8765/k?c=22" >nul
timeout /t 1 /nobreak >nul
curl -s -m 5 "http://%CCIP%:8765/k?c=22" >nul
timeout /t 1 /nobreak >nul
curl -s -m 5 "http://%CCIP%:8765/k?c=22" >nul
timeout /t 1 /nobreak >nul
curl -s -m 5 "http://%CCIP%:8765/k?c=23" >nul
timeout /t 1 /nobreak >nul
"%ADB%" -s %D% shell input text alien
"%ADB%" -s %D% shell input keyevent 66
"%ADB%" -s %D% shell input keyevent 66
timeout /t 5 /nobreak >nul
"%ADB%" -s %D% exec-out screencap -p > test\ekstra\12_soeg_plex.png
curl -s -m 5 "http://%CCIP%:8765/k?c=4" >nul
timeout /t 1 /nobreak >nul
curl -s -m 5 "http://%CCIP%:8765/k?c=4" >nul
timeout /t 1 /nobreak >nul
curl -s -m 5 "http://%CCIP%:8765/k?c=4" >nul
timeout /t 1 /nobreak >nul
curl -s -m 5 "http://%CCIP%:8765/t?m=act&s=saver_now" >nul
timeout /t 10 /nobreak >nul
"%ADB%" connect %CCIP%:39509 >nul 2>&1
"%ADB%" -s %D% exec-out screencap -p > test\ekstra\09_ambient.png
timeout /t 12 /nobreak >nul
"%ADB%" connect %CCIP%:39509 >nul 2>&1
"%ADB%" -s %D% exec-out screencap -p > test\ekstra\10_ambient2.png
curl -s -m 5 "http://%CCIP%:8765/k?c=4" >nul
timeout /t 1 /nobreak >nul
curl -s -m 5 "http://%CCIP%:8765/t?m=act&s=night_run" >nul
timeout /t 100 /nobreak >nul
"%ADB%" connect %CCIP%:39509 >nul 2>&1
"%ADB%" -s %D% exec-out screencap -p > test\ekstra\11_natkontrol.png
curl -s -m 5 "http://%CCIP%:8765/k?c=4" >nul
timeout /t 1 /nobreak >nul
"%ADB%" -s %D% shell dumpsys jobscheduler %PK% > test\ekstra\job.txt
curl -s -m 8 "http://%CCIP%:8765/log" > test\ekstra\log.txt
curl -s -m 8 "http://%CCIP%:8765/backup" > test\ekstra\backup.json
"%ADB%" -s %D% logcat -d -b crash > test\ekstra\crash.txt
echo done > test\ekstra\done.txt
