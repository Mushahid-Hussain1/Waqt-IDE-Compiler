# Waqt hard-test pack

Run one file:  `java -jar ../Waqt.jar 01_name.waqt`   (all of them: `for f in *.waqt; do echo $f; java -jar ../Waqt.jar $f | head -3; done`)
`tests/run_java_tests.sh` also pushes every file here through the full API/optimizer/window checks.

## What was run (all against the shipped Waqt.jar)

| Test | Size | Result |
|---|---|---|
| Built-in `--test` suite | 103 programs + 8 grammar checks | all pass |
| Hand-written adversarial cases (`Adv.java`) | 113 cases across lexer / parser / semantic / VM | no wrong answers, 1 crash found |
| Differential fuzz vs independent oracle (`FuzzDiff.java`) | 140,000 valid programs, ~1,000,000 statements (random case, order, time format, quoting, free/clash) | 0 mismatches on timetable, `free` output, clash count, ordering |
| Executor agreement | TAC vs optimized TAC vs stack VM, every accepted program | 0 disagreements |
| Mutation + token-soup fuzz (`Mut.java`) | 450,000 inputs | 0 crashes, 0 nondeterminism, 0 bad line/column, 0 failures without a message |
| Independent accept/reject checker (`Verdict.java`) | 200,000 inputs | 0 mismatches (no wrong accept, no wrong reject) |
| Stress (`Stress.java`) | 1 MB names, 200k semicolons, 100k attrs, 20k statements | no hang, no crash (except findings below) |
| Recovery experiment (`Rec.java`, `Rec2.java`) | 24,000 programs with injected faults | see findings 3 and 4 |

## Findings (ordered by how likely they are to bite)

| # | File | Problem | Severity |
|---|---|---|---|
| 1 | 21_CRASH_309_digit_hour_FINDING | **FIXED in this build.** An hour of 309+ digits followed by am/pm used to throw `NumberFormatException` (`Double.parseDouble` gave Infinity, `new BigDecimal("Infinity")` threw). The lexer now reports it as a normal lexical error ("an enormous number"). | medium (easy to trigger on purpose) |
| 2 | 22_SLOW_clash_2000_FINDING | `clash;` is quadratic and formats every overlapping pair before truncating to 500. 1000 overlapping classes: 1.3 s, 2000: 4-5 s, 4000+: out of memory on a 1 GB heap. Realistic timetables (under 200 classes) take under 0.2 s. | low for a demo |
| 3 | 18_swallowed_error_FINDING | After a stray `;;`, a real syntax error in the next statement is hidden if it occurs within 6 tokens (quietUntil = pos+6 is not reset by the erroring `;`). Never accepts a bad program, but the user sees one error instead of two. Overall, with two faults in different statements, both are reported in 95% of cases. | low |
| 4 | 19_stray_free_two_msgs_FINDING | A stray `free` or `clash` in the middle of a statement always produces 2 messages (the second is a knock-on). | low |
| 5 | 16_urdu_unquoted / 17_room_101A | Unquoted non-ASCII names give one lexical error per character (5 for one Urdu word) and no hint to use quotes. `room 101A` and subject `3D` report "not a time" without suggesting quotes. Quoted versions work. | UX |
| 6 | 27_room_named_dash_FINDING | A room or teacher literally named `"-"` collides with the internal "no room" marker, so "same room" is not reported. | very low |

## Design behaviours that look like bugs but are intentional (know these before the demo)

- `room 101` is a syntax error (digits are a time token); write `room "101"`.
- A bare number is a 24-hour time: `2-3` is 02:00-03:00.
- Back-to-back classes are not a clash.
- `clash;` only looks at classes added before it; the clash warning (SR6) looks at the whole program (see 20_clash_statement_vs_warning).
- `free` uses the 08:00-18:00 window; classes outside it are allowed.
- A quoted name ends at the closing quote or at a line feed; a lone carriage return (old Mac line ending) inside quotes belongs to the name. Windows (CRLF) and Unix (LF) files behave identically.
