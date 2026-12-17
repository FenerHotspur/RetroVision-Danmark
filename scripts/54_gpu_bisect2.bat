@echo off
rem 2.3 Chromecast GPU bisect: build + install once, then the same 12 presses with one effect switched off at a
rem time (/t?m=gfx, test only, not saved; ends with everything on). Output test\gb_<bits>.txt (gfxinfo).
chcp 65001 >nul
call "%~dp01_build.bat"
cd /d "%~dp0\.."
findstr /c:"BUILD OK" test\build_log.txt >nul || (echo BUILD FAILED > test\gb_done.txt & exit /b 1)
call "%~dp0_env.bat"
cd /d "%~dp0\.."
set CCIP=192.168.1.133
"%ADB%" connect %CCIP%:37691 >nul 2>&1
set D=
for /f "tokens=1" %%D in ('call "%ADB%" devices ^| findstr /c:"%CCIP%" ^| findstr /e /c:"device"') do set D=%%D
if not defined D (echo IKKE FUNDET > test\gb_done.txt & exit /b 1)
"%ADB%" -s %D% install -r release\RetroVisionDanmark-%VER%.apk > test\gb_install.txt 2>&1
"%ADB%" -s %D% shell input keyevent 224
"%ADB%" -s %D% shell am force-stop %PK%
"%ADB%" -s %D% shell am start -W -n %PK%/.MainActivity >nul 2>&1
timeout /t 25 /nobreak >nul
"%ADB%" -s %D% shell input keyevent 20
timeout /t 3 /nobreak >nul
for %%B in (0 1 2 4 8 16 32 64 127 0) do call :run %%B
"%ADB%" -s %D% shell dumpsys meminfo %PK% | findstr /c:"TOTAL PSS" /c:"Graphics" > test\gb_mem.txt
echo done > test\gb_done.txt
exit /b 0
:run
curl -s -m 5 "http://%CCIP%:8765/t?m=gfx&s=%1" >nul
timeout /t 2 /nobreak >nul
"%ADB%" -s %D% shell dumpsys gfxinfo %PK% reset >nul
for /L %%N in (1,1,6) do ("%ADB%" -s %D% shell input keyevent 22 & timeout /t 1 /nobreak >nul)
for /L %%N in (1,1,6) do ("%ADB%" -s %D% shell input keyevent 21 & timeout /t 1 /nobreak >nul)
"%ADB%" -s %D% shell dumpsys gfxinfo %PK% > test\gb_%1.txt
goto :eof
