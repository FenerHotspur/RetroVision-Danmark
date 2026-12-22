@echo off
rem Yvonnes Video opened with the remote through the menu, a series with season shelves, Afspil, and where slow frames come from.
chcp 65001 >nul
if not exist "%~dp0..\test\saeson" mkdir "%~dp0..\test\saeson"
call "%~dp01_build.bat"
cd /d "%~dp0\.."
findstr /c:"BUILD OK" test\build_log.txt >nul || (echo BUILD FAILED > test\saeson\done.txt & exit /b 1)
call "%~dp0_env.bat"
cd /d "%~dp0\.."
set CCIP=192.168.1.104
"%ADB%" connect %CCIP%:39509 >nul 2>&1
set D=
for /f "tokens=1" %%D in ('call "%ADB%" devices ^| findstr /c:"%CCIP%" ^| findstr /e /c:"device"') do set D=%%D
if not defined D (echo IKKE FUNDET > test\saeson\done.txt & exit /b 1)
"%ADB%" -s %D% install -r release\RetroVisionDanmark-%VER%.apk > test\saeson\install.txt 2>&1
"%ADB%" -s %D% logcat -b crash -c
"%ADB%" -s %D% shell input keyevent 224
"%ADB%" -s %D% shell am force-stop %PK%
"%ADB%" -s %D% shell am start -W -n %PK%/.MainActivity >nul 2>&1
timeout /t 25 /nobreak >nul
"%ADB%" -s %D% shell input keyevent 4
timeout /t 1 /nobreak >nul
"%ADB%" -s %D% exec-out screencap -p > test\saeson\01_menu.png
for /L %%N in (1,1,30) do ("%ADB%" -s %D% shell input keyevent 19)
"%ADB%" -s %D% shell input keyevent 20
"%ADB%" -s %D% shell input keyevent 20
for /L %%N in (1,1,15) do ("%ADB%" -s %D% shell input keyevent 20)
timeout /t 1 /nobreak >nul
"%ADB%" -s %D% exec-out screencap -p > test\saeson\02_menu_yvonne.png
"%ADB%" -s %D% shell input keyevent 23
timeout /t 8 /nobreak >nul
"%ADB%" -s %D% exec-out screencap -p > test\saeson\03_aabnet_fra_menu.png
curl -s -m 5 "http://%CCIP%:8765/t?m=act&s=yvonne:2" >nul
timeout /t 12 /nobreak >nul
curl -s -m 5 "http://%CCIP%:8765/perf?reset" >nul
for /L %%N in (1,1,12) do ("%ADB%" -s %D% shell input keyevent 22 & ping -n 1 -w 500 127.0.0.1 >nul)
"%ADB%" -s %D% shell input keyevent 20
for /L %%N in (1,1,8) do ("%ADB%" -s %D% shell input keyevent 22 & ping -n 1 -w 500 127.0.0.1 >nul)
"%ADB%" -s %D% shell input keyevent 20
"%ADB%" -s %D% shell input keyevent 20
for /L %%N in (1,1,4) do ("%ADB%" -s %D% shell input keyevent 22 & ping -n 1 -w 500 127.0.0.1 >nul)
curl -s -m 8 "http://%CCIP%:8765/perf" > test\saeson\perf.txt
"%ADB%" -s %D% shell input keyevent 23
timeout /t 1 /nobreak >nul
"%ADB%" -s %D% shell input keyevent 23
timeout /t 20 /nobreak >nul
"%ADB%" -s %D% exec-out screencap -p > test\saeson\04_afspil.png
"%ADB%" -s %D% shell input keyevent 4
timeout /t 4 /nobreak >nul
"%ADB%" -s %D% exec-out screencap -p > test\saeson\05_tilbage.png
curl -s -m 5 "http://%CCIP%:8765/t?m=act&s=yvonne:3" >nul
timeout /t 8 /nobreak >nul
"%ADB%" -s %D% shell input keyevent 20
timeout /t 2 /nobreak >nul
"%ADB%" -s %D% exec-out screencap -p > test\saeson\06_serie.png
"%ADB%" -s %D% shell input keyevent 23
timeout /t 1 /nobreak >nul
"%ADB%" -s %D% shell input keyevent 23
timeout /t 6 /nobreak >nul
"%ADB%" -s %D% exec-out screencap -p > test\saeson\07_saesoner.png
"%ADB%" -s %D% shell input keyevent 20
timeout /t 2 /nobreak >nul
"%ADB%" -s %D% exec-out screencap -p > test\saeson\08_saeson2.png
"%ADB%" -s %D% shell input keyevent 23
"%ADB%" -s %D% shell input keyevent 23
timeout /t 18 /nobreak >nul
"%ADB%" -s %D% exec-out screencap -p > test\saeson\09_afsnit.png
"%ADB%" -s %D% shell input keyevent 4
timeout /t 4 /nobreak >nul
"%ADB%" -s %D% shell input keyevent 4
timeout /t 2 /nobreak >nul
"%ADB%" -s %D% exec-out screencap -p > test\saeson\10_tilbage_til_serier.png
curl -s -m 8 "http://%CCIP%:8765/log" > test\saeson\log.txt
"%ADB%" -s %D% logcat -d -b crash > test\saeson\crash.txt
echo done > test\saeson\done.txt
