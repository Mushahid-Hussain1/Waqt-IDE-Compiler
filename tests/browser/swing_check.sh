#!/bin/sh
# Starts the classic Swing IDE under a virtual display, takes a screenshot, then closes it.
JAR=${1:-../../Waqt.jar}
Xvfb :77 -screen 0 1366x768x24 >/dev/null 2>&1 &
XP=$!; sleep 1.5
DISPLAY=:77 java -jar $JAR > swing.log 2>&1 &
JP=$!; sleep 7
DISPLAY=:77 import -window root swing.png 2>/dev/null || DISPLAY=:77 xwd -root -silent 2>/dev/null | convert xwd:- swing.png 2>/dev/null
kill $JP $XP 2>/dev/null
grep -v Picked swing.log | head -5
ls -la swing.png 2>&1 | head -1
