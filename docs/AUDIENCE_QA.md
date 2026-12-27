# Questions the audience may ask (and the true answers)

**Is this a website? Does it need internet?**
No. `Waqt.jar` starts a small Java web server that listens on `127.0.0.1` only (this computer). The page, the Monaco editor, the fonts and
the React code are all inside the jar. The browser test checks that every request goes to `127.0.0.1`.

**Where does the compiler run? What does React do?**
The compiler runs in Java (the same classes as the command line: `java -jar Waqt.jar file.waqt`). React only draws what Java returns as JSON: tokens, parser steps,
trees, code, VM steps. React never decides whether a program is valid.

**But the colours appear instantly while typing. Is that React parsing?**
That colouring is a small tokenizer in the editor (Monaco "Monarch"), used only for speed. When you press Run (or immediately, if Auto-run is on) the Java lexer's exact tokens arrive and drive
hover text, time hints and error marks. We tested both against each other on 2,324 programs (46,985 tokens compared on the 1,446 that have no lexical error; the other 878 are all flagged invalid): they classify every token the same way.

**Why a browser and not Swing?**
A browser editor (Monaco is the editor inside VS Code) gives real syntax colouring, squiggles, hover and a command palette, and makes step players, zoomable trees and
a timetable grid easy to draw. The old Swing window is still in the jar (`run_swing.bat`) as a fallback.

**Can someone else on the network open it?**
No: it is bound to 127.0.0.1. Another computer cannot connect.

**What if the browser tab is closed or the page reloads?**
The Java console window keeps running; open `http://127.0.0.1:8765/` again. Your files and settings are restored from the browser's local storage.
If the Java window is closed, the IDE shows a red banner and reconnects by itself when Java is started again.

**What changed in the compiler itself?**
Nothing in the phases' logic. We added opt-in switches (optimizer passes, working-day window, parser recovery) whose defaults match the old behaviour, a web package, and one bug fix:
a 309-digit hour with `am` made the old Lexer throw a Java exception; now it reports an error. On 40,000 programs the old and new jar produce a byte-for-byte identical dump.

**How do you know the visualisations are not lying?**
The VM step recorder (`VmTrace`) is compared with `VM.runStack` on every test program: same output, timetable, error and instruction count. The parse tree and parser steps are the parser's own objects.
The optimizer was run with all 16 combinations of its 4 passes: behaviour is identical.

**What are the limits?**
Browser: 64 KB (65,536 characters) / 1500 statements per program; a compile that takes over 20 s is stopped with a message (the page says so clearly). Command line: no limit. Players show the first 6000 parser steps / 3000 VM instructions; output is always complete.

**What does the "recovery" switch do?**
On: the parser uses panic-mode recovery, skips to a safe token and keeps going, so you see all real errors. Off: it stops at the first error.

**Why does `9-10` work but `9 10` does not?**
A time range needs a separator, `-` or `to`. The grammar rule is `TimeRange -> time RangeSep time`; with `9 10` the parser expects the separator and reports that.

**Why 08:00-18:00 for `free`?**
It is the default working day; the Settings panel has a slider to change it (the answer changes immediately).

**Is the grammar really LL(1)?**
Yes: 18 productions, 44 table cells, each holding at most one production (Grammar tab, and one of the 8 grammar checks in the Tests tab).
