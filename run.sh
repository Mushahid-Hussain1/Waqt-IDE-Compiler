#!/bin/sh
# Waqt IDE (browser). Needs Java 17 or newer.
cd "$(dirname "$0")"
exec java -jar Waqt.jar --web "$@"
