package waqt;

import java.util.*;

/** Library programs, the test suite and the grammar property checks (shown in the Tests tab and run by the command line). */
public final class Tests {
    private Tests() {}

    public static List<Example> examples() { return TestData.EXAMPLES; }
    /** the library programs come first (they are already part of the generated list), then the other tests */
    public static List<TestCase> tests() { return TestData.TESTS; }

    public static final class Row { public String name, group, status, detail, src; public double ms; }
    public static final class Check { public String name, status, detail; }

    private static String json(String[] a) { StringBuilder sb = new StringBuilder("["); for (int i = 0; i < a.length; i++) { if (i > 0) sb.append(','); sb.append(Tac.q(a[i])); } return sb.append(']').toString(); }
    private static String json(List<String> a) { return json(a.toArray(new String[0])); }

    public static Row runOne(TestCase t) {
        long t0 = System.nanoTime();
        Row row = new Row(); row.name = t.name; row.group = t.group; row.src = t.src; row.status = "pass"; row.detail = "";
        try {
            WaqtCompiler.Result res = WaqtCompiler.compile(t.src);
            String phase = res.ok ? "ok" : (!res.problems.isEmpty() ? res.problems.get(0).phase : "?");
            if (t.expect.equals("ok")) {
                if (!res.ok) { row.status = "FAIL"; row.detail = "expected success, got " + phase + ": " + res.problems.get(0).msg; }
                else {
                    List<String> got = new ArrayList<>(); for (VM.Out o : res.run.output) got.add(o.text);
                    if (!json(got).equals(json(t.out))) { row.status = "FAIL"; row.detail = "output differs: expected " + json(t.out) + " got " + json(got); }
                    else if (t.slots >= 0 && res.run.timetable.size() != t.slots) { row.status = "FAIL"; row.detail = "expected " + t.slots + " class(es) in the timetable, got " + res.run.timetable.size(); }
                    else {
                        VM.RunResult a = VM.runTAC(res.tac), b = VM.runTAC(res.opt.code);
                        boolean same = VM.sig(a.output, true).equals(VM.sig(b.output, true)) && VM.sig(b.output, true).equals(VM.sig(res.run.output, true))
                            && VM.sig(a.timetable).equals(VM.sig(b.timetable)) && VM.sig(b.timetable).equals(VM.sig(res.run.timetable));
                        if (!same) { row.status = "FAIL"; row.detail = "optimiser / code generator changed the behaviour"; }
                        else row.detail = got.size() + " output line(s), " + res.run.timetable.size() + " class(es); TAC " + res.tac.size() + " → " + res.opt.code.size() + " after optimisation; TAC and VM agree";
                    }
                }
            } else {
                String kind = t.expect;
                Problem first = res.firstProblem(kind);
                if (res.ok) { row.status = "FAIL"; row.detail = "expected a " + kind + " error but the program compiled"; }
                else if (first == null || !first.phase.equals(kind)) { row.status = "FAIL"; row.detail = "expected " + kind + " error, got " + (first != null ? first.phase + ": " + first.msg : "nothing"); }
                else if (!t.msg.isEmpty() && res.problems.stream().noneMatch(p -> p.phase.equals(kind) && p.msg.contains(t.msg))) { row.status = "FAIL"; row.detail = "message should contain \"" + t.msg + "\" but was \"" + first.msg + "\""; }
                else if (t.exactly >= 0 && res.problems.size() != t.exactly) {
                    StringBuilder sb = new StringBuilder(); for (Problem p : res.problems) { if (sb.length() > 0) sb.append(" || "); sb.append(p.phase).append(": ").append(p.msg); }
                    row.status = "FAIL"; row.detail = "expected exactly " + t.exactly + " message(s), got " + res.problems.size() + ": " + sb;
                }
                else row.detail = first.phase + " error at line " + first.line + ": " + first.msg;
            }
        } catch (Throwable e) { row.status = "FAIL"; row.detail = "compiler crashed: " + e; }
        row.ms = (System.nanoTime() - t0) / 1e6;
        return row;
    }

    public static List<Row> runAll() { List<Row> rows = new ArrayList<>(); for (TestCase t : tests()) rows.add(runOne(t)); return rows; }

    private static void add(List<Check> out, String name, boolean pass, String detail) { Check c = new Check(); c.name = name; c.status = pass ? "pass" : "FAIL"; c.detail = detail; out.add(c); }

    public static List<Check> grammarChecks() {
        Grammar.Model m = WaqtCompiler.model(); List<Check> out = new ArrayList<>();
        int terms = m.termsAll.size();
        add(out, "Grammar has 18 productions, 8 non-terminals, 11 terminals (+ $)", m.prods.size() == 18 && m.nts.size() == 8 && terms == 12, m.prods.size() + " productions, " + m.nts.size() + " non-terminals, " + terms + " terminals (incl. $)");
        StringBuilder lr = new StringBuilder(); for (Grammar.LeftRec x : m.leftRec) { if (lr.length() > 0) lr.append("; "); lr.append(String.join(" ⇒ ", x.cycle)); }
        add(out, "No left recursion (direct or indirect)", m.leftRec.isEmpty(), m.leftRec.isEmpty() ? "checked every non-terminal" : lr.toString());
        StringBuilder pf = new StringBuilder(); for (Grammar.PrefixIssue x : m.prefixIssues) { if (pf.length() > 0) pf.append(", "); pf.append(x.nt); }
        add(out, "No common prefixes (grammar is left-factored)", m.prefixIssues.isEmpty(), m.prefixIssues.isEmpty() ? "no two alternatives of a rule start with the same symbol" : "needs factoring: " + pf);
        add(out, "LL(1): no table cell holds two productions (deterministic)", m.conflicts.isEmpty(), m.cells + " filled cells, " + m.conflicts.size() + " conflicts");
        add(out, "Unambiguous (an LL(1) grammar cannot be ambiguous)", m.isLL1, "every sentence has exactly one parse tree");
        Grammar.Model dm = Grammar.build(GrammarData.DRAFT_TEXT, "Program"), t1 = Grammar.build(Grammar.removeLeftRecursion(dm).text, "Program"), t2 = Grammar.build(Grammar.leftFactor(t1).text, "Program");
        add(out, "Lab demo: draft → remove left recursion → left factor ends LL(1)", t2.isLL1, "draft: " + dm.leftRec.size() + " left recursions, " + dm.prefixIssues.size() + " common prefixes, " + dm.conflicts.size() + " conflicts; after the two steps: " + t2.conflicts.size() + " conflicts");
        List<String> nullableOnly = new ArrayList<>(); for (String n : m.nullable) if (!n.matches("^(StmtList|AttrList|Program)$")) nullableOnly.add(n);
        add(out, "ε-rules only where intended (the two lists)", nullableOnly.isEmpty(), String.join(", ", m.nullable));
        List<String> unreachable = new ArrayList<>();
        for (String n : m.nts) { if (n.equals(m.start)) continue; boolean used = false; for (Grammar.Prod p : m.prods) if (p.rhs.contains(n)) used = true; if (!used) unreachable.add(n); }
        add(out, "Every non-terminal is used", unreachable.isEmpty(), unreachable.isEmpty() ? "all reachable from Program" : String.join(", ", unreachable));
        return out;
    }
}
