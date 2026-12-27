package waqt.ui;

import waqt.*;
import java.util.*;

/** small helpers shared by several views */
final class Vx {
    private Vx() {}
    static final class Usage { final Map<Integer, Integer> prods = new HashMap<>(); final Map<String, Integer> cells = new HashMap<>(); }
    /** which productions / table cells the parse of the current program used */
    static Usage usage(WaqtCompiler.Result r) {
        Usage u = new Usage(); if (r == null) return u;
        for (LL1.Step s : r.parse.steps) if (s.act.t.equals("expand")) { u.prods.merge(s.act.prod, 1, Integer::sum); u.cells.merge(s.stack.get(0) + "|" + s.la, 1, Integer::sum); }
        return u;
    }
    static LL1.Step curStep(Session ses) {
        WaqtCompiler.Result r = ses.result(); int i = ses.traceStep();
        return r != null && i >= 0 && i < r.parse.steps.size() ? r.parse.steps.get(i) : null;
    }
    static String cat(Tok t) { return Lang.KW.contains(t.kind) ? "keyword" : t.cat; }
}
