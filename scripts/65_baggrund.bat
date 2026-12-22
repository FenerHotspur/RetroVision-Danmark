@echo off
rem Yvonnes Video opened with the remote through the menu, a series with season shelves, Afspil, and where slow frames come from.
chcp 65001 >nul
if not exist "%~dp0..\test\baggrund" mkdir "%~dp0..\test\baggrund"
call "%~dp01_build.bat"
cd /d "%~dp0\.."
findstr /c:"BUILD OK" test\build_log.txt >nul || (echo BUILD FAILED > test\baggrund\done.txt & exit /b 1)
call "%~dp0_env.bat"
cd /d "%~dp0\.."
set CCIP=192.168.1.104
"%ADB%" connect %CCIP%:39509 >nul 2>&1
set D=
for /f "tokens=1" %%D in ('call "%ADB%" devices ^| findstr /c:"%CCIP%" ^| findstr /e /c:"device"') do set D=%%D
if not defined D (echo IKKE FUNDET > test\baggrund\done.txt & exit /b 1)
"%ADB%" -s %D% install -r release\RetroVisionDanmark-%VER%.apk > test\baggrund\install.txt 2>&1
"%ADB%" -s %D% logcat -b crash -c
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
"%ADB%" -s %D% shell input keyevent 20
"%ADB%" -s %D% shell input keyevent 20
for /L %%N in (1,1,4) do ("%ADB%" -s %D% shell input keyevent 22 & ping -n 1 -w 500 127.0.0.1 >nul)
"%ADB%" -s %D% shell dumpsys gfxinfo %PK% > test\baggrund\gfx.txt
curl -s -m 8 "http://%CCIP%:8765/perf" > test\baggrund\perf.txt
timeout /t 3 /nobreak >nul
"%ADB%" -s %D% exec-out screencap -p > test\baggrund\01_film_a.png
"%ADB%" -s %D% shell input keyevent 22
timeout /t 3 /nobreak >nul
"%ADB%" -s %D% exec-out screencap -p > test\baggrund\02_film_b.png
"%ADB%" -s %D% shell input keyevent 20
timeout /t 3 /nobreak >nul
"%ADB%" -s %D% exec-out screencap -p > test\baggrund\03_film_c.png
"%ADB%" -s %D% shell input keyevent 23
timeout /t 1 /nobreak >nul
"%ADB%" -s %D% shell input keyevent 23
timeout /t 20 /nobreak >nul
"%ADB%" -s %D% exec-out screencap -p > test\baggrund\04_afspil.png
"%ADB%" -s %D% shell input keyevent 4
timeout /t 4 /nobreak >nul
"%ADB%" -s %D% exec-out screencap -p > test\baggrund\05_tilbage.png
curl -s -m 5 "http://%CCIP%:8765/t?m=act&s=yvonne:3" >nul
timeout /t 8 /nobreak >nul
"%ADB%" -s %D% shell input keyevent 20 22 22 22
timeout /t 3 /nobreak >nul
"%ADB%" -s %D% exec-out screencap -p > test\baggrund\10_serie.png
"%ADB%" -s %D% shell input keyevent 23
timeout /t 1 /nobreak >nul
"%ADB%" -s %D% shell input keyevent 23
timeout /t 6 /nobreak >nul
"%ADB%" -s %D% exec-out screencap -p > test\baggrund\11_flere_saesoner.png
"%ADB%" -s %D% shell input keyevent 4
timeout /t 2 /nobreak >nul
"%ADB%" -s %D% exec-out screencap -p > test\baggrund\12_ud_af_serien.png
curl -s -m 8 "http://%CCIP%:8765/log" > test\baggrund\log.txt
"%ADB%" -s %D% logcat -d -b crash > test\baggrund\crash.txt
echo done > test\baggrund\done.txt
