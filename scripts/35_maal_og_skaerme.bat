@echo off
rem 2.0: foer/efter-maaling (33) og derefter design-skaermbilleder (34). Ca. 35 min.
call "%~dp033_foer_efter.bat"
call "%~dp034_design_skaerme.bat"
echo === 35 FAERDIG === > "%~dp0..\test\35_done.txt"
