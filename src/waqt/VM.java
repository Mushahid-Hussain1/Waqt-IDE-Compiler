package waqt;

import java.text.Collator;
import java.util.*;

/** The timetable object plus the virtual machine (and a reference interpreter for TAC used by the tests). */
public final class VM {
    private VM() {}
    public static final int WIN_START = 480, WIN_END = 1080;     // the working day used by "free": 08:00 - 18:00

    public static final class Row { public String subject, room, teacher; public int day, start, end; }
    public static final class Out { public String kind, text; public int line; Out(String k, String t, int l) { kind = k; text = t; line = l; } }
    public static final class RunResult {
        public List<Out> output = new ArrayList<>(); public int steps; public Map<String, Object> vars = new LinkedHashMap<>();
        public List<Row> timetable = new ArrayList<>(); public String error; public int errorLine;
    }

    private static final Collator COLLATOR = Collator.getInstance(Locale.ENGLISH);
    static { COLLATOR.setStrength(Collator.TERTIARY); }

    public static String hhmm(int m) { return Lang.hhmm(m); }
    private static String lc(String s) { return s.toLowerCase(Locale.ROOT); }
    public static String rowText(Row r) {
        return Lang.DAY_NAMES[r.day] + "  " + hhmm(r.start) + "-" + hhmm(r.end) + "  " + r.subject + (!r.room.equals("-") ? "  room " + r.room : "") + (!r.teacher.equals("-") ? "  by " + r.teacher : "");
    }

    public static final class Timetable {
        private final List<Row> slots = new ArrayList<>(); private final Set<String> keys = new HashSet<>();
        /** the working day used by free (default 08:00-18:00; the web IDE can change it) */
        public int winStart = WIN_START, winEnd = WIN_END;
        public boolean add(Row s) {
            String k = lc(s.subject) + "|" + s.day + "|" + s.start + "|" + s.end + "|" + lc(s.room) + "|" + lc(s.teacher);
            if (!keys.add(k)) return false; slots.add(s); return true;
        }
        public List<Row> rows() {
            List<Row> r = new ArrayList<>(slots);
            r.sort((x, y) -> { int c = Integer.compare(x.day, y.day); if (c != 0) return c; c = Integer.compare(x.start, y.start); if (c != 0) return c;
                c = Integer.compare(x.end, y.end); if (c != 0) return c; return COLLATOR.compare(x.subject, y.subject); });
            return r;
        }
        public String free(int day) {
            List<Row> r = new ArrayList<>(); for (Row s : rows()) if (s.day == day) r.add(s);
            String d = Lang.DAY_NAMES[day];
            if (r.isEmpty()) return "free " + d + ": " + hhmm(winStart) + "-" + hhmm(winEnd) + " (no classes)";
            List<int[]> gaps = new ArrayList<>(); int cur = winStart;
            for (Row s : r) { if (s.start > cur) gaps.add(new int[]{cur, Math.min(s.start, winEnd)}); cur = Math.max(cur, s.end); }
            if (cur < winEnd) gaps.add(new int[]{cur, winEnd});
            List<String> g = new ArrayList<>();
            for (int[] x : gaps) if (x[1] > x[0]) g.add(hhmm(x[0]) + "-" + hhmm(x[1]));
            return g.isEmpty() ? "free " + d + ": no free time between " + hhmm(winStart) + " and " + hhmm(winEnd) : "free " + d + ": " + String.join(", ", g);
        }
        public List<String> clashes() {
            List<Row> r = rows(); List<String> out = new ArrayList<>(); long total = 0;
            for (int i = 0; i < r.size(); i++) for (int j = i + 1; j < r.size(); j++) {
                if (j == i + 1 && Thread.currentThread().isInterrupted()) throw new java.util.concurrent.CancellationException("stopped");
                Row a = r.get(i), b = r.get(j);
                if (a.day == b.day && a.start < b.end && b.start < a.end) {
                    total++; if (out.size() >= 500) continue;   // only the first 500 pairs are printed, so only those are formatted
                    boolean room = !a.room.equals("-") && lc(a.room).equals(lc(b.room)), tch = !a.teacher.equals("-") && lc(a.teacher).equals(lc(b.teacher));
                    out.add("clash: " + a.subject + " " + Lang.DAY_NAMES[a.day] + " " + hhmm(a.start) + "-" + hhmm(a.end) + " overlaps " + b.subject + " " + hhmm(b.start) + "-" + hhmm(b.end)
                        + (room ? " (same room " + a.room + ")" : "") + (tch ? " (same teacher " + a.teacher + ")" : ""));
                }
            }
            if (total > 500) out.add("clash: ... and " + (total - 500) + " more overlapping pairs");
            return out.isEmpty() ? new ArrayList<>(List.of("clash: no clashes")) : out;
        }
    }

    private static Row row(Object subject, Object day, Object start, Object end, Object room, Object teacher) {
        Row r = new Row(); r.subject = (String) subject; r.day = ((Number) day).intValue(); r.start = ((Number) start).intValue(); r.end = ((Number) end).intValue();
        r.room = (String) room; r.teacher = (String) teacher; return r;
    }

    /** run the stack-machine code */
    public static RunResult runStack(List<StackCode.Ins> code, int maxSteps) { return runStack(code, maxSteps, WIN_START, WIN_END); }
    public static RunResult runStack(List<StackCode.Ins> code, int maxSteps, int winStart, int winEnd) {
        int max = maxSteps > 0 ? maxSteps : 400000;
        RunResult res = new RunResult(); Map<String, Object> vars = res.vars; ArrayDeque<Object> st = new ArrayDeque<>(); Timetable tt = new Timetable(); tt.winStart = winStart; tt.winEnd = winEnd;
        int pc = 0, steps = 0;
        while (pc < code.size()) {
            if (++steps > max) { res.steps = steps; res.timetable = tt.rows(); res.error = "Stopped after " + max + " instructions"; return res; }
            if ((steps & 1023) == 0 && Thread.currentThread().isInterrupted()) throw new java.util.concurrent.CancellationException("stopped");
            StackCode.Ins ins = code.get(pc++);
            switch (ins.op) {
                case "PUSH": st.push(ins.val); break;
                case "LOAD": st.push(vars.get(ins.arg)); break;
                case "STORE": vars.put(ins.arg, st.pop()); break;
                case "ADD": case "SUB": case "MUL": { int b = ((Number) st.pop()).intValue(), a = ((Number) st.pop()).intValue(); st.push(Tac.eval(ins.bop, a, b)); break; }
                case "SLOT": { Object teacher = st.pop(), room = st.pop(), end = st.pop(), start = st.pop(), day = st.pop(), subject = st.pop(); tt.add(row(subject, day, start, end, room, teacher)); break; }
                case "FREE": res.output.add(new Out("free", tt.free((Integer) ins.val), ins.line)); break;
                case "CLASH": for (String t : tt.clashes()) res.output.add(new Out("clash", t, ins.line)); break;
                case "HALT": pc = code.size(); break;
            }
        }
        res.steps = steps; res.timetable = tt.rows();
        return res;
    }

    /** reference interpreter on TAC (proves that the optimizer and the code generator keep the meaning) */
    public static RunResult runTAC(List<Tac.Instr> code) { return runTAC(code, WIN_START, WIN_END); }
    public static RunResult runTAC(List<Tac.Instr> code, int winStart, int winEnd) {
        RunResult res = new RunResult(); Map<String, Object> vars = res.vars; Timetable tt = new Timetable(); tt.winStart = winStart; tt.winEnd = winEnd;
        for (Tac.Instr i : code) {
            if (i.k.equals("bin")) vars.put(i.r.n, Tac.eval(i.op, val(i.a, vars), val(i.b, vars)));
            else if (i.k.equals("copy")) vars.put(i.r.n, (Object) val(i.a, vars));
            else if (i.k.equals("slot")) tt.add(row(i.subj.v, i.day.v, objVal(i.a, vars), objVal(i.b, vars), i.room.v, i.teacher.v));
            else if (i.k.equals("free")) res.output.add(new Out("free", tt.free(i.freeDay), i.line));
            else if (i.k.equals("clash")) for (String t : tt.clashes()) res.output.add(new Out("clash", t, i.line));
            else if (i.k.equals("halt")) break;
        }
        res.timetable = tt.rows();
        return res;
    }
    private static int val(Tac.Opd o, Map<String, Object> vars) { return ((Number) (o.isConst ? o.v : vars.get(o.n))).intValue(); }
    private static Object objVal(Tac.Opd o, Map<String, Object> vars) { return o.isConst ? o.v : vars.get(o.n); }

    public static String sig(List<Row> rows) {
        StringBuilder sb = new StringBuilder();
        for (Row r : rows) sb.append(r.subject).append('|').append(r.day).append('|').append(r.start).append('|').append(r.end).append('|').append(r.room).append('|').append(r.teacher).append('\n');
        return sb.toString();
    }
    public static String sig(List<Out> out, boolean dummy) {
        StringBuilder sb = new StringBuilder();
        for (Out o : out) sb.append(o.kind).append('|').append(o.text).append('|').append(o.line).append('\n');
        return sb.toString();
    }
}
