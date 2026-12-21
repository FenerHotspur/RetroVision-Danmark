@echo off
rem Yvonnes Video store, full test on the Chromecast: every tab, selection, open, REC + animation, duplicate guard,
rem restart persistence, rename, sort, removal, search, gfxinfo, rest of the app. Output test\yvonne\*.
chcp 65001 >nul
if not exist "%~dp0..\test\yvonne" mkdir "%~dp0..\test\yvonne"
call "%~dp01_build.bat"
cd /d "%~dp0\.."
findstr /c:"BUILD OK" test\build_log.txt >nul || (echo BUILD FAILED > test\yvonne\done.txt & exit /b 1)
call "%~dp0_env.bat"
cd /d "%~dp0\.."
set CCIP=192.168.1.104
"%ADB%" connect %CCIP%:39509 >nul 2>&1
set D=
for /f "tokens=1" %%D in ('call "%ADB%" devices ^| findstr /c:"%CCIP%" ^| findstr /e /c:"device"') do set D=%%D
if not defined D (echo IKKE FUNDET > test\yvonne\done.txt & exit /b 1)
"%ADB%" -s %D% install -r release\RetroVisionDanmark-%VER%.apk > test\yvonne\install.txt 2>&1
"%ADB%" -s %D% shell input keyevent 224
"%ADB%" -s %D% shell am force-stop %PK%
"%ADB%" -s %D% shell am start -W -n %PK%/.MainActivity >nul 2>&1
timeout /t 25 /nobreak >nul
curl -s -m 8 "http://%CCIP%:8765/backup" > test\yvonne\backup_0.json
curl -s -m 5 "http://%CCIP%:8765/t?m=act&s=yvonne:0" >nul
timeout /t 10 /nobreak >nul
"%ADB%" -s %D% exec-out screencap -p > test\yvonne\01_hjem.png
curl -s -m 5 "http://%CCIP%:8765/t?m=act&s=yvonne:1" >nul
timeout /t 6 /nobreak >nul
"%ADB%" -s %D% exec-out screencap -p > test\yvonne\02_kassettesamling.png
curl -s -m 5 "http://%CCIP%:8765/t?m=act&s=yvonne:2" >nul
timeout /t 6 /nobreak >nul
"%ADB%" -s %D% exec-out screencap -p > test\yvonne\03_film.png
curl -s -m 5 "http://%CCIP%:8765/t?m=act&s=yvonne:3" >nul
timeout /t 6 /nobreak >nul
"%ADB%" -s %D% exec-out screencap -p > test\yvonne\04_serier.png
curl -s -m 5 "http://%CCIP%:8765/t?m=act&s=yvonne:4" >nul
timeout /t 6 /nobreak >nul
"%ADB%" -s %D% exec-out screencap -p > test\yvonne\05_youtube.png
curl -s -m 5 "http://%CCIP%:8765/t?m=act&s=yvonne:5" >nul
timeout /t 6 /nobreak >nul
"%ADB%" -s %D% exec-out screencap -p > test\yvonne\06_senest.png
curl -s -m 5 "http://%CCIP%:8765/t?m=act&s=yvonne:2" >nul
timeout /t 6 /nobreak >nul
"%ADB%" -s %D% shell dumpsys gfxinfo %PK% reset >nul
"%ADB%" -s %D% shell input keyevent 22
timeout /t 1 /nobreak >nul
"%ADB%" -s %D% shell input keyevent 22
timeout /t 1 /nobreak >nul
"%ADB%" -s %D% shell input keyevent 22
timeout /t 1 /nobreak >nul
"%ADB%" -s %D% shell input keyevent 22
timeout /t 1 /nobreak >nul
"%ADB%" -s %D% shell input keyevent 22
timeout /t 1 /nobreak >nul
"%ADB%" -s %D% shell input keyevent 22
timeout /t 1 /nobreak >nul
"%ADB%" -s %D% shell input keyevent 20
timeout /t 1 /nobreak >nul
"%ADB%" -s %D% shell input keyevent 22
timeout /t 1 /nobreak >nul
"%ADB%" -s %D% shell input keyevent 19
timeout /t 1 /nobreak >nul
"%ADB%" -s %D% shell dumpsys gfxinfo %PK% > test\yvonne\gfx_hylder.txt
"%ADB%" -s %D% exec-out screencap -p > test\yvonne\07_valgt_kassette.png
"%ADB%" -s %D% shell input keyevent 23
timeout /t 2 /nobreak >nul
"%ADB%" -s %D% exec-out screencap -p > test\yvonne\08_aabnet_kassette.png
"%ADB%" -s %D% shell input keyevent 22 22
timeout /t 1 /nobreak >nul
"%ADB%" -s %D% shell input keyevent 23
"%ADB%" -s %D% exec-out screencap -p > test\yvonne\09_rec_animation.png
timeout /t 2 /nobreak >nul
"%ADB%" -s %D% exec-out screencap -p > test\yvonne\10_rec_gemt.png
timeout /t 2 /nobreak >nul
"%ADB%" -s %D% shell input keyevent 23
timeout /t 1 /nobreak >nul
"%ADB%" -s %D% exec-out screencap -p > test\yvonne\11_rec_dublet.png
timeout /t 4 /nobreak >nul
curl -s -m 8 "http://%CCIP%:8765/backup" > test\yvonne\backup_1_efter_rec.json
"%ADB%" -s %D% shell am force-stop %PK%
"%ADB%" -s %D% shell am start -W -n %PK%/.MainActivity >nul 2>&1
timeout /t 25 /nobreak >nul
curl -s -m 8 "http://%CCIP%:8765/backup" > test\yvonne\backup_2_efter_genstart.json
curl -s -m 5 "http://%CCIP%:8765/t?m=act&s=yvonne:1" >nul
timeout /t 6 /nobreak >nul
"%ADB%" -s %D% exec-out screencap -p > test\yvonne\12_kassetterum_efter_genstart.png
"%ADB%" -s %D% shell input keyevent 23
timeout /t 1 /nobreak >nul
"%ADB%" -s %D% shell input keyevent 22 22 22
timeout /t 1 /nobreak >nul
"%ADB%" -s %D% shell input keyevent 23
timeout /t 3 /nobreak >nul
"%ADB%" -s %D% shell input text Fredagsfilm
timeout /t 1 /nobreak >nul
"%ADB%" -s %D% exec-out screencap -p > test\yvonne\13_omdoeb_dialog.png
"%ADB%" -s %D% shell input keyevent 66
timeout /t 1 /nobreak >nul
"%ADB%" -s %D% shell input keyevent 66
timeout /t 2 /nobreak >nul
"%ADB%" -s %D% exec-out screencap -p > test\yvonne\14_omdoebt.png
timeout /t 2 /nobreak >nul
"%ADB%" -s %D% shell input keyevent 22
timeout /t 1 /nobreak >nul
"%ADB%" -s %D% shell input keyevent 23
timeout /t 2 /nobreak >nul
"%ADB%" -s %D% exec-out screencap -p > test\yvonne\15_sorteret.png
"%ADB%" -s %D% shell input keyevent 21 21
timeout /t 1 /nobreak >nul
"%ADB%" -s %D% shell input keyevent 23
timeout /t 1 /nobreak >nul
"%ADB%" -s %D% shell input keyevent 23
timeout /t 2 /nobreak >nul
"%ADB%" -s %D% exec-out screencap -p > test\yvonne\16_fjernet.png
timeout /t 3 /nobreak >nul
curl -s -m 8 "http://%CCIP%:8765/backup" > test\yvonne\backup_3_efter_fjern.json
"%ADB%" -s %D% shell input keyevent 19
timeout /t 1 /nobreak >nul
"%ADB%" -s %D% shell input keyevent 22 22 22 22 22
timeout /t 1 /nobreak >nul
"%ADB%" -s %D% shell input keyevent 23
timeout /t 3 /nobreak >nul
"%ADB%" -s %D% shell input text chaplin
"%ADB%" -s %D% shell input keyevent 66
timeout /t 1 /nobreak >nul
"%ADB%" -s %D% shell input keyevent 66
timeout /t 4 /nobreak >nul
"%ADB%" -s %D% exec-out screencap -p > test\yvonne\17_soegning.png
"%ADB%" -s %D% shell input keyevent 4 4 4
timeout /t 3 /nobreak >nul
"%ADB%" -s %D% exec-out screencap -p > test\yvonne\18_resten_af_appen.png
curl -s -m 8 "http://%CCIP%:8765/log" > test\yvonne\log.txt
"%ADB%" -s %D% logcat -d -b crash > test\yvonne\crash.txt
echo done > test\yvonne\done.txt
