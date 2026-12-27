package tools;

import waqt.*;
import java.nio.file.*;
import java.util.*;

/** java tools.Dump corpus.jsonl  -> same canonical dump as dump.js (differential testing against the JavaScript compiler) */
public class Dump {
    static String e(String s) { return s.replace("\\", "\\\\").replace("\n", "\\n").replace("\r", "\\r"); }

    static String unjson(String l) {
        StringBuilder sb = new StringBuilder(); int i = 1;
        while (i < l.length() - 1) {
            char c = l.charAt(i++);
            if (c != '\\') { sb.append(c); continue; }
            char d = l.charAt(i++);
            switch (d) {
                case 'n': sb.append('\n'); break; case 'r': sb.append('\r'); break; case 't': sb.append('\t'); break;
                case 'b': sb.append('\b'); break; case 'f': sb.append('\f'); break;
                case 'u': sb.append((char) Integer.parseInt(l.substring(i, i + 4), 16)); i += 4; break;
                default: sb.append(d);
            }
        }
        return sb.toString();
    }

    static void walk(StringBuilder out, Ast.TNode n, int d) {
        out.append("N ").append(d).append(' ').append(n.label).append(' ').append(e(n.sub == null ? "" : n.sub)).append('\n');
        for (Ast.TNode c : n.children) walk(out, c, d + 1);
    }

    public static void main(String[] args) throws Exception {
        List<String> lines = new ArrayList<>();
        for (String l : Files.readAllLines(Paths.get(args[0]))) if (!l.isEmpty()) lines.add(l);
        StringBuilder out = new StringBuilder();
        for (int idx = 0; idx < lines.size(); idx++) {
            String src = unjson(lines.get(idx));
            out.append('#').append(idx).append('\n');
            WaqtCompiler.Result r;
            try { r = WaqtCompiler.compile(src); } catch (Throwable ex) { out.append("CRASH ").append(ex).append('\n'); continue; }
            out.append("ok=").append(r.ok).append(" failedAt=").append(r.failedAt == null ? "" : r.failedAt).append('\n');
            for (Tok t : r.lex.tokens)
                out.append("K ").append(String.join("|", t.kind, e(t.lexeme), "" + t.line, "" + t.col, "" + t.start, "" + t.end, t.cat,
                    t.time != null && t.time.minutes != null ? "" + t.time.minutes : "", t.time != null && t.time.bad != null ? e(t.time.bad) : "")).append('\n');
            for (LL1.Step s : r.parse.steps) {
                LL1.Act a = s.act;
                String d = a.t.equals("match") ? a.tok.kind + "@" + a.tok.start : a.t.equals("expand") ? "" + a.prod : a.t.equals("error") ? e(a.msg) : a.t.equals("skip") ? "" + a.count : "";
                out.append("A ").append(String.join("|", "" + s.n, "" + s.pos, s.la, a.t, d, String.join(" ", s.stack))).append('\n');
            }
            for (Problem p : r.parse.errors)
                out.append("E ").append(String.join("|", "" + p.line, "" + p.col, "" + p.len, e(p.msg), p.expected == null ? "" : String.join(",", p.expected))).append('\n');
            for (Problem p : r.problems) out.append("P ").append(String.join("|", p.phase, "" + p.line, "" + p.col, "" + p.len, e(p.msg))).append('\n');
            for (Semantic.Warning w : r.warnings) out.append("W ").append(w.line).append('|').append(e(w.msg)).append('\n');
            if (r.sem != null) {
                for (Semantic.SubjectRow s : r.sem.subjects) {
                    List<String> rm = new ArrayList<>(), th = new ArrayList<>();
                    for (String x : s.rooms) rm.add(e(x)); for (String x : s.teachers) th.add(e(x));
                    out.append("J ").append(String.join("|", e(s.name), "" + s.classes, "" + s.minutes, String.join(",", s.days), String.join(",", rm), String.join(",", th), "" + s.line)).append('\n');
                }
                for (Semantic.Slot s : r.sem.slots)
                    out.append("Q ").append(String.join("|", s.id, e(s.subject), "" + s.day, "" + s.start, "" + s.end, e(s.room), e(s.teacher), "" + s.line, s.duplicateOf == null ? "" : s.duplicateOf, s.written)).append('\n');
                out.append("C ").append(r.sem.clashes.size()).append('\n');
            }
            if (r.astTree != null) walk(out, r.astTree, 0);
            if (r.tac != null) for (Tac.Instr i : r.tac) out.append("T ").append(e(Tac.text(i))).append('\n');
            if (r.opt != null) {
                for (Tac.Instr i : r.opt.code) out.append("O ").append(e(Tac.text(i))).append('\n');
                for (Optimizer.Log g : r.opt.log) out.append("L ").append(String.join("|", g.kind, e(g.text), "" + g.line)).append('\n');
            }
            if (r.stack != null) for (StackCode.Ins i : r.stack) out.append("S ").append(e(i.text())).append('\n');
            if (r.run != null) {
                for (VM.Out o : r.run.output) out.append("R ").append(String.join("|", o.kind, e(o.text), "" + o.line)).append('\n');
                for (VM.Row m : r.run.timetable) out.append("M ").append(String.join("|", e(m.subject), "" + m.day, "" + m.start, "" + m.end, e(m.room), e(m.teacher))).append('\n');
                out.append("steps ").append(r.run.steps).append('\n');
            }
        }
        new java.io.PrintStream(new java.io.FileOutputStream(java.io.FileDescriptor.out), false, "UTF-8").print(out);
    }
}
