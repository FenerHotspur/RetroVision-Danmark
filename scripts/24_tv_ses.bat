@echo off
rem Finds the TV's wireless-debugging port by itself (mDNS), installs the newest RetroVision,
rem Ses teshisi: TV ses seviyesi, sessiz durumu, ses cikisi ve oynaticinin ses durumunu okur. Hicbir seyi degistirmez.
chcp 65001 >nul
call "%~dp0_env.bat"
cd /d "%~dp0\.."
set LOG=%cd%\test\tv_ses.txt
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
%S% shell dumpsys audio > test\tv_audio_full.txt 2>&1
findstr /i /c:"STREAM_MUSIC" /c:"Muted" /c:"muted" /c:"mute" /c:"Devices:" /c:"stream volumes" /c:"Ringer mode" /c:"hdmi" /c:"arc" /c:"spdif" /c:"speaker" test\tv_audio_full.txt >> "%LOG%"
%S% shell dumpsys media_session > test\tv_media.txt 2>&1
%S% shell settings get system volume_music_speaker >> "%LOG%" 2>&1
%S% shell cmd media_session volume --stream 3 --get >> "%LOG%" 2>&1
%S% logcat -d -t 400 *:W > test\tv_logcat.txt 2>&1
%S% exec-out screencap -p > test\tv_ses.png
echo === BITTI === >> "%LOG%"
