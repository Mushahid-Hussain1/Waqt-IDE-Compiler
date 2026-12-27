#!/bin/sh
# Every Java-side test. Needs only Java 17+. Takes about a minute.
cd "$(dirname "$0")/.."
set -e
echo "== 1. built-in suite (103 program tests + 8 grammar checks)"
java -jar Waqt.jar --test | tail -1
echo "== 2. web layer property tests: API vs compiler, VmTrace vs VM, 16 optimizer combinations, 5 windows, recovery on/off"
java -cp Waqt.jar tools.WebCheck tools/corpus.jsonl 700 hard_tests
java -cp Waqt.jar tools.WebCheck tools/corpus2.jsonl 700
echo "== all Java tests passed"
