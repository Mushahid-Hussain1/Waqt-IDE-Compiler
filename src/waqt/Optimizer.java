package waqt;

import java.util.*;

/** Phase 5: optimizer (constant propagation + folding, dead temporaries, duplicate classes). */
public final class Optimizer {
    private Optimizer() {}
    public static final class Log { public String kind, text; public int line; Log(String k, String t, int l) { kind = k; text = t; line = l; } }
    public static final class Result { public List<Tac.Instr> code; public List<Log> log = new ArrayList<>(); public int before, after; }
    /** which passes run (the default: all four, exactly as before) */
    public static final class Opts { public boolean fold = true, propagate = true, dead = true, duplicate = true; }

    public static Result optimize(List<Tac.Instr> code0) { return optimize(code0, new Opts()); }

    public static Result optimize(List<Tac.Instr> code0, Opts opts) {
        if (opts == null) opts = new Opts();
        Result res = new Result();
        List<Log> log = res.log;
        Map<String, Integer> consts = new HashMap<>();
        List<Tac.Instr> pass1 = new ArrayList<>();
        for (Tac.Instr i0 : code0) {
            Tac.Instr i = i0.copy();
            if (i.k.equals("bin")) {
                Tac.Opd a = opts.propagate ? sub(i.a, consts, i, log) : i.a, b = opts.propagate ? sub(i.b, consts, i, log) : i.b;
                if (opts.fold && a.isConst && b.isConst) {
                    int v = Tac.eval(i.op, a.intVal(), b.intVal());
                    log.add(new Log("fold", a.v + " " + i.op + " " + b.v + "  →  " + v + "   (" + i.r.n + ")", i.line));
                    consts.put(i.r.n, v);
                    Tac.Instr c = new Tac.Instr(); c.k = "copy"; c.r = i.r; c.a = Tac.Opd.k(v); c.line = i.line; pass1.add(c);
                } else { i.a = a; i.b = b; pass1.add(i); }
            } else if (i.k.equals("slot")) { Tac.Opd a = opts.propagate ? sub(i.a, consts, i, log) : i.a, b = opts.propagate ? sub(i.b, consts, i, log) : i.b; i.a = a; i.b = b; pass1.add(i); }
            else pass1.add(i);
        }
        List<Tac.Instr> code = pass1;
        for (; opts.dead;) {
            Set<String> used = new HashSet<>();
            for (Tac.Instr i : code) { if (i.a != null && !i.a.isConst) used.add(i.a.n); if (i.b != null && !i.b.isConst) used.add(i.b.n); }
            List<Tac.Instr> dead = new ArrayList<>();
            for (Tac.Instr i : code) if ((i.k.equals("bin") || i.k.equals("copy")) && !used.contains(i.r.n)) dead.add(i);
            if (dead.isEmpty()) break;
            for (Tac.Instr i : dead) log.add(new Log("dead", Tac.text(i) + "   (" + i.r.n + " is never used)", i.line));
            Set<Tac.Instr> deadSet = Collections.newSetFromMap(new IdentityHashMap<>()); deadSet.addAll(dead);
            List<Tac.Instr> keep = new ArrayList<>();
            for (Tac.Instr i : code) if (!deadSet.contains(i)) keep.add(i);
            code = keep;
        }
        Set<String> seen = new HashSet<>(); List<Tac.Instr> pass3 = new ArrayList<>();
        for (Tac.Instr i : code) {
            if (i.k.equals("slot")) {
                String k = ((String) i.subj.v).toLowerCase(Locale.ROOT) + "|" + i.day.v + "|" + key(i.a) + "|" + key(i.b) + "|" + ((String) i.room.v).toLowerCase(Locale.ROOT) + "|" + ((String) i.teacher.v).toLowerCase(Locale.ROOT);
                if (opts.duplicate && !seen.add(k)) { log.add(new Log("duplicate", Tac.text(i) + "   (same class already added)", i.line)); continue; }
            }
            pass3.add(i);
        }
        res.code = pass3; res.before = code0.size(); res.after = pass3.size();
        return res;
    }

    /** A time that is still a temporary (folding / propagation switched off) is never equal to another class's time. */
    private static String key(Tac.Opd o) { return o.isConst ? String.valueOf(o.v) : "$" + o.n; }

    private static Tac.Opd sub(Tac.Opd o, Map<String, Integer> consts, Tac.Instr i, List<Log> log) {
        if (o != null && !o.isConst && consts.containsKey(o.n)) {
            log.add(new Log("propagate", o.n + " is the constant " + consts.get(o.n) + ", so it is replaced in: " + Tac.text(i), i.line));
            return Tac.Opd.k(consts.get(o.n));
        }
        return o;
    }
}
