WAQT - Timetable Language Compiler (Java + React IDE)
CSC-402 Compiler Construction, Sukkur IBA University, BS CS Semester V, Fall 2026
Group "Waqt Compilers": Totaram (Team Lead), Darpan, Mushahid Hussain

WAQT is an interactive Java compiler for a small timetable language, paired with a React, TypeScript and Monaco browser IDE. Compiler fundamentals are useful for understanding how AI and machine-learning systems turn structured input into executable behavior. WAQT makes that transformation concrete: inspect tokens, LL(1) parser decisions, syntax and semantic checks, intermediate code, optimization, generated stack instructions and virtual-machine execution in one place.

The hosted demo sends programs you run to its Java compiler service. The local run commands below keep compilation on your own machine.

KAISE CHALAYEIN (demo ke din yehi karna hai)
--------------------------------------------
1. Java 17 ya nayi version honi chahiye (terminal me:  java -version).
2. Windows:  run.bat par double-click.      Linux / Mac:  ./run.sh
   Ek console window khulegi aur browser me IDE khud khul jayegi (http://127.0.0.1:8765/).
   Console window band mat karna: wahi Java compiler chala rahi hai. Band karo = IDE band.
3. Local run ke liye internet ki zaroorat NAHI. Editor (Monaco), React, fonts - sab Waqt.jar ke andar hain.
   By default server sirf 127.0.0.1 par sunta hai: network par koi aur is IDE ko nahi dekh sakta.
4. Agar browser khud na khule: address bar me http://127.0.0.1:8765/ likh do.
   Agar 8765 busy ho to Waqt agla free port le leta hai aur console me address likh deta hai.
5. Purani Swing window chahiye (browser ke bina):  run_swing.bat / ./run_swing.sh
6. Terminal modes:
     java -jar Waqt.jar --test                 -> 103 program tests + 8 grammar checks
     java -jar Waqt.jar examples/week.waqt     -> file chalata hai, errors/output print karta hai
     java -jar Waqt.jar --web --port 9000      -> IDE doosre port par
     java -jar Waqt.jar --web --no-browser     -> browser khole bina server
     java -jar Waqt.jar --web --host 0.0.0.0   -> public/container interface par server

KYA HAI ANDAR
-------------
Compiler (Java, sirf standard library):
  Lexer -> LL(1) table-driven parser (explicit stack, panic-mode recovery) -> AST (SDD)
  -> Semantic (SR1-SR8) -> Three-address code -> Optimizer (fold, propagate, dead, duplicate)
  -> Stack code -> Virtual machine.      18 productions, 8 non-terminals, 12 terminals, 44 table cells, 0 conflicts.
IDE (React + TypeScript + Monaco, VS Code jaisa editor):
  Rang: keywords, din, waqt, subject / room / teacher alag rang me, comments (// todo, // !, // ?) alag rang me.
  Squiggles aur laal gutter dot jahan error ho; hover par message; har time ke baad 24-hour value ("9 -> 09:00").
  8 phases ki pipeline bar (har phase ka status aur time): default me chhupi hoti hai. Alt+P se dikhao / chhupao (View menu me bhi).
  RUN: default me Auto-run OFF hai. Edit karne par kuch compile nahi hota; Run button ya Ctrl+Enter dabao. Edit ke baad views dim hoke
  "Out of date" dikhte hain aur status bar amber ho jata hai. Title bar ke "Auto-run" button se on/off (on = type karte hi update).
  Views: Tokens, Parser (step player: stack, lookahead, LL(1) table ka cell), Tree (parse tree jo step ke saath
  ugta hai, AST, zoom/pan), Semantic (symbol table, SR rules), Code (TAC, optimizer ne kya badla, stack code),
  VM (instruction ba instruction: operand stack, variables, timetable, output), Timetable (hafta ka grid,
  clash laal), Grammar, SDD, Lab (koi bhi grammar: FIRST/FOLLOW, left recursion hatana, left factoring,
  ambiguity check, parse), Analyzer, Tests (103 + 8 checks, Java ke andar chalte hain).
  Cross-linking: kisi bhi view me row par click -> editor me wahi line / token; editor me cursor -> har view me wahi line.
  Compiler switches (Settings): parser error recovery on/off, optimizer ke 4 passes alag alag, "free" ka working day (default 08:00-18:00).
  Themes: Light, Dark, Projector (classroom screen ke liye). Presentation mode (Alt+D): bada text, sirf zaroori cheezein.
  Command palette (Ctrl+Shift+P): har command, har view, har example.

SHORTCUTS
---------
Ctrl+Enter  abhi compile aur run           Ctrl+Shift+P / F1   command palette
Alt+1 ... Alt+9   views badalna            Alt+D   presentation mode
Ctrl+B   side panel                        Ctrl+J  Problems panel
Ctrl+Space  suggestions                    Ctrl + / -   text bada / chhota
Parser, Tree, VM me:  <- ->  ek step, Space  play/pause

HAD (LIMITS) - sach batana behtar hai
-------------------------------------
- Browser IDE: program 64 KB (65,536 characters) tak aur 1500 statements tak. 20 second se lamba compile ruk jata hai (message ke saath). Isse bada ho to IDE saaf message deti hai.
  Command line (java -jar Waqt.jar file.waqt) par koi had nahi.
- Parser player pehle 6000 steps, tree 6000 nodes, VM player pehle 3000 instructions dikhata hai
  (output hamesha poora hota hai).
- Time 24-hour clock par hai. Bare number (9) = 24-hour; am/pm likho to 12-hour. /* */ comments lexical error hain; comment sirf //.
- Editor kuch bhi apne aap insert nahi karta (na bracket, na indent): jo type karo wahi compiler dekhta hai.

PURANE VERSION SE FARQ (poori imaandari se)
-------------------------------------------
Compiler ka core wahi hai. Fark sirf ye hain:
 1. Naya package waqt.web: chhota HTTP server (JDK ka com.sun.net.httpserver) + JSON API + VmTrace (VM ka step recorder).
 2. Optimizer, VM aur WaqtCompiler me OPT-IN options (pass on/off, working-day window, recovery on/off). Default values purane
    behaviour jaisi hain: 40,000 programs par purana aur naya jar ka poora dump byte-for-byte same hai.
 3. EK BUG FIX: Lexer me 309 ya zyada digits wala hour ("999...9am") Java exception se crash karta tha
    (Double.parseDouble infinity). Ab saaf error milta hai ("an enormous number"). hard_tests/21 isi ka test hai.
 4. Main: "--web" flag. Bina argument ke abhi bhi Swing window kholti hai.

FOLDERS
-------
Waqt.jar        chalne wala program (compiler + web server + IDE ki built files)
run.bat/.sh     IDE (browser)           run_swing.bat/.sh   Swing window
build.bat/.sh   source se jar dobara banana (sirf JDK 17+ chahiye; React dobara banane ko Node: ./build.sh --ui)
src/            poora Java source (src/waqt = compiler, src/waqt/web = server, src/waqt/ui = Swing, src/tools = test harness)
web/            React + TypeScript source (npm install; npm run build). webui-dist/ = bani hui files jo jar me jaati hain
examples/       chhote .waqt programs     hard_tests/   27 mushkil programs (309-digit hour, CRLF, BOM, 2000 clashes ...)
docs/           DEMO_RUNSHEET.md (6 minute demo), AUDIENCE_QA.md (savaal-jawab), screenshots
tests/          run_java_tests.(sh|bat), TEST_REPORT.md, browser tests (Python + Playwright, optional)
tools/          corpus.jsonl aur corpus2.jsonl: 40,000 test programs (WebCheck aur differential testing ke liye)

TESTING (jo humne chalaya - poora hisaab tests/TEST_REPORT.md me)
-----------------------------------------------------------------
- java -jar Waqt.jar --test : 103 / 103 program tests, 8 / 8 grammar checks (Java me aur browser ke Tests tab me bhi).
- Differential: 40,000 programs, purana jar vs naya jar, poora dump byte-for-byte same.
- tools.WebCheck: har program par API vs compiler, VM trace vs VM, optimizer ke 16 combinations, 5 working-day windows, recovery on/off.
- Browser (real Chrome): typing, errors, linking, players, switches, themes, palette, Lab, Tests tab, reload, offline, backend restart, 4 resolutions.
- Monarch (turant rang) vs Java lexer: har token ki classification barabar.
