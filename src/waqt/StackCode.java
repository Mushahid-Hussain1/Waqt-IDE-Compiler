package waqt;

import java.util.*;

/** Phase 6: target code for a small stack machine. */
public final class StackCode {
    private StackCode() {}
    public static final class Ins {
        public String op; public Object val; public String arg = ""; public char bop; public int line;
        public String text() { return op + (arg != null && !arg.isEmpty() ? " " + arg : ""); }
    }
    private static Ins mk(String op, String arg, int line) { Ins i = new Ins(); i.op = op; i.arg = arg; i.line = line; return i; }
    private static void push(List<Ins> out, Tac.Opd o, int line) {
        if (o.isConst) { Ins i = mk("PUSH", o.v instanceof String ? Tac.q((String) o.v) : String.valueOf(o.v), line); i.val = o.v; out.add(i); }
        else out.add(mk("LOAD", o.n, line));
    }
    public static List<Ins> generate(List<Tac.Instr> tac) {
        List<Ins> out = new ArrayList<>();
        for (Tac.Instr i : tac) {
            switch (i.k) {
                case "bin": {
                    push(out, i.a, i.line); push(out, i.b, i.line);
                    Ins o = mk(i.op == '+' ? "ADD" : i.op == '-' ? "SUB" : "MUL", "", i.line); o.bop = i.op; out.add(o);
                    out.add(mk("STORE", i.r.n, i.line)); break;
                }
                case "copy": push(out, i.a, i.line); out.add(mk("STORE", i.r.n, i.line)); break;
                case "slot":
                    push(out, i.subj, i.line); push(out, i.day, i.line); push(out, i.a, i.line); push(out, i.b, i.line); push(out, i.room, i.line); push(out, i.teacher, i.line);
                    out.add(mk("SLOT", "(6 values)", i.line)); break;
                case "free": { Ins o = mk("FREE", Lang.DAY_NAMES[i.freeDay], i.line); o.val = i.freeDay; out.add(o); break; }
                case "clash": out.add(mk("CLASH", "", i.line)); break;
                case "halt": out.add(mk("HALT", "", i.line)); break;
            }
        }
        return out;
    }
}
