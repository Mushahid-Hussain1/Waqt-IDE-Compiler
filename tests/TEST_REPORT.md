# Waqt - Test Report (final build, run from a clean unzip of the delivered zip)

Date: 2026-12-02. Everything below was run against the shipped `Waqt.jar` (rebuilt from source in the clean unzip: jar contents identical).

| Suite | Result |
|---|---|
| Java program tests (`tests/run_java_tests.sh`) | 103 / 103 programs passed |
| Grammar checks (LL(1): 18 productions, 8 NT, 12 T, 44 cells) | 8 / 8 passed, 0 conflicts |
| WebCheck: API vs compiler, VmTrace vs VM, 16 optimizer combos, 5 free-windows, recovery on/off | 756 programs / 34,382 checks, 0 failures; 709 programs / 32,071 checks, 0 failures |
| Differential: original jar vs new jar, full per-phase dump | 2 corpora, 20,000 programs each (~2.93 M lines each), byte-identical |
| hard_tests/examples CLI output old vs new | identical, except the fixed crash on a 309+ digit hour |
| Independent QA (separate Python oracle, 1,500 random programs, 51,000 runs) | 0 mismatches after the optimizer duplicate-pass fix (see below) |
| Browser (real Chrome, Playwright) `browser_tests.py` | 150 / 150 (incl. Editor-only toggle, manual run / Auto-run, stale marking incl. squiggles/phase bar/Analyzer, wrong-then-right input, damaged saved settings, AltGr keys, over-limit paste, many tabs, long file names, slider keys, persistence, 900-1920 px layouts) |
| Instant colouring vs Java lexer `monarch_test.py` | 2,324 programs, 46,985 tokens, 0 mismatches; 878 lexical-error programs all flagged; 0 clean programs wrongly flagged |
| Offline + backend-restart `extra_tests.py` | 7 / 7 (all requests go to 127.0.0.1; fonts/Monaco workers from jar; auto-reconnect) |
| Swing fallback under Xvfb | window opens, screenshot captured |

## Defects found by independent QA and fixed in this build
- Optimizer duplicate-expression pass could merge two different operands that printed alike (constant vs temp): key now distinguishes them.
- `clash;` on very large programs built an unbounded message: now counts all pairs, lists the first 500, adds "... and N more".
- Server: long compiles could starve other requests (separate compile pool), oversize bodies now give a clear limit answer, cross-origin requests are refused, compile cancels when the browser gives up.
- UI: damaged saved settings could blank the page (validated, plus a reset screen), stale results kept old squiggles, AltGr combinations fired Alt shortcuts, slider arrow keys also stepped the player, active tab could scroll out of view, very long file names broke the status bar.

## Known limits (honest)
- Browser limits: 64 KB source / 1500 statements; players show first 6000 parser steps, 6000 tree nodes, 3000 VM steps. CLI/Swing have no such limit and output is always complete.
- Windows rendering of Swing/Chrome and Windows firewall behaviour were not verified here (server binds loopback only).
- Browser tests need Python 3 + Playwright + Chrome; Java tests need only the JDK.
- Parser errors that cascade from a lexical error are dropped on purpose, so recovery-off with lexical errors may show 0 syntax errors.
