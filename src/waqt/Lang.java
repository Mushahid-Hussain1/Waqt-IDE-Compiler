package waqt;

import java.util.*;

/** Definition of the Waqt language: keywords, days, friendly error wording, SDD and semantic rules. */
public final class Lang {
    private Lang() {}

    public static final String[] KEYWORDS = {"free", "clash", "room", "by", "to"};
    public static final Set<String> KW = new HashSet<>(Arrays.asList(KEYWORDS));
    public static final String[] DAY_NAMES = {"Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"};
    public static final Map<String, Integer> DAYS = new LinkedHashMap<>();
    static {
        String[][] d = {
            {"mon", "0"}, {"monday", "0"}, {"tue", "1"}, {"tues", "1"}, {"tuesday", "1"}, {"wed", "2"}, {"weds", "2"}, {"wednesday", "2"},
            {"thu", "3"}, {"thur", "3"}, {"thurs", "3"}, {"thursday", "3"}, {"fri", "4"}, {"friday", "4"}, {"sat", "5"}, {"saturday", "5"},
            {"sun", "6"}, {"sunday", "6"}};
        for (String[] x : d) DAYS.put(x[0], Integer.parseInt(x[1]));
    }

    public static final String[] ATTR_START = {"id", "str", "day", "time", "room", "by"};
    public static final String[] STMT_START = {"id", "str", "day", "time", "room", "by", "free", "clash"};
    public static final List<String> SYNC = Arrays.asList(";", "free", "clash");

    public static String describeTok(Tok t) {
        if (t.kind.equals("$")) return "the end of the file";
        if (t.kind.equals("id")) return "the name '" + t.lexeme + "'";
        if (t.kind.equals("str")) return "the name " + t.lexeme;
        if (t.kind.equals("day")) return "the day '" + t.lexeme + "'";
        if (t.kind.equals("time")) return "the time " + t.lexeme;
        if (KW.contains(t.kind)) return "the keyword '" + t.lexeme + "'";
        return "'" + t.lexeme + "'";
    }

    private static final Map<String, String> NAMES = new HashMap<>();
    static {
        NAMES.put("id", "a subject name"); NAMES.put("str", "a quoted name"); NAMES.put("day", "a day (Mon, Tuesday ...)");
        NAMES.put("time", "a time (9, 9:30, 2pm)"); NAMES.put("$", "the end of the file");
    }

    public static String friendlyExpected(Set<String> set, String sym, Tok prev) {
        Set<String> s = new LinkedHashSet<>(set);
        List<String> out = new ArrayList<>();
        if (s.size() == 2 && s.contains("id") && s.contains("str") && prev != null && (prev.kind.equals("room") || prev.kind.equals("by")))
            return "a " + (prev.kind.equals("room") ? "room" : "teacher") + " name after '" + prev.lexeme + "' (a name made only of digits, or containing '-', must be written in quotes)";
        if (s.size() == 2 && s.contains("-") && s.contains("to")) return "'-' or 'to' between the start time and the end time";
        if (s.containsAll(Arrays.asList(STMT_START))) { s.removeAll(Arrays.asList(STMT_START)); out.add("a statement"); }
        else if (s.containsAll(Arrays.asList(ATTR_START))) { s.removeAll(Arrays.asList(ATTR_START)); out.add("another class detail (name, day, time, room or by)"); }
        for (String x : new ArrayList<>(s)) out.add(NAMES.containsKey(x) ? NAMES.get(x) : "'" + x + "'");
        if (out.isEmpty()) return "something else";
        if (out.size() == 1) return out.get(0);
        return String.join(", ", out.subList(0, out.size() - 1)) + " or " + out.get(out.size() - 1);
    }

    /** Syntax Directed Definition: one rule per production number P1-P18 */
    public static final Map<Integer, String> SDD = new LinkedHashMap<>();
    static {
        SDD.put(1, "Program.node = Program(StmtList.list)");
        SDD.put(2, "StmtList.list = [Stmt.node] + StmtList₁.list");
        SDD.put(3, "StmtList.list = [ ]");
        SDD.put(4, "Stmt.node = Slot([Attr.node] + AttrList.list)          ⟨ semantic phase checks: one subject, one day, one time ⟩");
        SDD.put(5, "Stmt.node = Free(day.value)");
        SDD.put(6, "Stmt.node = Clash()");
        SDD.put(7, "AttrList.list = [Attr.node] + AttrList₁.list");
        SDD.put(8, "AttrList.list = [ ]");
        SDD.put(9, "Attr.node = Subject(Name.text)");
        SDD.put(10, "Attr.node = Day(day.value)                              ⟨ day.value = 0..6 from the lexer: Mon / Monday → 0 ⟩");
        SDD.put(11, "Attr.node = Time(TimeRange.start, TimeRange.end)");
        SDD.put(12, "Attr.node = Room(Name.text)");
        SDD.put(13, "Attr.node = Teacher(Name.text)");
        SDD.put(14, "Name.text = id.lexeme");
        SDD.put(15, "Name.text = str.value                                    ⟨ text without the quotes ⟩");
        SDD.put(16, "TimeRange.start = time₁.minutes ;  TimeRange.end = time₂.minutes   ⟨ minutes after midnight: 9am → 540,  2:30pm → 870 ⟩");
        SDD.put(17, "RangeSep.sep = \"-\"");
        SDD.put(18, "RangeSep.sep = \"to\"");
    }
    public static final String SDD_NOTE =
        "Waqt has no operators, so there is no left-associativity problem to solve with inherited attributes. Every attribute is synthesized (computed from the children). " +
        "The only symbol that looks like an operator is the \"-\" in 9-10; it is a separator inside one TimeRange (not a minus: 9-10-11 is rejected), so nothing can group to the left or to the right. " +
        "The list rules (StmtList, AttrList) are right-recursive on purpose: left recursion (StmtList -> StmtList Stmt) cannot be used by a top-down parser. Because list concatenation is associative, grouping to the right gives the same list as grouping to the left.";

    public static final String[][] SEM_RULES = {
        {"SR1", "A class needs exactly one subject (a name or a \"quoted name\")."},
        {"SR2", "A class needs exactly one day. The same day written twice, or two different days, is an error."},
        {"SR3", "A class needs exactly one time range. Room and by may appear at most once each."},
        {"SR4", "Times must exist: minutes 00-59; without am/pm the hour is 0-23 (24:00 allowed as an end); with am/pm the hour is 1-12."},
        {"SR5", "A class must end after it starts (09:00-09:00 and 10:00-09:00 are errors)."},
        {"SR6", "Warning: two different classes on the same day that overlap in time are a clash (this warning looks at the whole program; the clash; statement only looks at the classes added before it)."},
        {"SR7", "Warning: the same class written twice is a duplicate (the optimizer removes it)."},
        {"SR8", "Warning: free <day> before any class was added for that day."}
    };

    public static String hhmm(int m) { return String.format("%02d:%02d", m / 60, m % 60); }
}
