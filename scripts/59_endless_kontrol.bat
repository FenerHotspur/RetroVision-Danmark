@echo off
rem Endless TV controls: OK OK = hold (no auto change), right = next, left = previous programme. Output test\endless\*.
chcp 65001 >nul
if not exist "%~dp0..\test\endless" mkdir "%~dp0..\test\endless"
call "%~dp01_build.bat"
cd /d "%~dp0\.."
findstr /c:"BUILD OK" test\build_log.txt >nul || (echo BUILD FAILED > test\endless\done.txt & exit /b 1)
call "%~dp0_env.bat"
cd /d "%~dp0\.."
set CCIP=192.168.1.104
"%ADB%" connect %CCIP%:39509 >nul 2>&1
set D=
for /f "tokens=1" %%D in ('call "%ADB%" devices ^| findstr /c:"%CCIP%" ^| findstr /e /c:"device"') do set D=%%D
if not defined D (echo IKKE FUNDET > test\endless\done.txt & exit /b 1)
"%ADB%" -s %D% install -r release\RetroVisionDanmark-%VER%.apk > test\endless\install.txt 2>&1
"%ADB%" -s %D% shell input keyevent 224
"%ADB%" -s %D% shell am force-stop %PK%
"%ADB%" -s %D% shell am start -W -n %PK%/.MainActivity >nul 2>&1
timeout /t 25 /nobreak >nul
curl -s -m 5 "http://%CCIP%:8765/log?reset" >nul
curl -s -m 5 "http://%CCIP%:8765/t?m=act&s=endless" >nul
timeout /t 30 /nobreak >nul
"%ADB%" connect %CCIP%:%CCPORT% >nul 2>&1
"%ADB%" -s %D% exec-out screencap -p > test\endless\1_start.png
curl -s -m 5 "http://%CCIP%:8765/k?c=23" >nul
timeout /t 1 /nobreak >nul
curl -s -m 5 "http://%CCIP%:8765/k?c=23" >nul
timeout /t 1 /nobreak >nul
"%ADB%" connect %CCIP%:%CCPORT% >nul 2>&1
"%ADB%" -s %D% exec-out screencap -p > test\endless\2_bliv_her.png
curl -s -m 5 "http://%CCIP%:8765/k?c=22" >nul
timeout /t 30 /nobreak >nul
"%ADB%" connect %CCIP%:%CCPORT% >nul 2>&1
"%ADB%" -s %D% exec-out screencap -p > test\endless\3_naeste.png
curl -s -m 5 "http://%CCIP%:8765/k?c=21" >nul
timeout /t 1 /nobreak >nul
"%ADB%" connect %CCIP%:%CCPORT% >nul 2>&1
"%ADB%" -s %D% exec-out screencap -p > test\endless\4_forrige_toast.png
timeout /t 30 /nobreak >nul
curl -s -m 5 "http://%CCIP%:8765/k?c=23" >nul
timeout /t 1 /nobreak >nul
"%ADB%" connect %CCIP%:%CCPORT% >nul 2>&1
"%ADB%" -s %D% exec-out screencap -p > test\endless\5_forrige_spiller.png
curl -s -m 5 "http://%CCIP%:8765/k?c=23" >nul
timeout /t 2 /nobreak >nul
"%ADB%" connect %CCIP%:%CCPORT% >nul 2>&1
"%ADB%" -s %D% exec-out screencap -p > test\endless\6_skift_igen.png
curl -s -m 8 "http://%CCIP%:8765/log" > test\endless\log.txt
"%ADB%" -s %D% shell input keyevent 4
"%ADB%" -s %D% logcat -d -b crash > test\endless\crash.txt
echo done > test\endless\done.txt
