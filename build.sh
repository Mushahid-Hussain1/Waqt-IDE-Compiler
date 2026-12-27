#!/bin/sh
# Rebuilds Waqt.jar from source.  Needs a JDK 17+ (javac, jar).  Node is needed only if you want to rebuild the React IDE
# (web/); the already-built IDE is kept in webui-dist/ so a JDK alone is enough.
set -e
cd "$(dirname "$0")"
if [ "$1" = "--ui" ]; then
  (cd web && npm install && npm run build)
  rm -rf webui-dist && cp -r web/dist webui-dist
fi
rm -rf build && mkdir -p build/classes
javac --release 17 -encoding UTF-8 -d build/classes $(find src -name '*.java')
[ -d webui-dist ] && cp -r webui-dist build/classes/webui
printf 'Main-Class: waqt.Main\n' > build/manifest.txt
jar cfm Waqt.jar build/manifest.txt -C build/classes .
rm -rf build
echo "Built Waqt.jar"
