@echo off
rem Read-only: why did the app stop or leave the screen? Exit reasons (ApplicationExitInfo), crash buffer,
rem screen saver / sleep settings, power state, top activity. Output test\stop_<ip>.txt. Changes nothing.
chcp 65001 >nul
call "%~dp0_env.bat"
cd /d "%~dp0\.."
for /f "tokens=1" %%D in ('call "%ADB%" devices ^| findstr /c:"192.168.1." ^| findstr /e /c:"device"') do call :one %%D
echo done > test\stop_done.txt
exit /b 0
:one
for /f "tokens=1 delims=:" %%H in ("%1") do set H=%%H
set L=test\stop_%H%.txt
echo === %DATE% %TIME% %1 === > %L%
echo --- exit-info >> %L%
"%ADB%" -s %1 shell dumpsys activity exit-info %PK% >> %L% 2>&1
echo --- crash buffer >> %L%
"%ADB%" -s %1 logcat -d -b crash >> %L% 2>&1
echo --- settings >> %L%
for %%S in (screen_off_timeout sleep_timeout screensaver_enabled screensaver_activate_on_sleep screensaver_timeout attentive_timeout) do (
  echo %%S: >> %L%
  "%ADB%" -s %1 shell settings get secure %%S >> %L% 2>&1
  "%ADB%" -s %1 shell settings get system %%S >> %L% 2>&1
)
echo --- power >> %L%
"%ADB%" -s %1 shell dumpsys power | findstr /i /c:"mWakefulness" /c:"mScreenOffTimeout" /c:"mSleepTimeout" /c:"mAttentiveTimeout" /c:"mDreams" /c:"mHoldingDisplay" /c:"SCREEN_BRIGHT" /c:"FULL_WAKE" >> %L% 2>&1
echo --- dreams >> %L%
"%ADB%" -s %1 shell dumpsys dreams | findstr /i /c:"mCurrentDream" /c:"dreaming" /c:"Dream" >> %L% 2>&1
echo --- top >> %L%
"%ADB%" -s %1 shell dumpsys activity activities | findstr /c:"mResumedActivity" /c:"topResumedActivity" >> %L% 2>&1
goto :eof
