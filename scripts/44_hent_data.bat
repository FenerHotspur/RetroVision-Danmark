@echo off
rem Read-only: copies /backup (no secrets), /brain, /log and audio focus history from every device to test\data_<ip>_*.txt
chcp 65001 >nul
call "%~dp0_env.bat"
cd /d "%~dp0\.."
"%ADB%" connect 192.168.1.117:5555 >nul 2>&1
timeout /t 3 /nobreak >nul
for /f "tokens=1" %%D in ('call "%ADB%" devices ^| findstr /c:"192.168.1." ^| findstr /e /c:"device"') do call :one %%D
echo done > test\data_done.txt
exit /b 0
:one
for /f "tokens=1 delims=:" %%H in ("%1") do set H=%%H
curl -s -m 20 http://%H%:8765/backup > test\data_%H%_backup.json
curl -s -m 20 http://%H%:8765/brain > test\data_%H%_brain.txt
curl -s -m 20 http://%H%:8765/log > test\data_%H%_log.txt
"%ADB%" -s %1 shell dumpsys audio > test\data_%H%_audio.txt
"%ADB%" -s %1 logcat -d -t 4000 > test\data_%H%_logcat.txt
goto :eof
