@echo off
rem Finds the TV's wireless-debugging port by itself (mDNS), installs the newest RetroVision,
rem Plex teshisi: TV laptoptaki Plex sunucusuna ulasabiliyor mu? Okur, degistirmez.
chcp 65001 >nul
call "%~dp0_env.bat"
cd /d "%~dp0\.."
set LOG=%cd%\test\tv_plex2.txt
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
echo --- TV app /brain: >> "%LOG%"
curl -s -m 10 http://192.168.1.193:8765/brain >> "%LOG%" 2>&1
echo. >> "%LOG%"
echo --- TV curl: >> "%LOG%"
%S% shell "curl -s -m 6 http://192.168.1.197:32400/identity" >> "%LOG%" 2>&1
echo --- TV nc: >> "%LOG%"
%S% shell "nc -z -w 3 192.168.1.197 32400 && echo PORT_ACIK || echo PORT_KAPALI" >> "%LOG%" 2>&1
echo --- PC firewall: >> "%LOG%"
netsh advfirewall firewall show rule name=all | findstr /i /c:"Plex" >> "%LOG%" 2>&1
netstat -ano | findstr /c:":32400" >> "%LOG%"
echo === BITTI === >> "%LOG%"
