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
rem memory: home, then Yvonnes Video after a walk along the shelves
"%ADB%" -s %D% shell am force-stop %PK%
"%ADB%" -s %D% shell am start -W -n %PK%/.MainActivity >nul 2>&1
timeout /t 30 /nobreak >nul
"%ADB%" -s %D% shell dumpsys meminfo %PK% | findstr /c:"TOTAL PSS" > test\release\mem_home.txt
set PORT=8765
for /L %%P in (8774,-1,8765) do (curl -s -m 2 "http://192.168.1.104:%%P/log" | findstr /c:"RetroVision log" >nul && set PORT=%%P)
curl -s -m 5 "http://192.168.1.104:%PORT%/t?m=act&s=yvonne:2" >nul
timeout /t 14 /nobreak >nul
"%ADB%" -s %D% exec-out screencap -p > test\release\yvonne.png
curl -s -m 5 "http://192.168.1.104:%PORT%/perf?reset" >nul
"%ADB%" -s %D% shell dumpsys gfxinfo %PK% reset >nul
for /L %%N in (1,1,20) do ("%ADB%" -s %D% shell input keyevent 22 & ping -n 1 -w 500 127.0.0.1 >nul)
"%ADB%" -s %D% shell input keyevent 20
for /L %%N in (1,1,10) do ("%ADB%" -s %D% shell input keyevent 22 & ping -n 1 -w 500 127.0.0.1 >nul)
curl -s -m 8 "http://192.168.1.104:%PORT%/perf" > test\release\perf.txt
"%ADB%" -s %D% shell dumpsys gfxinfo %PK% | findstr /c:"frames" /c:"percentile" > test\release\gfx.txt
"%ADB%" -s %D% shell dumpsys meminfo %PK% | findstr /c:"TOTAL PSS" > test\release\mem_yvonne.txt
"%ADB%" -s %D% logcat -d -b crash > test\release\crash.txt
copy /y test\regression_result.txt test\release\ >nul
copy /y release\RetroVisionDanmark-%VER%.apk test\release\built.apk >nul
echo done > test\release\done.txt
