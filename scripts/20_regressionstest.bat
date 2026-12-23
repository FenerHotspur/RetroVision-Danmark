@echo off
rem Regression test: installs the newest RetroVision on the TV, walks every tab, channel 499, a zap,
rem theme channel 490 and the VHS store, checks the app stays alive and nothing crashed.
rem Result: test\regression_result.txt (PASS/FAIL per step) + screenshots test\reg_*.png
chcp 65001 >nul
call "%~dp0_env.bat"
cd /d "%~dp0\.."
set LOG=%cd%\test\tv_log.txt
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
for /f "tokens=1 delims=:" %%I in ("%TV%") do set TVIP=%%I
set RES=%cd%\test\regression_result.txt
echo RETROVISION REGRESSIONSTEST %VER% · %DATE% %TIME% > "%RES%"
%S% logcat -c
%S% install -r release\RetroVisionDanmark-%VER%.apk >> "%LOG%" 2>&1 && (echo PASS  installation >> "%RES%") || (echo FAIL  installation >> "%RES%")
%S% shell am force-stop %PK%
%S% shell am start -W -n %PK%/.MainActivity >> "%LOG%" 2>&1
timeout /t 15 /nobreak >nul
%S% shell pidof %PK% >nul 2>&1 && (echo PASS  opstart >> "%RES%") || (echo FAIL  opstart - appen koerer ikke >> "%RES%")
for /f "tokens=1 delims=:" %%H in ("%TV%") do set TVH=%%H
echo TV-vaert=%TVH% >> "%LOG%"
rem another app on the TV may already use 8765: RetroVision then takes the next free port
set PORT=8765
for /L %%P in (8774,-1,8765) do (curl -s -m 2 "http://%TVH%:%%P/log" | findstr /c:"RetroVision log" >nul && set PORT=%%P)
curl -s -m 10 http://%TVH%:%PORT%/yt > test\reg_yt.txt && (echo PASS  fjernbetjening-server svarer >> "%RES%") || (echo FAIL  fjernbetjening-server svarer ikke >> "%RES%")
%S% shell input keyevent 19
%S% shell input keyevent 19
%S% shell input keyevent 19
%S% shell input keyevent 19
%S% shell input keyevent 19
%S% shell input keyevent 22
%S% shell input keyevent 22
%S% shell input keyevent 22
%S% shell input keyevent 22
%S% shell input keyevent 22
%S% shell input keyevent 22
%S% shell input keyevent 22
%S% shell input keyevent 22
%S% shell input keyevent 22
%S% shell input keyevent 22
%S% shell input keyevent 22
%S% shell input keyevent 22
%S% shell input keyevent 22
timeout /t 3 /nobreak >nul
%S% exec-out screencap -p > test\reg_1_faner.png
%S% shell input keyevent 21
%S% shell input keyevent 21
%S% shell input keyevent 21
%S% shell input keyevent 21
%S% shell input keyevent 21
%S% shell input keyevent 21
%S% shell input keyevent 21
%S% shell input keyevent 21
%S% shell input keyevent 21
%S% shell input keyevent 21
%S% shell input keyevent 21
%S% shell input keyevent 21
%S% shell input keyevent 21
timeout /t 3 /nobreak >nul
%S% shell pidof %PK% >nul 2>&1 && (echo PASS  navigation gennem alle faner >> "%RES%") || (echo FAIL  navigation gennem alle faner - appen koerer ikke >> "%RES%")
%S% shell input keyevent 11
%S% shell input keyevent 16
%S% shell input keyevent 16
timeout /t 30 /nobreak >nul
%S% exec-out screencap -p > test\reg_2_kanal499.png
%S% shell pidof %PK% >nul 2>&1 && (echo PASS  kanal 499 Endeloes TV >> "%RES%") || (echo FAIL  kanal 499 Endeloes TV - appen koerer ikke >> "%RES%")
%S% shell input keyevent 19
timeout /t 10 /nobreak >nul
%S% exec-out screencap -p > test\reg_3_zap.png
%S% shell pidof %PK% >nul 2>&1 && (echo PASS  kanalskift i 499 >> "%RES%") || (echo FAIL  kanalskift i 499 - appen koerer ikke >> "%RES%")
%S% shell input keyevent 4
timeout /t 4 /nobreak >nul
%S% shell input keyevent 11
%S% shell input keyevent 16
%S% shell input keyevent 7
timeout /t 30 /nobreak >nul
%S% exec-out screencap -p > test\reg_4_tema490.png
%S% shell pidof %PK% >nul 2>&1 && (echo PASS  temakanal 490 >> "%RES%") || (echo FAIL  temakanal 490 - appen koerer ikke >> "%RES%")
%S% shell input keyevent 4
timeout /t 4 /nobreak >nul
%S% shell input keyevent 19
%S% shell input keyevent 19
%S% shell input keyevent 19
%S% shell input keyevent 19
%S% shell input keyevent 19
%S% shell input keyevent 21
%S% shell input keyevent 21
%S% shell input keyevent 21
%S% shell input keyevent 21
%S% shell input keyevent 21
%S% shell input keyevent 21
%S% shell input keyevent 21
%S% shell input keyevent 21
%S% shell input keyevent 21
%S% shell input keyevent 21
%S% shell input keyevent 21
%S% shell input keyevent 21
%S% shell input keyevent 21
%S% shell input keyevent 22
timeout /t 1 /nobreak >nul
%S% shell input keyevent 22
timeout /t 1 /nobreak >nul
%S% shell input keyevent 20
timeout /t 8 /nobreak >nul
%S% exec-out screencap -p > test\reg_5_vhs.png
%S% shell pidof %PK% >nul 2>&1 && (echo PASS  VHS-butik >> "%RES%") || (echo FAIL  VHS-butik - appen koerer ikke >> "%RES%")
rem clean state for the performance checks: no dialog or keyboard left over from earlier steps
%S% shell am force-stop %PK%
%S% shell am start -n %PK%/.MainActivity >nul 2>&1
timeout /t 25 /nobreak >nul
rem another app on the TV may already use 8765: RetroVision then takes the next free port
set PORT=8765
for /L %%P in (8774,-1,8765) do (curl -s -m 2 "http://%TVH%:%%P/log" | findstr /c:"RetroVision log" >nul && set PORT=%%P)
curl -s -m 5 "http://%TVH%:%PORT%/perf?reset" >nul
%S% shell "for i in 1 2 3 4 5 6; do input keyevent 20; sleep 0.4; done; for i in 1 2 3 4 5 6 7 8; do input keyevent 22; sleep 0.3; done"
timeout /t 2 /nobreak >nul
curl -s -m 5 http://%TVH%:%PORT%/perf > test\reg_perf_home.txt
for /f "tokens=*" %%L in ('findstr /c:"ms  p50" test\reg_perf_home.txt') do echo INFO  hjem-raekker onDraw: %%L >> "%RES%"
curl -s -m 8 "http://%TVH%:%PORT%/t?m=search&s=dracula" >nul
timeout /t 12 /nobreak >nul
curl -s -m 5 "http://%TVH%:%PORT%/perf?reset" >nul
%S% shell "for i in 1 2 3 4 5 6 7 8 9 10 11 12; do input keyevent 22; sleep 0.3; done; for i in 1 2 3; do input keyevent 20; sleep 0.5; done"
timeout /t 2 /nobreak >nul
curl -s -m 5 http://%TVH%:%PORT%/perf > test\reg_perf.txt
findstr /c:"BUDGET p90 <= 50 ms: OK" test\reg_perf.txt >nul && (echo PASS  VHS-hylder ydelse p90 under 50 ms >> "%RES%") || (echo FAIL  VHS-hylder for langsomme - se test\reg_perf.txt >> "%RES%")
curl -s -m 8 "http://%TVH%:%PORT%/t?m=find&s=Nosferatu" >nul
timeout /t 15 /nobreak >nul
%S% exec-out screencap -p > test\reg_6_katalog.png
curl -s -m 8 http://%TVH%:%PORT%/log > test\reg_log.txt
findstr /c:"KATALOG s" test\reg_log.txt | findstr /c:" OK" >nul && (echo PASS  filmkatalog-soegning >> "%RES%") || (echo FAIL  filmkatalog-soegning - se test\reg_log.txt >> "%RES%")
curl -s -m 20 http://%TVH%:%PORT%/brain > test\reg_brain.txt && (echo PASS  diagnostik /brain svarer >> "%RES%") || (echo FAIL  diagnostik /brain >> "%RES%")
%S% logcat -d -b crash > test\reg_crash.txt 2>&1
findstr /c:"dk.sefblood" test\reg_crash.txt >nul && (echo FAIL  nedbrud fundet - se test\reg_crash.txt >> "%RES%") || (echo PASS  ingen nedbrud >> "%RES%")
findstr /c:"FAIL" "%RES%" >nul && (echo RESULTAT: FEJL FUNDET >> "%RES%") || (echo RESULTAT: ALT BESTAAET >> "%RES%")
echo === BITTI === >> "%LOG%"
