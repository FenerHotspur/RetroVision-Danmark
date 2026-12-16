@echo off
rem Gendanner skaermtilstanden praecis som foer 4K-testen (display_size_forced = null) og laeser hvorfor 1080p er tvunget. Kun laesning + wm size reset.
chcp 65001 >nul
call "%~dp0_env.bat"
cd /d "%~dp0\.."
set LOG=%cd%\test\4k_aarsag.txt
echo === %DATE% %TIME% === > "%LOG%"
set TVIP=192.168.1.
"%ADB%" start-server >nul 2>&1
timeout /t 6 /nobreak >nul
"%ADB%" mdns services > test\tv_mdns.txt 2>&1
type test\tv_mdns.txt >> "%LOG%"
set FOUND=
set TV=
for /f "tokens=3 delims=	" %%A in ('findstr /c:"_adb-tls-connect" /c:"_adb._tcp" test\tv_mdns.txt ^| findstr /c:"%TVIP%"') do call :tryTV %%A
goto :tvdone
:tryTV
if defined TV goto :eof
"%ADB%" connect %1 > test\tv_try.txt 2>&1
type test\tv_try.txt >> "%LOG%"
findstr /c:"connected to" test\tv_try.txt >nul && set TV=%1
goto :eof
:tvdone
echo TV=%TV% >> "%LOG%"
"%ADB%" connect %TV% >> "%LOG%" 2>&1
set S="%ADB%" -s %TV%
%S% get-state >> "%LOG%" 2>&1
if errorlevel 1 (echo TV NOT REACHABLE - kablosuz hata ayiklama kapali >> "%LOG%" & echo === BITTI === >> "%LOG%" & exit /b 2)
echo --- foer gendannelse: >> "%LOG%"
%S% shell wm size >> "%LOG%"
%S% shell settings get global display_size_forced >> "%LOG%"
%S% shell wm size reset >> "%LOG%" 2>&1
timeout /t 5 /nobreak >nul
echo --- efter gendannelse (skal vaere som 4k_foer_*: Override 1920x1080, null): >> "%LOG%"
%S% shell wm size >> "%LOG%"
%S% shell wm density >> "%LOG%"
%S% shell settings get global display_size_forced >> "%LOG%"
%S% shell settings get secure display_density_forced >> "%LOG%"
echo --- hvorfor 1080p: systemegenskaber >> "%LOG%"
%S% shell getprop | findstr /i /c:"max_graphics" /c:"ui_resolution" /c:"osd" /c:"fb_size" /c:"lcd_density" /c:"panel" /c:"resolution" /c:"4k" >> "%LOG%"
%S% shell dumpsys SurfaceFlinger | findstr /i /c:"max_graphics" /c:"maxGraphics" /c:"framebuffer" /c:"resolution=" >> "%LOG%"
%S% shell dumpsys display | findstr /c:"mOverrideDisplayInfo" >> "%LOG%"
echo === BITTI === >> "%LOG%"
