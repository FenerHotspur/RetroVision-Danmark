@echo off
rem Chromecast GPU check without a new build: the same remote presses in quality Let (2) and Fuld (0),
rem gfxinfo for each. Ends in Fuld (the current setting). Output test\cc_q<m>_gfx.txt.
chcp 65001 >nul
call "%~dp0_env.bat"
cd /d "%~dp0\.."
set CCIP=192.168.1.133
"%ADB%" connect %CCIP%:37691 >nul 2>&1
set D=
for /f "tokens=1" %%D in ('call "%ADB%" devices ^| findstr /c:"%CCIP%" ^| findstr /e /c:"device"') do set D=%%D
if not defined D (echo IKKE FUNDET > test\cc_q_done.txt & exit /b 1)
call :run 2
call :run 0
echo done > test\cc_q_done.txt
exit /b 0
:run
curl -s -m 5 "http://%CCIP%:8765/t?m=quality&s=%1" >nul
timeout /t 2 /nobreak >nul
"%ADB%" -s %D% shell am force-stop %PK%
"%ADB%" -s %D% shell am start -W -n %PK%/.MainActivity >nul 2>&1
timeout /t 20 /nobreak >nul
"%ADB%" -s %D% shell input keyevent 20
timeout /t 3 /nobreak >nul
"%ADB%" -s %D% shell dumpsys gfxinfo %PK% reset >nul
for /L %%N in (1,1,6) do ("%ADB%" -s %D% shell input keyevent 22 & timeout /t 1 /nobreak >nul)
for /L %%N in (1,1,6) do ("%ADB%" -s %D% shell input keyevent 21 & timeout /t 1 /nobreak >nul)
"%ADB%" -s %D% shell dumpsys gfxinfo %PK% > test\cc_q%1_gfx.txt
"%ADB%" -s %D% exec-out screencap -p > test\cc_q%1.png
goto :eof
