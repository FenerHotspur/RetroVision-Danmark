@echo off
rem 2.0.1: kontrolleret 4K-test. Gemmer skaermindstillinger, maaler 1080p, fjerner KUN wm size-override,
rem maaler 4K + 10 min brug. Ruller selv tilbage hvis appen gaar ned. Rollback: 39_tilbage_1080p.bat
chcp 65001 >nul
call "%~dp0_env.bat"
cd /d "%~dp0\.."
set LOG=%cd%\test\4k_test.txt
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
echo --- FOER: gemte skaermindstillinger >> "%LOG%"
%S% shell wm size > test\4k_foer_wm_size.txt
%S% shell wm density > test\4k_foer_wm_density.txt
%S% shell settings get global display_size_forced > test\4k_foer_display_size_forced.txt
%S% shell settings get secure display_density_forced > test\4k_foer_display_density_forced.txt
type test\4k_foer_wm_size.txt test\4k_foer_wm_density.txt test\4k_foer_display_size_forced.txt test\4k_foer_display_density_forced.txt >> "%LOG%"
%S% shell dumpsys package %PK% | findstr /c:"versionName" >> "%LOG%"
findstr /c:"Override size: 1920x1080" test\4k_foer_wm_size.txt >nul || (echo AFBRUDT: override er ikke 1920x1080 som forventet - aendrer intet >> "%LOG%" & echo === BITTI === >> "%LOG%" & exit /b 3)
set R=1080p
call :maal
echo === wm size reset (KUN size; density roeres ikke) === >> "%LOG%"
%S% shell wm size reset >> "%LOG%" 2>&1
timeout /t 8 /nobreak >nul
%S% shell wm size >> "%LOG%"
%S% shell wm density >> "%LOG%"
%S% shell wm size | findstr /c:"Override" >nul && (echo reset virkede ikke - ruller tilbage >> "%LOG%" & %S% shell wm size 1920x1080 & exit /b 4)
%S% exec-out screencap -p > test\4k_tv_startskaerm.png
set R=4K
call :maal
echo === 10 min brugstest (4K) === >> "%LOG%"
for /L %%N in (1,1,5) do call :brug %%N
%S% logcat -d -b crash -t 30 | findstr /c:"sefblood" >> "%LOG%"
%S% shell pidof %PK% > test\4k_pid.txt
for %%Z in (test\4k_pid.txt) do if %%~zZ LSS 2 (echo APPEN KOERER IKKE EFTER TESTEN - ruller tilbage >> "%LOG%" & %S% shell wm size 1920x1080 & %S% shell wm size >> "%LOG%")
echo === BITTI === >> "%LOG%"
exit /b 0
:brug
echo --- [4K] brug runde %1: >> "%LOG%"
%S% shell dumpsys gfxinfo %PK% reset >nul
%S% shell "input keyevent 21; sleep 1; input keyevent 20; sleep 0.6; input keyevent 22; sleep 3; for i in 1 2 3 4 5 6 7 8; do input keyevent 22; sleep 0.5; done; input keyevent 20; sleep 0.6; input keyevent 20; sleep 0.6; for i in 1 2 3 4 5; do input keyevent 21; sleep 0.5; done"
%S% shell input keyevent 11 16 16
timeout /t 40 /nobreak >nul
%S% shell input keyevent 166
timeout /t 15 /nobreak >nul
%S% shell input keyevent 167
timeout /t 15 /nobreak >nul
%S% shell input keyevent 4
timeout /t 3 /nobreak >nul
%S% shell input keyevent 4
timeout /t 2 /nobreak >nul
curl -s -m 8 "http://%TVH%:8765/t?m=search&s=nosferatu" >nul
timeout /t 10 /nobreak >nul
%S% shell "for i in 1 2 3 4 5 6; do input keyevent 22; sleep 0.4; done; input keyevent 4; sleep 1; input keyevent 4"
timeout /t 20 /nobreak >nul
%S% shell dumpsys gfxinfo %PK% | findstr /c:"Total frames" /c:"Janky frames:" /c:"50th percentile" /c:"90th percentile" /c:"99th percentile" /c:"High input latency" /c:"Slow UI thread" >> "%LOG%"
echo --- [%R%] hukommelse runde %1: >> "%LOG%"
%S% shell dumpsys meminfo %PK% | findstr /c:"TOTAL PSS" /c:"Graphics:" >> "%LOG%"
%S% shell pidof %PK% >> "%LOG%"
goto :eof
:maal
%S% shell am force-stop %PK%
timeout /t 2 /nobreak >nul
echo --- [%R%] koldstart 1: >> "%LOG%"
%S% shell am start -W -n %PK%/.MainActivity | findstr /c:"TotalTime" >> "%LOG%"
timeout /t 6 /nobreak >nul
%S% shell am force-stop %PK%
timeout /t 2 /nobreak >nul
echo --- [%R%] koldstart 2: >> "%LOG%"
%S% shell am start -W -n %PK%/.MainActivity | findstr /c:"TotalTime" >> "%LOG%"
timeout /t 6 /nobreak >nul
%S% shell am force-stop %PK%
timeout /t 2 /nobreak >nul
echo --- [%R%] koldstart 3: >> "%LOG%"
%S% shell am start -W -n %PK%/.MainActivity | findstr /c:"TotalTime" >> "%LOG%"
timeout /t 6 /nobreak >nul
timeout /t 15 /nobreak >nul
%S% shell input keyevent 3
timeout /t 3 /nobreak >nul
echo --- [%R%] varmstart 1: >> "%LOG%"
%S% shell am start -W -n %PK%/.MainActivity | findstr /c:"TotalTime" >> "%LOG%"
timeout /t 4 /nobreak >nul
%S% shell input keyevent 3
timeout /t 3 /nobreak >nul
echo --- [%R%] varmstart 2: >> "%LOG%"
%S% shell am start -W -n %PK%/.MainActivity | findstr /c:"TotalTime" >> "%LOG%"
timeout /t 4 /nobreak >nul
%S% shell input keyevent 3
timeout /t 3 /nobreak >nul
echo --- [%R%] varmstart 3: >> "%LOG%"
%S% shell am start -W -n %PK%/.MainActivity | findstr /c:"TotalTime" >> "%LOG%"
timeout /t 4 /nobreak >nul
timeout /t 15 /nobreak >nul
echo --- [%R%] hukommelse menu: >> "%LOG%"
%S% shell dumpsys meminfo %PK% | findstr /c:"TOTAL PSS" /c:"Graphics:" >> "%LOG%"
%S% shell dumpsys gfxinfo %PK% reset >nul
curl -s -m 5 "http://%TVH%:8765/perf?reset" >nul
timeout /t 15 /nobreak >nul
echo --- [%R%] tomgang 15 s: >> "%LOG%"
%S% shell dumpsys gfxinfo %PK% | findstr /c:"Total frames" /c:"Janky frames:" /c:"50th percentile" /c:"90th percentile" /c:"99th percentile" /c:"High input latency" /c:"Slow UI thread" >> "%LOG%"
curl -s -m 5 http://%TVH%:8765/perf | findstr /c:"ms  p50" /c:"billeder:" >> "%LOG%"
%S% shell dumpsys gfxinfo %PK% reset >nul
curl -s -m 5 "http://%TVH%:8765/perf?reset" >nul
echo --- [%R%] cpu tomgang: >> "%LOG%"
%S% shell top -b -n 1 -d 1 -o %%CPU,RES,ARGS | findstr /c:"sefblood" /c:"%%CPU" >> "%LOG%"
%S% exec-out screencap -p > test\4k_%R%_hjem.png
%S% shell "for i in 1 2 3 4 5 6; do input keyevent 20; sleep 0.4; done; for i in 1 2 3 4 5 6 7 8 9 10; do input keyevent 22; sleep 0.3; done; for i in 1 2 3 4 5 6; do input keyevent 19; sleep 0.4; done"
timeout /t 2 /nobreak >nul
echo --- [%R%] hjem-raekker (kumanda): >> "%LOG%"
%S% shell dumpsys gfxinfo %PK% | findstr /c:"Total frames" /c:"Janky frames:" /c:"50th percentile" /c:"90th percentile" /c:"99th percentile" /c:"High input latency" /c:"Slow UI thread" >> "%LOG%"
curl -s -m 5 http://%TVH%:8765/perf | findstr /c:"ms  p50" /c:"billeder:" >> "%LOG%"
%S% shell dumpsys gfxinfo %PK% reset >nul
curl -s -m 5 "http://%TVH%:8765/perf?reset" >nul
%S% shell "input keyevent 21; sleep 0.8; for i in 1 2 3; do input keyevent 20; sleep 0.5; done; input keyevent 22; sleep 3; input keyevent 21; sleep 0.8; input keyevent 20; sleep 0.5; input keyevent 22; sleep 3; input keyevent 4; sleep 1"
timeout /t 2 /nobreak >nul
echo --- [%R%] sidemenu + faner: >> "%LOG%"
%S% shell dumpsys gfxinfo %PK% | findstr /c:"Total frames" /c:"Janky frames:" /c:"50th percentile" /c:"90th percentile" /c:"99th percentile" /c:"High input latency" /c:"Slow UI thread" >> "%LOG%"
curl -s -m 5 http://%TVH%:8765/perf | findstr /c:"ms  p50" /c:"billeder:" >> "%LOG%"
%S% shell dumpsys gfxinfo %PK% reset >nul
curl -s -m 5 "http://%TVH%:8765/perf?reset" >nul
%S% exec-out screencap -p > test\4k_%R%_fane.png
curl -s -m 8 "http://%TVH%:8765/t?m=search&s=dracula" >nul
timeout /t 12 /nobreak >nul
%S% shell dumpsys gfxinfo %PK% reset >nul
curl -s -m 5 "http://%TVH%:8765/perf?reset" >nul
%S% shell "for i in 1 2 3 4 5 6; do input keyevent 20; sleep 0.4; done; for i in 1 2 3 4 5 6 7 8 9 10 11 12; do input keyevent 22; sleep 0.3; done"
timeout /t 2 /nobreak >nul
echo --- [%R%] VHS-hylder: >> "%LOG%"
%S% shell dumpsys gfxinfo %PK% | findstr /c:"Total frames" /c:"Janky frames:" /c:"50th percentile" /c:"90th percentile" /c:"99th percentile" /c:"High input latency" /c:"Slow UI thread" >> "%LOG%"
curl -s -m 5 http://%TVH%:8765/perf | findstr /c:"ms  p50" /c:"billeder:" >> "%LOG%"
%S% shell dumpsys gfxinfo %PK% reset >nul
curl -s -m 5 "http://%TVH%:8765/perf?reset" >nul
%S% exec-out screencap -p > test\4k_%R%_vhs.png
%S% shell input keyevent 4
timeout /t 2 /nobreak >nul
%S% shell input keyevent 11 16 16
timeout /t 25 /nobreak >nul
echo --- [%R%] hukommelse afspilning 499: >> "%LOG%"
%S% shell dumpsys meminfo %PK% | findstr /c:"TOTAL PSS" /c:"Graphics:" >> "%LOG%"
echo --- [%R%] cpu afspilning: >> "%LOG%"
%S% shell top -b -n 1 -d 1 -o %%CPU,RES,ARGS | findstr /c:"sefblood" /c:"%%CPU" >> "%LOG%"
%S% exec-out screencap -p > test\4k_%R%_afspil.png
%S% shell input keyevent 4
timeout /t 3 /nobreak >nul
%S% shell input keyevent 4
timeout /t 2 /nobreak >nul
goto :eof
