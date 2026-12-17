@echo off
rem Read-only: which Android devices adb sees now (after a pause the Chromecast wireless-debugging port can change).
call "%~dp0_env.bat"
cd /d "%~dp0\.."
"%ADB%" devices -l > test\adb_status.txt 2>&1
"%ADB%" mdns services >> test\adb_status.txt 2>&1
echo done >> test\adb_status.txt
