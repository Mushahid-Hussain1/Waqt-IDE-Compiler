@echo off
cd /d "%~dp0"
java -jar Waqt.jar %*
if errorlevel 1 pause
