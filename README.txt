WAQT — Timetable Language Compiler
An interactive compiler construction project built with Java, React, TypeScript, and Monaco Editor.

WAQT is a small timetable programming language and compiler developed for CSC-402 — Compiler Construction at Sukkur IBA University. It combines a complete Java compiler with a browser-based IDE where users can inspect every stage of compilation—from lexical analysis to virtual-machine execution.

The project is designed to make compiler concepts visible, interactive, and easy to demonstrate in a classroom or presentation.
Why WAQT?
Compilers transform structured source code into executable behavior. WAQT makes this transformation concrete by exposing the complete pipeline:
Source Program → Lexer → LL(1) Parser → AST → Semantic Analysis
              → Three-Address Code → Optimization → Stack Code → Virtual Machine
This same step-by-step thinking is also valuable for understanding how larger software systems, AI tools, and machine-learning pipelines transform structured input into results.
Highlights
- A complete timetable-specific programming language
- Java compiler using only the standard library
- Table-driven LL(1) parser with explicit stack management
- Panic-mode syntax error recovery
- Abstract Syntax Tree and parse-tree visualization
- Semantic validation with documented SR1–SR8 rules
- Three-address code generation
- Configurable optimizer with four optimization passes
- Stack-based instruction generation
- Step-by-step virtual-machine execution and tracing
- Interactive React + TypeScript IDE powered by Monaco Editor
- Timetable grid with clash highlighting
- Grammar laboratory for FIRST/FOLLOW, left recursion, left factoring, ambiguity, and parsing
- Built-in tests, examples, compiler analyzer, and presentation mode
- Works offline when launched locally
Compiler Pipeline
Phase	What it shows
Lexer	Tokens, keywords, days, times, subjects, rooms, teachers, and comments
Parser	LL(1) stack, lookahead token, grammar production, and table cell
Tree	Parse tree and generated abstract syntax tree
Semantic	Symbol table and semantic rules SR1–SR8
Code	Three-address code, optimization changes, and stack code
VM	Instructions, operand stack, variables, timetable state, and output
Timetable	Weekly schedule grid and detected clashes
Grammar	FIRST/FOLLOW, recursion removal, left factoring, ambiguity checks, and parsing
Browser IDE
The browser IDE provides a VS Code-style editing experience with:
- Syntax highlighting for language elements and comment types
- Error squiggles, gutter indicators, and hover messages
- 24-hour time previews, such as 9 → 09:00
- Eight-phase compilation pipeline with status and timing information
- Cross-linking between source lines and compiler views
- Auto-run toggle, manual Run button, and Ctrl+Enter
- Parser, tree, and VM step players
- Light, Dark, and Projector themes
- Presentation mode for classroom demonstrations
- Command palette for commands, views, and examples
Auto-run is disabled by default. After editing, press Run or use Ctrl+Enter to compile the current program.
Quick Start
Requirements
- Java 17 or newer
- Node.js is only required when rebuilding the React interface from source
Launch the browser IDE
On Windows:
run.bat
On Linux or macOS:
./run.sh
The IDE opens at:
http://127.0.0.1:8765/
Keep the console window open while using the IDE. It runs the Java compiler service. If port 8765 is unavailable, WAQT automatically selects another free port and prints the address in the console.

If the browser does not open automatically, copy the printed address into a browser manually.
Run the classic Swing interface
run_swing.bat
./run_swing.sh
Use the command line
Run the complete test suite:
java -jar Waqt.jar --test
Compile and execute a timetable program:
java -jar Waqt.jar examples/week.waqt
Start the web IDE on another port:
java -jar Waqt.jar --web --port 9000
Start the server without opening a browser:
java -jar Waqt.jar --web --no-browser
For a container or public network interface:
java -jar Waqt.jar --web --host 0.0.0.0
Keyboard Shortcuts
Shortcut	Action
Ctrl+Enter	Compile and run
Ctrl+Shift+P / F1	Open command palette
Alt+1 … Alt+9	Switch views
Alt+P	Show or hide the pipeline
Alt+D	Toggle presentation mode
Ctrl+B	Toggle side panel
Ctrl+J	Open Problems panel
Ctrl+Space	Show suggestions
Ctrl + / -	Increase or decrease editor text size
← / →	Move one step in Parser, Tree, or VM players
Space	Play or pause a step player
Language and Runtime Notes
- Time values use a 24-hour clock by default.
- A bare number such as 9 represents a 24-hour time.
- am and pm values use 12-hour interpretation.
- Only // comments are supported. /* ... */ produces a lexical error.
- The free setting supports a configurable working-day window, defaulting to 08:00–18:00.
- The editor does not automatically insert brackets or indentation; the compiler receives exactly what is typed.
Browser Limits
The browser interface intentionally applies safe limits:
- Program size: 65,536 characters
- Statements: 1,500
- Compilation time: 20 seconds
- Parser player: first 6,000 steps
- Tree viewer: first 6,000 nodes
- VM player: first 3,000 instructions
Program output remains complete. The command-line mode does not apply the browser's program-size and statement limits.
Testing and Verification
The project includes:
- 103 / 103 program tests
- 8 / 8 grammar checks
- Differential testing of 40,000 programs against the previous compiler version
- Optimizer testing across all 16 pass combinations
- Testing across multiple working-day windows and recovery settings
- API, compiler, and VM-trace consistency checks
- Browser testing for editing, errors, linking, players, themes, reloads, offline mode, backend restart, and multiple resolutions
- Token-classification comparison between Monarch syntax highlighting and the Java lexer
See [TEST_REPORT.md](tests/TEST_REPORT.md) for the complete test report.
Project Structure
Waqt.jar                 Runnable compiler and bundled browser IDE
run.bat / run.sh         Launch the browser IDE
run_swing.bat / .sh      Launch the Swing interface
build.bat / build.sh     Rebuild the Java application
src/                     Java compiler, web server, UI, and test harness
src/waqt/                Compiler implementation
src/waqt/web/            HTTP server, JSON API, and VM tracing
src/waqt/ui/             Swing interface
web/                     React + TypeScript + Monaco source
webui-dist/              Compiled browser assets bundled into the JAR
examples/                Example WAQT programs
hard_tests/              Edge-case and stress-test programs
docs/                    Demo runsheet, audience Q&A, and screenshots
tests/                   Test scripts and test report
tools/                   Generated test corpora and differential tools
Version Notes
The compiler core remains compatible with the earlier version. The current release adds:
1. waqt.web: a lightweight JDK HTTP server, JSON API, and VmTrace recorder.
2. Opt-in settings for optimizer passes, working-day hours, and parser recovery.
3. A lexer fix for extremely large hour values, which now return a clear diagnostic instead of a Java exception.
4. The --web command-line mode. Running the JAR without arguments still opens the Swing interface.
The new and previous JARs produced byte-for-byte identical dumps for the 40,000-program differential corpus, apart from the documented bug fix and opt-in capabilities.
Team
Waqt Compilers
Developed for CSC-402 — Compiler Construction, Sukkur IBA University, BS Computer Science, Semester V, Fall 2026.
License
This project was created as an academic compiler-construction project. Add a license file here if you plan to distribute or reuse the code publicly.
