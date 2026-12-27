package waqt.web;

import waqt.*;
import java.util.*;

/**
 * Runs the stack code exactly like VM.runStack but records every step (stack, variable, output) so the IDE can
 * animate the virtual machine. The web test-suite proves that its final result equals VM.runStack on every program.
 */
public final class VmTrace {
    private VmTrace() {}

    public static final class Result {
        public final List<Map<String, Object>> steps = new ArrayList<>();
        public boolean truncated;
        /** each output line as {kind, text, line} */
        public final List<String[]> output = new ArrayList<>();
        public List<VM.Row> timetable = new ArrayList<>();
        public String error; public int stepCount;
    }

    private static String show(Object o) { return o instanceof String ? Tac.q((String) o) : String.valueOf(o); }

    public static Result run(List<StackCode.Ins> code, int winStart, int winEnd, int record) {
        final int max = 400000;
        Result res = new Result();
        Map<String, Object> vars = new LinkedHashMap<>(); ArrayDeque<Object> st = new ArrayDeque<>(); VM.Timetable tt = new VM.Timetable(); tt.winStart = winStart; tt.winEnd = winEnd;
        int pc = 0, steps = 0;
        while (pc < code.size()) {
            if (++steps > max) { res.error = "Stopped after " + max + " instructions"; break; }
            if ((steps & 1023) == 0 && Thread.currentThread().isInterrupted()) throw new java.util.concurrent.CancellationException("stopped");
            StackCode.Ins ins = code.get(pc);
            Map<String, Object> rec = null;
            if (res.steps.size() < record) { rec = Json.obj("pc", pc, "op", ins.op, "arg", ins.arg, "line", ins.line); res.steps.add(rec); }
            else res.truncated = true;
            pc++;
            switch (ins.op) {
                case "PUSH": st.push(ins.val); break;
                case "LOAD": st.push(vars.get(ins.arg)); break;
                case "STORE": { Object v = st.pop(); vars.put(ins.arg, v); if (rec != null) rec.put("store", Json.obj("name", ins.arg, "value", v)); break; }
                case "ADD": case "SUB": case "MUL": { int b = ((Number) st.pop()).intValue(), a = ((Number) st.pop()).intValue(); st.push(Tac.eval(ins.bop, a, b)); break; }
                case "SLOT": {
                    Object teacher = st.pop(), room = st.pop(), end = st.pop(), start = st.pop(), day = st.pop(), subject = st.pop();
                    VM.Row r = new VM.Row(); r.subject = (String) subject; r.day = ((Number) day).intValue(); r.start = ((Number) start).intValue(); r.end = ((Number) end).intValue(); r.room = (String) room; r.teacher = (String) teacher;
                    boolean added = tt.add(r);
                    if (rec != null) rec.put("slot", Json.obj("text", VM.rowText(r), "added", added));
                    break;
                }
                case "FREE": { String t = tt.free((Integer) ins.val); res.output.add(new String[]{"free", t, String.valueOf(ins.line)}); if (rec != null) rec.put("out", List.of(Json.obj("kind", "free", "text", t))); break; }
                case "CLASH": {
                    List<Object> outs = new ArrayList<>();
                    for (String t : tt.clashes()) { res.output.add(new String[]{"clash", t, String.valueOf(ins.line)}); if (outs.size() < 50) outs.add(Json.obj("kind", "clash", "text", t)); }
                    if (rec != null) rec.put("out", outs);
                    break;
                }
                case "HALT": pc = code.size(); break;
            }
            if (rec != null) {
                List<Object> snap = new ArrayList<>(st.size());
                int k = 0; for (Object x : st) { if (k++ >= 14) { snap.add("…"); break; } snap.add(show(x)); }   // top first
                rec.put("stack", snap); rec.put("depth", st.size());
            }
        }
        res.stepCount = steps; res.timetable = tt.rows();
        return res;
    }
}
