@echo off
rem Release check: build, regression test 20, version on the Chromecast, pull the installed APK back. Output test\release\*.
chcp 65001 >nul
cd /d "%~dp0\.."
if not exist test\release mkdir test\release
del /q test\release\*.* >nul 2>&1
call "%~dp01_build.bat"
cd /d "%~dp0\.."
findstr /c:"BUILD OK" test\build_log.txt >nul || (echo BUILD FAILED > test\release\done.txt & exit /b 1)
call "%~dp0_env.bat"
"%ADB%" connect 192.168.1.104:39509 >nul 2>&1
call "%~dp020_regressionstest.bat"
cd /d "%~dp0\.."
call "%~dp0_env.bat"
set D=
for /f "tokens=1" %%D in ('call "%ADB%" devices ^| findstr /c:"192.168.1.104" ^| findstr /e /c:"device"') do set D=%%D
"%ADB%" devices > test\release\devices.txt
"%ADB%" -s %D% shell dumpsys package %PK% | findstr /c:"versionName" /c:"versionCode" /c:"firstInstallTime" /c:"lastUpdateTime" > test\release\version.txt
for /f "tokens=2 delims=:" %%P in ('call "%ADB%" -s %D% shell pm path %PK%') do "%ADB%" -s %D% pull %%P test\release\installed.apk >nul 2>&1
copy /y test\regression_result.txt test\release\ >nul
copy /y release\RetroVisionDanmark-%VER%.apk test\release\built.apk >nul
echo done > test\release\done.txt
