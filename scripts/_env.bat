@echo off
rem Shared paths: Unity's bundled Android SDK / JDK / ADB (same as AntTubeOne)
set "UA=C:\Program Files\Unity\Hub\Editor\6000.6.9f1\Editor\Data\PlaybackEngines\AndroidPlayer"
set "SDK=%UA%\SDK"
set "ADB=%SDK%\platform-tools\adb.exe"
if not defined JAVA_HOME if exist "%UA%\OpenJDK\bin\java.exe" set "JAVA_HOME=%UA%\OpenJDK"
set TV=192.168.1.193:38903
set PK=dk.sefblood.retrovision
set VER=1.9.2
