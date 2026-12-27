# Browser tests (optional)

They drive a real Chrome with Playwright, so they need Python 3, `pip install playwright` and Chrome (or set `CHROME=/path/to/chrome`).
Start the IDE first (`java -jar Waqt.jar --web --no-browser --port 8765`), then:

    python3 browser_tests.py  http://127.0.0.1:8765/     # 120+ checks: typing, errors, linking, players, switches, themes, palette, Lab, tests tab, reload, 4 resolutions
    python3 monarch_test.py   http://127.0.0.1:8765/ 3000   # instant colouring vs Java lexer, thousands of programs
    python3 extra_tests.py    http://127.0.0.1:8765/ "java -jar ../../Waqt.jar --web --no-browser --port 8765"   # offline guarantee + backend restart recovery
    ./swing_check.sh                                       # Swing fallback under Xvfb (Linux)

Screenshots go to the folder in `SHOTS` (default: current folder).
