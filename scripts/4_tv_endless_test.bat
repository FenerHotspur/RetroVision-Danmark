@echo off
rem Thomson TV over wireless debugging: installs RetroVision, opens channel 499 (endless TV),
rem zaps a few times and saves screenshots + player log. Touches nothing else on the TV.
chcp 65001 >nul
call "%~dp0_env.bat"
cd /d "%~dp0\.."
set LOG=%cd%\test\tv_log.txt
set S="%ADB%" -s %TV%
echo === %DATE% %TIME% === > "%LOG%"
"%ADB%" connect %TV% >> "%LOG%" 2>&1
%S% get-state >> "%LOG%" 2>&1
if errorlevel 1 (echo TV NOT REACHABLE >> "%LOG%" & echo === BITTI === >> "%LOG%" & exit /b 2)
%S% shell getprop ro.product.model >> "%LOG%" 2>&1
%S% shell getprop ro.build.version.release >> "%LOG%" 2>&1
%S% install -r release\RetroVisionDanmark-%VER%.apk >> "%LOG%" 2>&1
%S% logcat -c
%S% shell am force-stop %PK%
%S% shell am start -W -n %PK%/.MainActivity >> "%LOG%" 2>&1
timeout /t 10 /nobreak >nul
%S% exec-out screencap -p > test\tv_00_start.png
rem channel 499
%S% shell input keyevent 11
%S% shell input keyevent 16
%S% shell input keyevent 16
timeout /t 25 /nobreak >nul
%S% exec-out screencap -p > test\tv_01.png
for /l %%i in (2,1,7) do (
  %S% shell input keyevent 19
  timeout /t 22 /nobreak >nul
  %S% exec-out screencap -p > test\tv_0%%i.png
)
echo --- player >> "%LOG%"
%S% logcat -d -v brief | findstr /i "RVTV MediaPlayer NuPlayer CCodec ACodec MediaCodec hevc avc Codec2 AndroidRuntime" > test\tv_player_log.txt
%S% logcat -d -b crash -t 60 >> "%LOG%"
%S% shell pidof %PK% >> "%LOG%"
echo === BITTI === >> "%LOG%"
