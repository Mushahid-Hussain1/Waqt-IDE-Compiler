package waqt.web;

import waqt.*;
import java.util.*;

/** Turns the compiler's data structures into JSON-ready maps. Nothing here changes what the compiler does. */
public final class Api {
    private Api() {}

    public static final int MAX_SOURCE = 64 * 1024, MAX_STATEMENTS = 1500, MAX_STEPS = 6000, MAX_TREE_NODES = 6000, MAX_VM_STEPS = 3000;

    private static List<Object> list() { return new ArrayList<>(); }

    /* ---------------- compile ---------------- */
    public static Map<String, Object> compile(String src, WaqtCompiler.Options opts) {
        if (src == null) src = "";
        if (src.length() > MAX_SOURCE)
            return limit("The program is larger than " + (MAX_SOURCE / 1024) + " KB. The browser IDE accepts up to that size (the command-line version has no limit).");
        Lexer.Result pre = Lexer.lex(src); int semis = 0;
        for (Tok t : pre.tokens) if (t.kind.equals(";")) semis++;
        if (semis > MAX_STATEMENTS)
            return limit("The program has " + semis + " statements. The browser IDE accepts up to " + MAX_STATEMENTS + " (the command-line version has no limit).");
        WaqtCompiler.Result r = WaqtCompiler.compile(src, true, opts);
        return fromResult(r, opts);
    }

    private static Map<String, Object> limit(String msg) {
        return Json.obj("limit", msg, "ok", false, "problems", list(), "warnings", list());
    }

    public static Map<String, Object> fromResult(WaqtCompiler.Result r, WaqtCompiler.Options opts) {
        Map<String, Object> o = new LinkedHashMap<>();
        o.put("ok", r.ok); o.put("failedAt", r.failedAt);
        o.put("phases", new LinkedHashMap<>(r.phases)); o.put("timings", new LinkedHashMap<>(r.timings));
        List<Object> pr = list(); for (Problem p : r.problems) pr.add(problem(p)); o.put("problems", pr);
        List<Object> wr = list(); for (Semantic.Warning w : r.warnings) wr.add(Json.obj("phase", "semantic", "line", w.line, "msg", w.msg)); o.put("warnings", wr);

        // tokens
        IdentityHashMap<Tok, Integer> ti = new IdentityHashMap<>();
        List<Object> toks = list(); int i = 0;
        for (Tok t : r.lex.tokens) { ti.put(t, i); toks.add(token(t, i++)); }
        o.put("tokens", toks);
        List<Object> cm = list(); for (int[] c : r.lex.comments) cm.add(new int[]{c[0], c[1], c[2]}); o.put("comments", cm);

        // parser
        Map<String, Object> parse = new LinkedHashMap<>();
        parse.put("accepted", r.parse.accepted);
        List<Object> steps = list(); int n = 0;
        for (LL1.Step s : r.parse.steps) {
            if (n++ >= MAX_STEPS) break;
            Map<String, Object> a = new LinkedHashMap<>(); a.put("t", s.act.t);
            if (s.act.tok != null) a.put("tok", ti.getOrDefault(s.act.tok, -1));
            if (s.act.t.equals("expand")) a.put("prod", s.act.prod);
            if (s.act.t.equals("skip")) a.put("count", s.act.count);
            if (s.act.msg != null) a.put("msg", s.act.msg);
            steps.add(Json.obj("n", s.n, "pos", s.pos, "stack", s.stack, "la", s.la, "act", a));
        }
        parse.put("steps", steps); parse.put("stepsTotal", r.parse.steps.size()); parse.put("stepsTruncated", r.parse.steps.size() > MAX_STEPS);
        int nodes = countNodes(r.parse.root);
        parse.put("nodes", nodes);
        parse.put("root", nodes <= MAX_TREE_NODES ? node(r.parse.root, ti) : null);
        o.put("parse", parse);

        // ast
        if (r.astTree != null) o.put("ast", tnode(r.astTree)); else o.put("ast", null);

        // semantic
        IdentityHashMap<Semantic.Slot, Boolean> dummy = new IdentityHashMap<>();
        if (r.sem != null) {
            List<Object> slots = list();
            for (Semantic.Slot s : r.sem.slots) slots.add(Json.obj("id", s.id, "subject", s.subject, "day", s.day, "dayName", s.dayName, "start", s.start, "end", s.end, "room", s.room, "teacher", s.teacher, "written", s.written, "duplicateOf", s.duplicateOf, "line", s.line,
                "startTok", ti.getOrDefault(s.startTok, -1), "endTok", ti.getOrDefault(s.endTok, -1)));
            List<Object> subs = list();
            for (Semantic.SubjectRow s : r.sem.subjects) subs.add(Json.obj("name", s.name, "classes", s.classes, "minutes", s.minutes, "line", s.line, "days", s.days, "rooms", s.rooms, "teachers", s.teachers));
            List<Object> cl = list(); int c = 0;
            for (Semantic.ClashPair p : r.sem.clashes) { if (c++ >= 500) break; cl.add(Json.obj("a", p.a.id, "b", p.b.id, "sameRoom", p.sameRoom, "sameTeacher", p.sameTeacher)); }
            o.put("sem", Json.obj("slots", slots, "subjects", subs, "clashes", cl, "clashTotal", r.sem.clashes.size()));
        } else o.put("sem", null);

        // code
        if (r.tac != null) o.put("tac", instrs(r.tac)); else o.put("tac", null);
        if (r.opt != null) {
            List<Object> log = list(); for (Optimizer.Log l : r.opt.log) log.add(Json.obj("kind", l.kind, "text", l.text, "line", l.line));
            o.put("opt", Json.obj("code", instrs(r.opt.code), "log", log, "before", r.opt.before, "after", r.opt.after));
        } else o.put("opt", null);
        if (r.stack != null) {
            List<Object> st = list(); for (StackCode.Ins s : r.stack) st.add(Json.obj("op", s.op, "arg", s.arg == null ? "" : s.arg, "text", s.text(), "line", s.line));
            o.put("stack", st);
        } else o.put("stack", null);

        // run
        if (r.run != null) {
            List<Object> out = list(); for (VM.Out x : r.run.output) out.add(Json.obj("kind", x.kind, "text", x.text, "line", x.line));
            Map<String, Integer> lineOf = new HashMap<>();
            if (r.sem != null) for (Semantic.Slot s : r.sem.slots) if (s.duplicateOf == null) lineOf.putIfAbsent(rowKey(s.subject, s.day, s.start, s.end, s.room, s.teacher), s.line);
            List<Object> rows = list();
            for (VM.Row w : r.run.timetable) rows.add(Json.obj("subject", w.subject, "day", w.day, "dayName", Lang.DAY_NAMES[w.day], "start", w.start, "end", w.end, "room", w.room, "teacher", w.teacher, "text", VM.rowText(w),
                "line", lineOf.getOrDefault(rowKey(w.subject, w.day, w.start, w.end, w.room, w.teacher), 0)));
            o.put("run", Json.obj("output", out, "steps", r.run.steps, "vars", new LinkedHashMap<>(r.run.vars), "timetable", rows, "error", r.run.error, "errorLine", r.run.errorLine));
            VmTrace.Result vt = VmTrace.run(r.stack, opts == null ? VM.WIN_START : opts.winStart, opts == null ? VM.WIN_END : opts.winEnd, MAX_VM_STEPS);
            o.put("vm", Json.obj("steps", vt.steps, "truncated", vt.truncated, "total", vt.stepCount));
        } else { o.put("run", null); o.put("vm", null); }

        o.put("analyzer", analyzer(r));
        return o;
    }

    private static String rowKey(String s, int d, int a, int b, String r, String t) { return s.toLowerCase(Locale.ROOT) + "|" + d + "|" + a + "|" + b + "|" + r.toLowerCase(Locale.ROOT) + "|" + t.toLowerCase(Locale.ROOT); }

    private static Map<String, Object> problem(Problem p) {
        return Json.obj("phase", p.phase, "line", p.line, "col", p.col, "len", p.len, "start", p.start, "msg", p.msg, "expected", p.expected);
    }

    private static Map<String, Object> token(Tok t, int i) {
        Map<String, Object> m = Json.obj("i", i, "kind", t.kind, "lexeme", t.lexeme, "cat", t.cat, "line", t.line, "col", t.col, "start", t.start, "end", t.end);
        if (t.time != null) m.put("time", Json.obj("h", t.time.h, "m", t.time.m, "ap", t.time.ap, "minutes", t.time.minutes, "bad", t.time.bad));
        if (t.day != null) m.put("day", Json.obj("idx", t.day.idx, "name", t.day.name));
        if (t.strValue != null) m.put("str", t.strValue);
        return m;
    }

    private static List<Object> instrs(List<Tac.Instr> code) {
        List<Object> out = list();
        for (Tac.Instr i : code) out.add(Json.obj("k", i.k, "text", Tac.text(i), "line", i.line));
        return out;
    }

    private static int countNodes(LL1.Node root) {
        int c = 0; Deque<LL1.Node> st = new ArrayDeque<>(); st.push(root);
        while (!st.isEmpty()) { LL1.Node n = st.pop(); c++; for (LL1.Node k : n.children) st.push(k); }
        return c;
    }

    private static Map<String, Object> node(LL1.Node n, IdentityHashMap<Tok, Integer> ti) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", n.id); m.put("sym", n.sym);
        if (n.isTerm) m.put("term", true); if (n.isEps) m.put("eps", true); if (n.isEnd) m.put("end", true); if (n.err) m.put("err", true);
        if (n.prod != null) m.put("prod", n.prod);
        if (n.step > 0) m.put("step", n.step);
        if (n.tok != null) m.put("tok", ti.getOrDefault(n.tok, -1));
        if (n.skipped != null && !n.skipped.isEmpty()) { List<Object> sk = list(); for (Tok t : n.skipped) sk.add(ti.getOrDefault(t, -1)); m.put("skipped", sk); }
        if (!n.children.isEmpty()) { List<Object> ch = list(); for (LL1.Node c : n.children) ch.add(node(c, ti)); m.put("ch", ch); }
        return m;
    }

    private static Map<String, Object> tnode(Ast.TNode n) {
        Map<String, Object> m = Json.obj("label", n.label, "sub", n.sub);
        if (!n.children.isEmpty()) { List<Object> ch = list(); for (Ast.TNode c : n.children) ch.add(tnode(c)); m.put("ch", ch); }
        return m;
    }

    private static Map<String, Object> analyzer(WaqtCompiler.Result r) {
        Map<String, Object> a = new LinkedHashMap<>();
        String[] lines = r.source.split("\n", -1); int code = 0, comments = 0;
        for (String l : lines) { String t = l.trim(); if (t.isEmpty()) continue; if (t.startsWith("//")) comments++; else code++; }
        Set<String> ids = new HashSet<>(); int toks = 0;
        for (Tok t : r.lex.tokens) if (!t.kind.equals("$")) { toks++; if (t.kind.equals("id")) ids.add(t.lexeme); }
        int maxStack = 0; for (LL1.Step s : r.parse.steps) maxStack = Math.max(maxStack, s.stack.size());
        int[] cd = new int[2]; depth(r.parse.root, cd);
        a.put("codeLines", code); a.put("commentLines", comments); a.put("tokens", toks); a.put("names", ids.size()); a.put("parserSteps", r.parse.steps.size());
        a.put("maxStack", maxStack); a.put("treeNodes", cd[0]); a.put("treeDepth", cd[1]);
        if (r.ast != null) {
            Map<String, Integer> c = new LinkedHashMap<>(); for (String k : new String[]{"Slot", "Free", "Clash", "Subject", "Day", "Time", "Room", "Teacher"}) c.put(k, 0);
            for (Ast.Stmt s : r.ast.items) { c.merge(s.k, 1, Integer::sum); if (s.k.equals("Slot")) for (Ast.Attr x : s.attrs) c.merge(Character.toUpperCase(x.kind.charAt(0)) + x.kind.substring(1), 1, Integer::sum); }
            a.put("astCounts", new LinkedHashMap<>(c));
        }
        return a;
    }
    private static void depth(LL1.Node root, int[] out) {   // iterative: deep right-recursive lists must not overflow the stack
        Deque<Object[]> st = new ArrayDeque<>(); st.push(new Object[]{root, 1});
        while (!st.isEmpty()) { Object[] e = st.pop(); LL1.Node n = (LL1.Node) e[0]; int d = (Integer) e[1]; out[0]++; out[1] = Math.max(out[1], d); for (LL1.Node c : n.children) st.push(new Object[]{c, d + 1}); }
    }

    /* ---------------- meta, examples, tests ---------------- */
    public static Map<String, Object> meta() {
        Grammar.Model m = WaqtCompiler.model();
        List<Object> days = list(); for (Map.Entry<String, Integer> e : Lang.DAYS.entrySet()) days.add(Json.obj("word", e.getKey(), "idx", e.getValue(), "name", Lang.DAY_NAMES[e.getValue()]));
        List<Object> sdd = list(); for (Map.Entry<Integer, String> e : Lang.SDD.entrySet()) sdd.add(Json.obj("prod", e.getKey(), "rule", e.getValue()));
        List<Object> sem = list(); for (String[] s : Lang.SEM_RULES) sem.add(Json.obj("id", s[0], "text", s[1]));
        return Json.obj("name", "Waqt", "version", "2.0 (React IDE)", "keywords", Lang.KEYWORDS, "dayNames", Lang.DAY_NAMES, "days", days, "sdd", sdd, "sddNote", Lang.SDD_NOTE, "semRules", sem,
            "winStart", VM.WIN_START, "winEnd", VM.WIN_END, "grammarText", GrammarData.GRAMMAR_TEXT, "draftText", GrammarData.DRAFT_TEXT, "grammar", grammar(m),
            "phases", new String[]{"lexer", "parser", "ast", "semantic", "tac", "optimizer", "codegen", "run"});
    }

    public static Map<String, Object> examples() {
        List<Object> ex = list();
        for (Example e : Tests.examples()) ex.add(Json.obj("id", e.id, "group", e.group, "title", e.title, "desc", e.desc, "code", e.code, "err", e.err, "tags", e.tags, "out", e.out, "slots", e.slots));
        return Json.obj("examples", ex);
    }

    public static Map<String, Object> tests() {
        long t0 = System.nanoTime();
        List<Object> checks = list(); int cpass = 0;
        for (Tests.Check c : Tests.grammarChecks()) { checks.add(Json.obj("name", c.name, "status", c.status, "detail", c.detail)); if (c.status.equals("pass")) cpass++; }
        List<Object> rows = list(); int pass = 0;
        for (Tests.Row r : Tests.runAll()) { rows.add(Json.obj("name", r.name, "group", r.group, "status", r.status, "detail", r.detail, "src", r.src, "ms", r.ms)); if (r.status.equals("pass")) pass++; }
        return Json.obj("checks", checks, "checksPass", cpass, "rows", rows, "pass", pass, "total", rows.size(), "ms", (System.nanoTime() - t0) / 1e6);
    }

    /* ---------------- grammar lab ---------------- */
    public static Map<String, Object> grammar(Grammar.Model m) {
        Map<String, Object> g = new LinkedHashMap<>();
        g.put("empty", m.empty);
        List<Object> errs = list(); for (Grammar.GErr e : m.errors) errs.add(Json.obj("line", e.line, "msg", e.msg)); g.put("errors", errs);
        if (m.empty) return g;
        List<Object> prods = list();
        for (Grammar.Prod p : m.prods) prods.add(Json.obj("id", p.id, "lhs", p.lhs, "rhs", p.rhs, "text", p.text(), "family", p.family, "line", p.line, "director", p.director, "nullable", p.nullable));
        g.put("prods", prods); g.put("nts", m.nts); g.put("terms", m.terms); g.put("termsAll", m.termsAll); g.put("start", m.start);
        g.put("nullable", new ArrayList<>(m.nullable));
        Map<String, Object> first = new LinkedHashMap<>(), follow = new LinkedHashMap<>();
        for (String nt : m.nts) { first.put(nt, new ArrayList<>(m.first.get(nt))); follow.put(nt, new ArrayList<>(m.follow.get(nt))); }
        g.put("first", first); g.put("follow", follow);
        Map<String, Object> table = new LinkedHashMap<>();
        for (String nt : m.nts) { Map<String, Object> row = new LinkedHashMap<>(); for (Map.Entry<String, List<Integer>> e : m.table.get(nt).entrySet()) row.put(e.getKey(), e.getValue()); table.put(nt, row); }
        g.put("table", table);
        List<Object> cf = list(); for (Grammar.Conflict c : m.conflicts) cf.add(Json.obj("nt", c.nt, "term", c.term, "prods", c.prods)); g.put("conflicts", cf);
        List<Object> lr = list(); for (Grammar.LeftRec l : m.leftRec) lr.add(Json.obj("nt", l.nt, "cycle", l.cycle, "immediate", l.immediate)); g.put("leftRec", lr);
        List<Object> pf = list(); for (Grammar.PrefixIssue x : m.prefixIssues) pf.add(Json.obj("nt", x.nt, "symbol", x.symbol, "prods", x.prods)); g.put("prefixIssues", pf);
        g.put("isLL1", m.isLL1); g.put("cells", m.cells);
        return g;
    }

    public static Map<String, Object> grammarAnalyze(String text, String start) {
        Grammar.Model m = Grammar.build(text, start == null || start.isBlank() ? null : start.trim());
        return grammar(m);
    }

    public static Map<String, Object> grammarTransform(String text, String start, boolean leftRec) {
        String st = start == null || start.isBlank() ? null : start.trim();
        Grammar.Model m = Grammar.build(text, st);
        if (m.empty) return Json.obj("error", "The grammar cannot be read", "grammar", grammar(m));
        Grammar.Transform t = leftRec ? Grammar.removeLeftRecursion(m) : Grammar.leftFactor(m);
        Grammar.Model after = Grammar.build(t.text, m.start);
        return Json.obj("text", t.text, "log", t.log, "after", grammar(after));
    }

    public static Map<String, Object> grammarAmbiguity(String text, String start, int maxLen) {
        Grammar.Model m = Grammar.build(text, start == null || start.isBlank() ? null : start.trim());
        if (m.empty) return Json.obj("error", "The grammar cannot be read", "grammar", grammar(m));
        long t0 = System.nanoTime();
        Grammar.Ambiguity a = Grammar.ambiguityCheck(m, Math.max(2, Math.min(maxLen, 12)), 120000, 60);
        Map<String, Object> o = Json.obj("strings", a.strings, "count", a.count, "maxLen", a.maxLen, "truncated", a.truncated, "ms", (System.nanoTime() - t0) / 1e6);
        if (a.witness != null) o.put("witness", Json.obj("text", a.witness.text, "trees", a.witness.trees, "derivations", a.witness.derivations));
        return o;
    }

    /** parse a list of terminals with any grammar (no recovery), exactly like the Lab tab of the Swing version */
    public static Map<String, Object> grammarParse(String text, String start, String input) {
        Grammar.Model m = Grammar.build(text, start == null || start.isBlank() ? null : start.trim());
        if (m.empty) return Json.obj("error", "The grammar cannot be read", "grammar", grammar(m));
        if (!m.leftRec.isEmpty()) {
            List<String> nts = new ArrayList<>(); for (Grammar.LeftRec x : m.leftRec) nts.add(x.nt);
            return Json.obj("leftRecursive", nts);
        }
        List<Tok> toks = new ArrayList<>(); int col = 1;
        for (String w : input.trim().split("\\s+")) { if (w.isEmpty()) continue; Tok t = new Tok(); t.kind = w; t.lexeme = w; t.line = 1; t.col = col++; toks.add(t); }
        Tok end = new Tok(); end.kind = "$"; end.lexeme = ""; end.line = 1; end.col = col; toks.add(end);
        List<String> bad = new ArrayList<>(); for (Tok t : toks) if (!t.kind.equals("$") && !m.terms.contains(t.kind)) bad.add(t.kind);
        LL1.Opts o = new LL1.Opts(); o.recover = false; o.describe = t -> t.kind.equals("$") ? "end of input" : "'" + t.kind + "'";
        LL1.Result res = LL1.parse(m, toks, o);
        IdentityHashMap<Tok, Integer> ti = new IdentityHashMap<>(); for (int i = 0; i < toks.size(); i++) ti.put(toks.get(i), i);
        List<Object> steps = list(); int n = 0;
        for (LL1.Step s : res.steps) {
            if (n++ >= 400) break;
            String act = s.act.t.equals("expand") ? m.prods.get(s.act.prod - 1).text() : s.act.t.equals("match") ? "match " + s.la : s.act.t.equals("accept") ? "accept" : s.act.t.equals("error") ? "error: " + s.act.msg : s.act.t;
            steps.add(Json.obj("n", s.n, "stack", s.stack, "la", s.la, "action", act));
        }
        List<Object> errs = list(); for (Problem p : res.errors) errs.add(p.msg);
        int nodes = countNodes(res.root);
        return Json.obj("accepted", res.accepted && res.errors.isEmpty(), "errors", errs, "unknown", bad, "terms", m.terms, "steps", steps, "stepsTotal", res.steps.size(), "root", nodes <= MAX_TREE_NODES ? node(res.root, ti) : null);
    }
}
