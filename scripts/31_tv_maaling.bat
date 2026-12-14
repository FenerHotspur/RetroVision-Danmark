@echo off
rem Finds the TV's wireless-debugging port by itself (mDNS), installs the newest RetroVision,
rem Maaling: koldstart x3, frames/jank (tomgang, hjem-rul, sidemenu, VHS-hylder), hukommelse og CPU. Aendrer intet.
chcp 65001 >nul
call "%~dp0_env.bat"
cd /d "%~dp0\.."
call "%~dp01_build.bat"
cd /d "%~dp0\.."
set LOG=%cd%\test\maaling.txt
findstr /c:"BUILD OK" test\build_log.txt >nul || (echo BUILD FAILED > "%LOG%" & exit /b 1)
echo === %DATE% %TIME% === > "%LOG%"
set TVIP=192.168.1.
"%ADB%" start-server >nul 2>&1
timeout /t 6 /nobreak >nul
"%ADB%" mdns services > test\tv_mdns.txt 2>&1
type test\tv_mdns.txt >> "%LOG%"
set FOUND=
set TV=
for /f "tokens=3 delims=	" %%A in ('findstr /c:"_adb-tls-connect" test\tv_mdns.txt ^| findstr /c:"%TVIP%"') do call :tryTV %%A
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
%S% install -r release\RetroVisionDanmark-%VER%.apk >> "%LOG%" 2>&1
%S% shell am force-stop %PK%
timeout /t 2 /nobreak >nul
echo --- koldstart 1: >> "%LOG%"
%S% shell am start -W -n %PK%/.MainActivity | findstr /c:"TotalTime" >> "%LOG%"
timeout /t 4 /nobreak >nul
%S% shell am force-stop %PK%
timeout /t 2 /nobreak >nul
echo --- koldstart 2: >> "%LOG%"
%S% shell am start -W -n %PK%/.MainActivity | findstr /c:"TotalTime" >> "%LOG%"
timeout /t 4 /nobreak >nul
%S% shell am force-stop %PK%
timeout /t 2 /nobreak >nul
echo --- koldstart 3: >> "%LOG%"
%S% shell am start -W -n %PK%/.MainActivity | findstr /c:"TotalTime" >> "%LOG%"
timeout /t 4 /nobreak >nul
timeout /t 20 /nobreak >nul
%S% shell dumpsys gfxinfo %PK% reset >nul
curl -s -m 5 http://192.168.1.193:8765/perf >> "%LOG%"
curl -s -m 5 "http://192.168.1.193:8765/perf?reset" >nul
timeout /t 10 /nobreak >nul
echo --- tomgang 10 s (hero): >> "%LOG%"
%S% shell dumpsys gfxinfo %PK% | findstr /c:"Total frames" /c:"Janky frames" /c:"50th percentile" /c:"90th percentile" /c:"95th percentile" /c:"99th percentile" /c:"Slow UI thread" /c:"Slow bitmap" /c:"Slow issue draw" /c:"Frame deadline missed" >> "%LOG%"
%S% shell dumpsys gfxinfo %PK% reset >nul
curl -s -m 5 http://192.168.1.193:8765/perf >> "%LOG%"
curl -s -m 5 "http://192.168.1.193:8765/perf?reset" >nul
%S% shell "for i in 1 2 3 4 5 6; do input keyevent 20; sleep 0.5; done; for i in 1 2 3 4 5 6 7 8 9 10 11 12; do input keyevent 22; sleep 0.35; done; for i in 1 2 3 4 5 6; do input keyevent 19; sleep 0.5; done"
timeout /t 2 /nobreak >nul
echo --- hjem: rul 6 ned, 12 hoejre, 6 op: >> "%LOG%"
%S% shell dumpsys gfxinfo %PK% | findstr /c:"Total frames" /c:"Janky frames" /c:"50th percentile" /c:"90th percentile" /c:"95th percentile" /c:"99th percentile" /c:"Slow UI thread" /c:"Slow bitmap" /c:"Slow issue draw" /c:"Frame deadline missed" >> "%LOG%"
%S% shell dumpsys gfxinfo %PK% reset >nul
curl -s -m 5 http://192.168.1.193:8765/perf >> "%LOG%"
curl -s -m 5 "http://192.168.1.193:8765/perf?reset" >nul
%S% shell "input keyevent 21; sleep 0.6; for i in 1 2 3 4 5 6 7 8 9 10; do input keyevent 20; sleep 0.4; done; for i in 1 2 3 4 5 6 7 8 9 10; do input keyevent 19; sleep 0.4; done; input keyevent 4"
timeout /t 2 /nobreak >nul
echo --- sidemenu: aaben, 10 ned, 10 op: >> "%LOG%"
%S% shell dumpsys gfxinfo %PK% | findstr /c:"Total frames" /c:"Janky frames" /c:"50th percentile" /c:"90th percentile" /c:"95th percentile" /c:"99th percentile" /c:"Slow UI thread" /c:"Slow bitmap" /c:"Slow issue draw" /c:"Frame deadline missed" >> "%LOG%"
%S% shell dumpsys gfxinfo %PK% reset >nul
curl -s -m 5 http://192.168.1.193:8765/perf >> "%LOG%"
curl -s -m 5 "http://192.168.1.193:8765/perf?reset" >nul
curl -s -m 8 "http://192.168.1.193:8765/t?m=search&s=dracula" >nul
timeout /t 12 /nobreak >nul
%S% shell dumpsys gfxinfo %PK% reset >nul
curl -s -m 5 http://192.168.1.193:8765/perf >> "%LOG%"
curl -s -m 5 "http://192.168.1.193:8765/perf?reset" >nul
%S% shell "for i in 1 2 3 4 5 6; do input keyevent 20; sleep 0.5; done; for i in 1 2 3 4 5 6 7 8 9 10 11 12 13 14 15; do input keyevent 22; sleep 0.3; done"
timeout /t 2 /nobreak >nul
echo --- VHS-butik: 6 hylder ned, 15 baand hoejre: >> "%LOG%"
%S% shell dumpsys gfxinfo %PK% | findstr /c:"Total frames" /c:"Janky frames" /c:"50th percentile" /c:"90th percentile" /c:"95th percentile" /c:"99th percentile" /c:"Slow UI thread" /c:"Slow bitmap" /c:"Slow issue draw" /c:"Frame deadline missed" >> "%LOG%"
%S% shell dumpsys gfxinfo %PK% reset >nul
curl -s -m 5 http://192.168.1.193:8765/perf >> "%LOG%"
curl -s -m 5 "http://192.168.1.193:8765/perf?reset" >nul
%S% exec-out screencap -p > test\maaling_vhs.png
echo --- hukommelse: >> "%LOG%"
%S% shell dumpsys meminfo %PK% | findstr /c:"TOTAL PSS" /c:"Native Heap" /c:"Dalvik Heap" /c:"Graphics" >> "%LOG%"
echo --- CPU tomgang: >> "%LOG%"
timeout /t 8 /nobreak >nul
%S% shell "top -b -n 1 -o PID,%%CPU,%%MEM,NAME | grep -i -e sefblood -e PID" >> "%LOG%" 2>&1
echo --- skaerm/enhed: >> "%LOG%"
%S% shell wm size >> "%LOG%"
%S% shell getprop ro.product.model >> "%LOG%"
%S% shell getprop ro.hardware >> "%LOG%"
%S% shell cat /proc/meminfo | findstr /c:"MemTotal" >> "%LOG%"
%S% shell dumpsys display | findstr /c:"mRefreshRate" /c:"renderFrameRate" >> "%LOG%"
%S% logcat -d -b crash -t 20 >> "%LOG%"
echo === BITTI === >> "%LOG%"
