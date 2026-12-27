@echo off
cd /d "%~dp0\.."
echo == 1. built-in suite
java -jar Waqt.jar --test | findstr /C:"program tests"
echo == 2. web layer property tests
java -cp Waqt.jar tools.WebCheck tools\corpus.jsonl 700 hard_tests
java -cp Waqt.jar tools.WebCheck tools\corpus2.jsonl 700
pause
