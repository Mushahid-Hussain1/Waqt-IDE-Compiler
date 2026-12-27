#!/bin/sh
# Classic Swing window (no browser needed)
cd "$(dirname "$0")"
exec java -jar Waqt.jar "$@"
