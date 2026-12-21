@echo off
rem Yvonnes Video: frame times on the shelves (gfxinfo + /perf), loaded posters, leaving the store with Back.
chcp 65001 >nul
if not exist "%~dp0..\test\yvonne" mkdir "%~dp0..\test\yvonne"
call "%~dp01_build.bat"
cd /d "%~dp0\.."
findstr /c:"BUILD OK" test\build_log.txt >nul || (echo BUILD FAILED > test\yvonne\done58.txt & exit /b 1)
call "%~dp0_env.bat"
cd /d "%~dp0\.."
set CCIP=192.168.1.104
"%ADB%" connect %CCIP%:39509 >nul 2>&1
set D=
for /f "tokens=1" %%D in ('call "%ADB%" devices ^| findstr /c:"%CCIP%" ^| findstr /e /c:"device"') do set D=%%D
if not defined D (echo IKKE FUNDET > test\yvonne\done58.txt & exit /b 1)
"%ADB%" -s %D% install -r release\RetroVisionDanmark-%VER%.apk > test\yvonne\install58.txt 2>&1
"%ADB%" -s %D% shell input keyevent 224
"%ADB%" -s %D% shell am force-stop %PK%
"%ADB%" -s %D% shell am start -W -n %PK%/.MainActivity >nul 2>&1
timeout /t 25 /nobreak >nul
curl -s -m 5 "http://%CCIP%:8765/t?m=act&s=yvonne:2" >nul
timeout /t 12 /nobreak >nul
curl -s -m 5 "http://%CCIP%:8765/perf?reset" >nul
"%ADB%" -s %D% shell dumpsys gfxinfo %PK% reset >nul
for /L %%N in (1,1,12) do ("%ADB%" -s %D% shell input keyevent 22 & ping -n 1 -w 500 127.0.0.1 >nul)
"%ADB%" -s %D% shell input keyevent 20
for /L %%N in (1,1,8) do ("%ADB%" -s %D% shell input keyevent 22 & ping -n 1 -w 500 127.0.0.1 >nul)
"%ADB%" -s %D% shell dumpsys gfxinfo %PK% > test\yvonne\gfx58.txt
curl -s -m 8 "http://%CCIP%:8765/perf" > test\yvonne\perf58.txt
timeout /t 3 /nobreak >nul
"%ADB%" -s %D% exec-out screencap -p > test\yvonne\19_film_fyldte_hylder.png
"%ADB%" -s %D% shell input keyevent 4
timeout /t 1 /nobreak >nul
"%ADB%" -s %D% shell input keyevent 4
timeout /t 3 /nobreak >nul
"%ADB%" -s %D% exec-out screencap -p > test\yvonne\18_resten_af_appen.png
"%ADB%" -s %D% logcat -d -b crash > test\yvonne\crash58.txt
echo done > test\yvonne\done58.txt
