@echo off
rem Reconnects to the TV and saves RetroVision's player log + a screenshot. Changes nothing on the TV.
chcp 65001 >nul
call "%~dp0_env.bat"
cd /d "%~dp0\.."
set S="%ADB%" -s %TV%
echo === %DATE% %TIME% === > test\tv_log2.txt
"%ADB%" connect %TV% >> test\tv_log2.txt 2>&1
%S% get-state >> test\tv_log2.txt 2>&1
%S% logcat -d -v time -s RVTV:* > test\tv_rvtv.txt 2>&1
%S% logcat -d -v time | findstr /i "MediaCodec CCodec ACodec NuPlayer hevc Codec2 omx" > test\tv_codec.txt 2>&1
%S% shell dumpsys media.player > test\tv_mediaplayer.txt 2>&1
%S% exec-out screencap -p > test\tv_now.png
echo === BITTI === >> test\tv_log2.txt
