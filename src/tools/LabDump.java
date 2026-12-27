package tools;

import waqt.*;
import java.io.PrintStream;
import java.util.*;

public class LabDump {
    static StringBuilder o = new StringBuilder();
    static String e(String s) { return s.replace("\\", "\\\\").replace("\n", "\\n"); }
    static void mdl(String tag, Grammar.Model m) {
        if (m.empty) { StringBuilder b = new StringBuilder(); for (Grammar.GErr x : m.errors) { if (b.length() > 0) b.append(';'); b.append(x.line + ":" + e(x.msg)); } o.append(tag + " EMPTY " + b + "\n"); return; }
        o.append(tag + " M " + m.prods.size() + "|" + String.join(",", m.nts) + "|" + String.join(",", m.terms) + "|" + m.cells + "|" + m.isLL1 + "\n");
        for (Grammar.Prod p : m.prods) o.append(tag + " P " + p.id + " " + e(p.lhs) + " -> " + String.join(" ", p.rhs) + " | " + String.join(",", p.director) + "\n");
        for (String n : m.nts) o.append(tag + " F " + n + " " + String.join(",", m.first.get(n)) + " / " + String.join(",", m.follow.get(n)) + " / " + m.nullable.contains(n) + "\n");
        for (Grammar.Conflict c : m.conflicts) { StringBuilder b = new StringBuilder(); for (int i : c.prods) { if (b.length() > 0) b.append(','); b.append(i); } o.append(tag + " X " + c.nt + " " + c.term + " " + b + "\n"); }
        for (Grammar.LeftRec x : m.leftRec) o.append(tag + " L " + x.nt + " " + String.join(">", x.cycle) + " " + x.immediate + "\n");
        for (Grammar.PrefixIssue x : m.prefixIssues) { StringBuilder b = new StringBuilder(); for (int i : x.prods) { if (b.length() > 0) b.append(','); b.append(i); } o.append(tag + " Q " + x.nt + " " + x.symbol + " " + b + "\n"); }
    }
    static void tree(String id, LL1.Node n, int d) { o.append(id + " N " + d + " " + n.sym + "\n"); for (LL1.Node c : n.children) tree(id, c, d + 1); }
    public static void main(String[] a) throws Exception {
        String[][] P = {{"wdraft", "Program", GrammarData.DRAFT_TEXT, "id day time - time ;"}, {"waqt", "Program", GrammarData.GRAMMAR_TEXT, "id day time - time room id ; free day ; clash ;"},
            {"wtime", "TimeRange", "TimeRange -> time - time | time to time", "time to time"}, {"amb", "E", "E -> E + E | E * E | ( E ) | id", "id + id * id"},
            {"lay", "E", "E -> E + T | T\nT -> T * F | F\nF -> ( E ) | id", "id + id * id"}, {"else", "S", "S -> if E then S | if E then S else S | a\nE -> b", "if b then if b then a else a"},
            {"ind", "S", "S -> A a | b\nA -> A c | S d | eps", "b a"}, {"ll1", "S", "S -> ( S ) S | eps", "( ( ) ) ( )"}, {"bad", "S", "S -> a b", "a b a"}, {"empty", "S", "", "x"}};
        for (String[] p : P) {
            String id = p[0], st = p[1], text = p[2], sample = p[3];
            Grammar.Model m = Grammar.build(text, st); mdl(id, m); if (m.empty) continue;
            Grammar.Transform lr = Grammar.removeLeftRecursion(m); o.append(id + " LR " + String.join(" ## ", lr.log.stream().map(LabDump::e).toList()) + " ## " + e(lr.text) + "\n");
            Grammar.Transform lf = Grammar.leftFactor(m); o.append(id + " LF " + String.join(" ## ", lf.log.stream().map(LabDump::e).toList()) + " ## " + e(lf.text) + "\n");
            mdl(id + ".lr", Grammar.build(lr.text, st)); mdl(id + ".lf", Grammar.build(lf.text, st));
            Grammar.Ambiguity am = Grammar.ambiguityCheck(m, 9, 120000, 60);
            o.append(id + " AMB " + am.strings + "|" + am.maxLen + "|" + am.truncated + "|" + (am.witness != null ? e(am.witness.text) + "#" + am.witness.trees : "none") + "\n");
            if (am.witness != null) for (List<String> d : am.witness.derivations) o.append(id + " DER " + e(String.join(" => ", d)) + "\n");
            if (m.leftRec.isEmpty()) {
                List<Tok> toks = new ArrayList<>(); int col = 1; for (String w : sample.trim().split("\\s+")) { if (w.isEmpty()) continue; Tok t = new Tok(); t.kind = w; t.lexeme = w; t.line = 1; t.col = col++; toks.add(t); }
                Tok end = new Tok(); end.kind = "$"; end.lexeme = ""; end.line = 1; end.col = col; toks.add(end);
                LL1.Opts op = new LL1.Opts(); op.recover = false; op.describe = t -> t.kind.equals("$") ? "end of input" : "'" + t.kind + "'";
                LL1.Result res = LL1.parse(m, toks, op);
                StringBuilder b = new StringBuilder(); for (Problem x : res.errors) { if (b.length() > 0) b.append(';'); b.append(e(x.msg)); }
                o.append(id + " PARSE " + res.accepted + " " + b + "\n");
                for (LL1.Step s : res.steps) o.append(id + " S " + s.n + "|" + s.pos + "|" + s.la + "|" + s.act.t + "|" + (s.act.t.equals("expand") ? "" + s.act.prod : s.act.t.equals("error") ? e(s.act.msg) : "") + "|" + String.join(" ", s.stack) + "\n");
                tree(id, res.root, 0);
            }
        }
        PrintStream ps = new PrintStream(System.out, false, "UTF-8"); ps.print(o.toString()); ps.flush();
    }
}
