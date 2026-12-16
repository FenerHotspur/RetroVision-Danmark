@echo off
rem Rollback: saetter TV-skaermen tilbage til 1920x1080 som foer 4K-testen (density roeres ikke).
call "%~dp0_env.bat"
cd /d "%~dp0\.."
"%ADB%" start-server >nul 2>&1
"%ADB%" mdns services > test\tv_mdns.txt 2>&1
for /f "tokens=3 delims=	" %%A in ('findstr /c:"_adb-tls-connect" /c:"_adb._tcp" test\tv_mdns.txt ^| findstr /c:"192.168.1."') do "%ADB%" connect %%A >nul 2>&1
for /f "tokens=1" %%D in ('call "%ADB%" devices ^| findstr /c:"192.168.1." ^| findstr /c:"device"') do ("%ADB%" -s %%D shell wm size 1920x1080 & "%ADB%" -s %%D shell wm size > test\4k_rollback.txt & goto :done)
:done
