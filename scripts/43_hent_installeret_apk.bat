@echo off
rem Copies the INSTALLED RetroVision APK from every connected device to test\installed_<model>.apk (read-only,
rem changes nothing) so the signing certificate can be compared with a release APK before publishing.
chcp 65001 >nul
call "%~dp0_env.bat"
cd /d "%~dp0\.."
set OUT=%cd%\test\installeret.txt
echo === %DATE% %TIME% === > "%OUT%"
"%ADB%" connect 192.168.1.117:5555 >> "%OUT%" 2>&1
timeout /t 3 /nobreak >nul
for /f "tokens=1" %%D in ('call "%ADB%" devices ^| findstr /c:"192.168.1." ^| findstr /e /c:"device"') do call :one %%D
echo === BITTI === >> "%OUT%"
exit /b 0
:one
for /f "tokens=*" %%M in ('call "%ADB%" -s %1 shell getprop ro.product.model') do set MODEL=%%M
set MODEL=%MODEL: =_%
echo --- %1 %MODEL% >> "%OUT%"
"%ADB%" -s %1 shell dumpsys package dk.sefblood.retrovision | findstr /c:"versionName" /c:"signatures" >> "%OUT%"
for /f "tokens=2 delims=:" %%P in ('call "%ADB%" -s %1 shell pm path dk.sefblood.retrovision') do "%ADB%" -s %1 pull %%P test\installed_%MODEL%.apk >> "%OUT%" 2>&1
goto :eof
