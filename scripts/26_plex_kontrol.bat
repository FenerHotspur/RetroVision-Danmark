@echo off
rem Plex kontrol: Plex Media Server calisiyor mu, cevap veriyor mu? Kapaliysa baslatir. Baska bir sey degistirmez.
chcp 65001 >nul
cd /d "%~dp0\.."
set LOG=%cd%\test\plex_kontrol.txt
echo === %DATE% %TIME% === > "%LOG%"
echo --- islem: >> "%LOG%"
tasklist /fi "imagename eq Plex Media Server.exe" >> "%LOG%" 2>&1
echo --- cevap once: >> "%LOG%"
curl -s -m 6 http://127.0.0.1:32400/identity >> "%LOG%" 2>&1
echo. >> "%LOG%"
echo curl kod=%ERRORLEVEL% >> "%LOG%"
tasklist /fi "imagename eq Plex Media Server.exe" | findstr /i "Plex" >nul && goto :check
set PMS=
if exist "%ProgramFiles%\Plex\Plex Media Server\Plex Media Server.exe" set "PMS=%ProgramFiles%\Plex\Plex Media Server\Plex Media Server.exe"
if exist "%ProgramFiles(x86)%\Plex\Plex Media Server\Plex Media Server.exe" set "PMS=%ProgramFiles(x86)%\Plex\Plex Media Server\Plex Media Server.exe"
if exist "%LOCALAPPDATA%\Programs\Plex\Plex Media Server\Plex Media Server.exe" set "PMS=%LOCALAPPDATA%\Programs\Plex\Plex Media Server\Plex Media Server.exe"
echo PMS=%PMS% >> "%LOG%"
if not defined PMS (echo PLEX BULUNAMADI >> "%LOG%" & goto :end)
start "" "%PMS%"
echo BASLATILDI >> "%LOG%"
timeout /t 25 /nobreak >nul
:check
echo --- cevap sonra: >> "%LOG%"
curl -s -m 8 http://127.0.0.1:32400/identity >> "%LOG%" 2>&1
echo. >> "%LOG%"
echo curl kod=%ERRORLEVEL% >> "%LOG%"
ipconfig | findstr /c:"IPv4" >> "%LOG%"
type "%LOCALAPPDATA%\Plex Media Server\Logs\Plex Media Server.log" 2>nul | findstr /i "ERROR WARN" > test\plex_errors.txt
:end
echo === BITTI === >> "%LOG%"
