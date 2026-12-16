@echo off
rem Finds the TV's wireless-debugging port by itself (mDNS), installs the newest RetroVision,
rem 2.0 baseline: kold/varm start, tomgang, menu-ydelse, kanalskift, hukommelse under afspilning, lav-hukommelse-signal, 5 min afspilning. Aendrer intet (installerer ikke).
chcp 65001 >nul
call "%~dp0_env.bat"
cd /d "%~dp0\.."
set LBL=%~1
if "%LBL%"=="" set LBL=%VER%
set LOG=%cd%\test\perf2_%LBL%.txt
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
echo LABEL=%LBL% >> "%LOG%"
%S% shell dumpsys package %PK% | findstr /c:"versionName" >> "%LOG%"
%S% shell am force-stop %PK%
timeout /t 2 /nobreak >nul
echo --- koldstart 1: >> "%LOG%"
%S% shell am start -W -n %PK%/.MainActivity | findstr /c:"LaunchState" /c:"TotalTime" >> "%LOG%"
timeout /t 6 /nobreak >nul
%S% shell am force-stop %PK%
timeout /t 2 /nobreak >nul
echo --- koldstart 2: >> "%LOG%"
%S% shell am start -W -n %PK%/.MainActivity | findstr /c:"LaunchState" /c:"TotalTime" >> "%LOG%"
timeout /t 6 /nobreak >nul
%S% shell am force-stop %PK%
timeout /t 2 /nobreak >nul
echo --- koldstart 3: >> "%LOG%"
%S% shell am start -W -n %PK%/.MainActivity | findstr /c:"LaunchState" /c:"TotalTime" >> "%LOG%"
timeout /t 6 /nobreak >nul
if not "%~2"=="" (curl -s -m 5 "http://%TVH%:8765/t?m=quality&s=%~2" >nul & echo ydelse sat til %~2 >> "%LOG%")
timeout /t 15 /nobreak >nul
%S% shell input keyevent 3
timeout /t 3 /nobreak >nul
echo --- varmstart 1: >> "%LOG%"
%S% shell am start -W -n %PK%/.MainActivity | findstr /c:"LaunchState" /c:"TotalTime" >> "%LOG%"
timeout /t 4 /nobreak >nul
%S% shell input keyevent 3
timeout /t 3 /nobreak >nul
echo --- varmstart 2: >> "%LOG%"
%S% shell am start -W -n %PK%/.MainActivity | findstr /c:"LaunchState" /c:"TotalTime" >> "%LOG%"
timeout /t 4 /nobreak >nul
%S% shell input keyevent 3
timeout /t 3 /nobreak >nul
echo --- varmstart 3: >> "%LOG%"
%S% shell am start -W -n %PK%/.MainActivity | findstr /c:"LaunchState" /c:"TotalTime" >> "%LOG%"
timeout /t 4 /nobreak >nul
timeout /t 20 /nobreak >nul
echo --- hukommelse menu efter start: >> "%LOG%"
%S% shell dumpsys meminfo %PK% | findstr /c:"TOTAL PSS" /c:"Graphics:" /c:"Native Heap:" /c:"Java Heap:" >> "%LOG%"
%S% shell dumpsys gfxinfo %PK% reset >nul
curl -s -m 5 "http://%TVH%:8765/perf?reset" >nul
timeout /t 15 /nobreak >nul
echo --- tomgang 15 s: >> "%LOG%"
%S% shell dumpsys gfxinfo %PK% | findstr /c:"Total frames" /c:"Janky frames" /c:"50th percentile" /c:"90th percentile" >> "%LOG%"
curl -s -m 5 http://%TVH%:8765/perf >> "%LOG%"
%S% shell dumpsys gfxinfo %PK% reset >nul
curl -s -m 5 "http://%TVH%:8765/perf?reset" >nul
%S% shell "for i in 1 2 3 4 5 6; do input keyevent 20; sleep 0.4; done; for i in 1 2 3 4 5 6 7 8 9 10; do input keyevent 22; sleep 0.3; done; for i in 1 2 3 4 5 6; do input keyevent 19; sleep 0.4; done"
timeout /t 2 /nobreak >nul
echo --- hjem-raekker: >> "%LOG%"
%S% shell dumpsys gfxinfo %PK% | findstr /c:"Total frames" /c:"Janky frames" /c:"50th percentile" /c:"90th percentile" >> "%LOG%"
curl -s -m 5 http://%TVH%:8765/perf >> "%LOG%"
%S% shell dumpsys gfxinfo %PK% reset >nul
curl -s -m 5 "http://%TVH%:8765/perf?reset" >nul
curl -s -m 8 "http://%TVH%:8765/t?m=search&s=dracula" >nul
timeout /t 12 /nobreak >nul
%S% shell dumpsys gfxinfo %PK% reset >nul
curl -s -m 5 "http://%TVH%:8765/perf?reset" >nul
%S% shell "for i in 1 2 3 4 5 6; do input keyevent 20; sleep 0.4; done; for i in 1 2 3 4 5 6 7 8 9 10 11 12; do input keyevent 22; sleep 0.3; done"
timeout /t 2 /nobreak >nul
echo --- VHS-hylder: >> "%LOG%"
%S% shell dumpsys gfxinfo %PK% | findstr /c:"Total frames" /c:"Janky frames" /c:"50th percentile" /c:"90th percentile" >> "%LOG%"
curl -s -m 5 http://%TVH%:8765/perf >> "%LOG%"
%S% shell dumpsys gfxinfo %PK% reset >nul
curl -s -m 5 "http://%TVH%:8765/perf?reset" >nul
%S% shell am send-trim-memory %PK% RUNNING_LOW >> "%LOG%" 2>&1
timeout /t 3 /nobreak >nul
echo --- hukommelse efter trim RUNNING_LOW (menu): >> "%LOG%"
%S% shell dumpsys meminfo %PK% | findstr /c:"TOTAL PSS" /c:"Graphics:" /c:"Native Heap:" /c:"Java Heap:" >> "%LOG%"
curl -s -m 5 "http://%TVH%:8765/log" > test\perf2_%LBL%_log_foer.txt
%S% shell input keyevent 11 16 16
timeout /t 25 /nobreak >nul
echo --- hukommelse afspilning 499 start: >> "%LOG%"
%S% shell dumpsys meminfo %PK% | findstr /c:"TOTAL PSS" /c:"Graphics:" /c:"Native Heap:" /c:"Java Heap:" >> "%LOG%"
%S% shell "for i in 1 2 3 4 5; do input keyevent 166; sleep 12; done"
timeout /t 5 /nobreak >nul
%S% exec-out screencap -p > test\perf2_%LBL%_play.png
echo --- 3 min afspilning: >> "%LOG%"
timeout /t 180 /nobreak >nul
echo --- hukommelse efter 3 min afspilning: >> "%LOG%"
%S% shell dumpsys meminfo %PK% | findstr /c:"TOTAL PSS" /c:"Graphics:" /c:"Native Heap:" /c:"Java Heap:" >> "%LOG%"
%S% shell dumpsys cpuinfo | findstr /c:"sefblood" /c:"TOTAL" >> "%LOG%"
curl -s -m 5 "http://%TVH%:8765/log" > test\perf2_%LBL%_log.txt
%S% shell input keyevent 4
timeout /t 3 /nobreak >nul
echo --- hukommelse tilbage i menuen: >> "%LOG%"
%S% shell dumpsys meminfo %PK% | findstr /c:"TOTAL PSS" /c:"Graphics:" /c:"Native Heap:" /c:"Java Heap:" >> "%LOG%"
%S% logcat -d -b crash -t 40 >> "%LOG%"
echo === BITTI === >> "%LOG%"
