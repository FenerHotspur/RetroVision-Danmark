@echo off
rem 2.0 foer/efter: maaler den installerede app (1.20), bygger 2.0, installerer, maaler 2.0 (Fuld) og 2.0 (Let).
chcp 65001 >nul
call "%~dp0_env.bat"
cd /d "%~dp0\.."
call "%~dp032_perf2.bat" 1.20
if errorlevel 2 exit /b 2
call "%~dp01_build.bat"
cd /d "%~dp0\.."
"%ADB%" -s %TV% install -r release\RetroVisionDanmark-%VER%.apk > test\install_2.0.txt 2>&1
call "%~dp032_perf2.bat" 2.0
call "%~dp032_perf2.bat" 2.0_let 2
curl -s -m 5 "http://%TVH%:8765/t?m=quality&s=0" >nul
echo === ALT FAERDIGT === > test\foer_efter_done.txt
