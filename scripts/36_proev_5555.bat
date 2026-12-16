@echo off
rem Proever adb paa port 5555 (klassisk) og viser hvilke enheder der er forbundet.
call "%~dp0_env.bat"
cd /d "%~dp0\.."
"%ADB%" connect 192.168.1.117:5555 > test\try5555.txt 2>&1
timeout /t 8 /nobreak >nul
"%ADB%" devices -l >> test\try5555.txt 2>&1
