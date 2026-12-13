@echo off
chcp 65001 >nul
cd /d "%~dp0\.."
if not exist test mkdir test
if exist test\DONE.txt del test\DONE.txt
call "%~dp01_build.bat"
if errorlevel 1 (echo BUILD FAILED> test\DONE.txt & exit /b 1)
call "%~dp02_test_tv.bat"
if errorlevel 2 (echo BUILD OK, TV NOT REACHABLE> test\DONE.txt & exit /b 2)
echo OK> test\DONE.txt
