package waqt;

import java.util.*;

/** Phase 4: intermediate code (three-address code). */
public final class Tac {
    private Tac() {}

    /** an operand: a constant (number or text) or a variable (temporary) */
    public static final class Opd {
        public final boolean isConst; public final Object v; public final String n;
        private Opd(boolean c, Object v, String n) { this.isConst = c; this.v = v; this.n = n; }
        public static Opd k(Object v) { return new Opd(true, v, null); }
        public static Opd var(String n) { return new Opd(false, null, n); }
        public int intVal() { return ((Number) v).intValue(); }
    }
    public static final class Instr {
        public String k;                  // bin | copy | slot | free | clash | halt
        public char op; public Opd r, a, b, subj, day, room, teacher; public int freeDay, line;
        public Instr copy() {
            Instr i = new Instr(); i.k = k; i.op = op; i.r = r; i.a = a; i.b = b; i.subj = subj; i.day = day; i.room = room; i.teacher = teacher; i.freeDay = freeDay; i.line = line; return i;
        }
    }

    /** JSON.stringify for a string */
    public static String q(String s) {
        StringBuilder sb = new StringBuilder("\"");
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"': sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                case '\b': sb.append("\\b"); break;
                case '\f': sb.append("\\f"); break;
                default: if (c < 0x20) sb.append(String.format("\\u%04x", (int) c)); else sb.append(c);
            }
        }
        return sb.append('"').toString();
    }
    public static String opStr(Opd o) { return o.isConst ? (o.v instanceof String ? q((String) o.v) : String.valueOf(o.v)) : o.n; }

    public static String text(Instr i) {
        switch (i.k) {
            case "bin": return opStr(i.r) + " = " + opStr(i.a) + " " + i.op + " " + opStr(i.b);
            case "copy": return opStr(i.r) + " = " + opStr(i.a);
            case "slot": return "slot " + opStr(i.subj) + ", " + Lang.DAY_NAMES[i.day.intVal()] + ", " + opStr(i.a) + ", " + opStr(i.b) + ", " + opStr(i.room) + ", " + opStr(i.teacher);
            case "free": return "free " + Lang.DAY_NAMES[i.freeDay];
            case "clash": return "clash";
            case "halt": return "halt";
        }
        return "?";
    }
    public static int eval(char op, int a, int b) { return op == '+' ? a + b : op == '-' ? a - b : a * b; }

    public static List<Instr> generate(Ast.Program ast, Semantic.Result sem) {
        List<Instr> code = new ArrayList<>();
        int[] tn = {0};
        for (Ast.Stmt it : ast.items) {
            if (it.k.equals("Slot")) {
                Semantic.Slot s = sem.slotOf.get(it);
                Opd a = timeExpr(code, tn, s.startTok, s.line), b = timeExpr(code, tn, s.endTok, s.line);
                Instr i = new Instr(); i.k = "slot"; i.subj = Opd.k(s.subject); i.day = Opd.k(s.day); i.a = a; i.b = b; i.room = Opd.k(s.room); i.teacher = Opd.k(s.teacher); i.line = s.line;
                code.add(i);
            } else if (it.k.equals("Free")) { Instr i = new Instr(); i.k = "free"; i.freeDay = it.idx; i.line = it.line; code.add(i); }
            else { Instr i = new Instr(); i.k = "clash"; i.line = it.line; code.add(i); }
        }
        Instr h = new Instr(); h.k = "halt"; code.add(h);
        return code;
    }
    private static Opd bin(List<Instr> code, int[] tn, char op, Opd a, Opd b, int line) {
        Instr i = new Instr(); i.k = "bin"; i.op = op; i.r = Opd.var("t" + (++tn[0])); i.a = a; i.b = b; i.line = line; code.add(i); return i.r;
    }
    /** minutes = hour*60 + minute, then +720 for pm (not 12pm), -720 for 12am */
    private static Opd timeExpr(List<Instr> code, int[] tn, Tok tok, int line) {
        long h = tok.time.h; int m = tok.time.m; String ap = tok.time.ap;
        Opd t = bin(code, tn, '+', bin(code, tn, '*', Opd.k((int) h), Opd.k(60), line), Opd.k(m), line);
        if ("pm".equals(ap) && h != 12) t = bin(code, tn, '+', t, Opd.k(720), line);
        if ("am".equals(ap) && h == 12) t = bin(code, tn, '-', t, Opd.k(720), line);
        return t;
    }
}
