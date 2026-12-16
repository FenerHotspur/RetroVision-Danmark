@echo off
rem Release check: build 2.x from this folder, run the regression test (first device found), then install the same
rem APK on EVERY connected device (Chromecast + Thomson on 5555) and record versionName + APK hash per device.
chcp 65001 >nul
call "%~dp01_build.bat"
cd /d "%~dp0\.."
findstr /c:"BUILD OK" test\build_log.txt >nul || exit /b 1
call "%~dp020_regressionstest.bat"
call "%~dp0_env.bat"
cd /d "%~dp0\.."
set OUT=%cd%\test\frigiv.txt
echo === %DATE% %TIME% VER=%VER% === > "%OUT%"
certutil -hashfile release\RetroVisionDanmark-%VER%.apk SHA256 >> "%OUT%"
"%ADB%" connect 192.168.1.117:5555 >> "%OUT%" 2>&1
timeout /t 4 /nobreak >nul
for /f "tokens=1" %%D in ('call "%ADB%" devices ^| findstr /c:"192.168.1." ^| findstr /e /c:"device"') do call :one %%D
echo === BITTI === >> "%OUT%"
exit /b 0
:one
echo --- %1 >> "%OUT%"
"%ADB%" -s %1 shell getprop ro.product.model >> "%OUT%"
"%ADB%" -s %1 install -r release\RetroVisionDanmark-%VER%.apk >> "%OUT%" 2>&1
"%ADB%" -s %1 shell dumpsys package dk.sefblood.retrovision | findstr /c:"versionName" /c:"versionCode" >> "%OUT%"
"%ADB%" -s %1 shell am start -n dk.sefblood.retrovision/.MainActivity >nul 2>&1
goto :eof
