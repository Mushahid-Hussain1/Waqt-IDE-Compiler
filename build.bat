@echo off
rem Rebuilds Waqt.jar from source. Needs a JDK 17+ (javac and jar on PATH).
cd /d "%~dp0"
if exist build rmdir /s /q build
mkdir build\classes
rem relative wildcard paths: works even when the folder name contains spaces
javac --release 17 -encoding UTF-8 -d build\classes src\waqt\*.java src\waqt\ui\*.java src\waqt\web\*.java src\tools\*.java
if errorlevel 1 goto fail
if exist webui-dist xcopy /e /i /q webui-dist build\classes\webui >nul
echo Main-Class: waqt.Main> build\manifest.txt
jar cfm Waqt.jar build\manifest.txt -C build\classes .
if errorlevel 1 goto fail
rmdir /s /q build
echo Built Waqt.jar
goto end
:fail
echo BUILD FAILED
:end
pause
