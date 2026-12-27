@echo off
cd /d "%~dp0"
echo Starting Waqt IDE... your browser will open. Keep this window open while you use it.
java -jar Waqt.jar --web %*
if errorlevel 1 pause
