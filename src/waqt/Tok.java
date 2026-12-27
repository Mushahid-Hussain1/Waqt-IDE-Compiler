package waqt;

/** One token produced by the lexer. */
public final class Tok {
    public String kind, lexeme, cat;
    public int line, col, start, end;
    public TimeVal time;      // only for kind "time"
    public DayVal day;        // only for kind "day"
    public String strValue;   // only for kind "str" (text without the quotes)

    public static final class TimeVal {
        public long h; public int m; public String ap; public Integer minutes; public String bad;
    }
    public static final class DayVal {
        public int idx; public String name;
        public DayVal(int idx, String name) { this.idx = idx; this.name = name; }
    }
    @Override public String toString() { return kind + "(" + lexeme + ")"; }
}
