# Waqt demo: 6 minutes, Thursday class

Before you start: `run.bat` (or `./run.sh`). The IDE opens in the browser. Auto-run is off by default (edits compile when you press **Run** / Ctrl+Enter); click **Auto-run** in the top bar if you prefer live updates. Press **Alt+D** for presentation mode, or pick the **Projector** theme
(Settings, left bar) if the classroom screen is washed out. Press Ctrl + / Ctrl − to resize text.

| Min | Show | What to say |
|---|---|---|
| 0:00 | The default program is already compiled. Press **Alt+P** to show the 8-phase bar (all green, with times); press it again to hide it. | "Eight phases, all written in Java. The editor and views are a React front end; every number you see comes from the Java compiler." |
| 0:45 | **Tokens** tab. Click the row for `9`. | "The lexer cut the text into tokens and worked out that a bare 9 means 09:00. Click a row and the editor selects that text." |
| 1:30 | **Parser** tab: Restart, press → a few times, then Play. | "No recursion. One explicit stack, one lookahead token, and the LL(1) table (see the outlined cell). 44 cells, no conflicts." |
| 2:30 | **Tree** tab: Restart and Play. Switch to **AST**. | "The parse tree grows with each parser step. The AST keeps only what the next phases need." |
| 3:00 | In the editor, replace the `-` in `9-10:30` with a space, then press **Ctrl+Enter** (Auto-run is off by default, so nothing compiles until you Run; the views are dimmed and marked "Out of date" until then). | "Now I run it: the error appears: squiggle, red gutter dot, a card in Problems. Click the card and the cursor jumps there. Semantic, Code and VM now say why they did not run." Undo with Ctrl+Z. |
| 3:45 | **Code** tab, then leave presentation mode (Alt+D) and open **Settings → Optimizer** switches; turn them off one by one (press Ctrl+Enter after each change, or switch **Auto-run** on). | "TAC, then what the optimizer changed and why, then stack code. Turn constant folding off and watch the log change." |
| 4:30 | **VM** tab: Restart, → ×6, Play. **Timetable** tab. | "The VM runs one instruction at a time: stack, variables, the timetable being built, the answer to `free Mon`. Red outline = clash." |
| 5:15 | **Lab** → Load "Waqt: natural first draft" → Remove left recursion → Left factor. | "Our first draft was not LL(1): 2 left recursions, 3 common prefixes, 17 conflicts. The lab fixes it and shows the result is LL(1)." |
| 5:45 | **Tests** tab → Run all tests. | "103 program tests and 8 grammar checks, executed by the Java compiler right now." |

If something goes wrong: the Swing window still works (`run_swing.bat`), and `java -jar Waqt.jar examples/week.waqt` works in any terminal.
