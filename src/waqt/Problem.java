package waqt;

import java.util.List;

/** An error reported by any phase (lexical, syntax, semantic, runtime). */
public final class Problem {
    public String phase;
    public int line, col, len, start;
    public String msg;
    public List<String> expected;
    public Problem(String phase, int line, int col, int len, String msg) {
        this.phase = phase; this.line = line; this.col = col; this.len = len; this.msg = msg;
    }
    public Problem copyWithPhase(String ph) {
        Problem p = new Problem(ph, line, col, len, msg); p.start = start; p.expected = expected; return p;
    }
    @Override public String toString() { return phase + " " + line + ":" + col + " " + msg; }
}
