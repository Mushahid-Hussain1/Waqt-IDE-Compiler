package waqt;

import java.util.*;

/** Phase 3: semantic analysis (class table, subject table, errors, warnings, duplicates, clashes). */
public final class Semantic {
    private Semantic() {}

    public static final class Warning { public String phase = "semantic"; public int line; public String msg; Warning(int l, String m) { line = l; msg = m; } }
    public static final class Slot {
        public String id, subject, dayName, room, teacher, written, duplicateOf;
        public int day, start, end, line; public Tok startTok, endTok;
    }
    public static final class ClashPair { public Slot a, b; public boolean sameRoom, sameTeacher; }
    public static final class SubjectRow { public String name; public int classes, minutes, line; public List<String> days = new ArrayList<>(), rooms = new ArrayList<>(), teachers = new ArrayList<>(); }
    public static final class Result {
        public List<Problem> errors = new ArrayList<>(); public List<Warning> warnings = new ArrayList<>();
        public List<Slot> slots = new ArrayList<>(); public Map<Ast.Stmt, Slot> slotOf = new IdentityHashMap<>();
        public List<SubjectRow> subjects = new ArrayList<>(); public List<ClashPair> clashes = new ArrayList<>();
    }

    private static String hhmm(int m) { return Lang.hhmm(m); }

    public static Result analyze(Ast.Program ast) {
        Result r = new Result();
        Map<String, Map<String, String>> canon = new HashMap<>();
        canon.put("subject", new HashMap<>()); canon.put("room", new HashMap<>()); canon.put("teacher", new HashMap<>());
        Set<Integer> seenDays = new HashSet<>();
        int count = 0;

        for (Ast.Stmt it : ast.items) {
            if (it.k.equals("Free")) {
                if (!seenDays.contains(it.idx)) r.warnings.add(new Warning(it.line, "free " + it.name + ": no class has been added for " + it.name + " before this line, so the whole day is free"));
                continue;
            }
            if (!it.k.equals("Slot")) continue;
            Map<String, List<Ast.Attr>> by = new LinkedHashMap<>();
            for (String k : new String[]{"subject", "day", "time", "room", "teacher"}) by.put(k, new ArrayList<>());
            for (Ast.Attr a : it.attrs) by.get(a.kind).add(a);
            boolean[] bad = {false};
            Ast.Attr lastA = it.attrs.get(it.attrs.size() - 1);
            Tok lastTok = lastA.endTok != null ? lastA.endTok : lastA.tok;
            boolean multiLine = lastTok.line != it.tok.line;
            String hint = multiLine ? " (this statement runs from line " + it.tok.line + " to line " + lastTok.line + ": did you forget a ';' at the end of an earlier line?)" : "";
            List<Ast.Attr> subj = by.get("subject"), days = by.get("day"), times = by.get("time"), rooms = by.get("room"), teachers = by.get("teacher");
            if (subj.isEmpty()) { E(r, it.tok, "This class has no subject name. Write a name such as Math or \"Data Structures\"", 0); bad[0] = true; }
            if (days.isEmpty()) { E(r, it.tok, "This class has no day. Add one of Mon, Tue, Wed, Thu, Fri, Sat, Sun", 0); bad[0] = true; }
            if (times.isEmpty()) { E(r, it.tok, "This class has no time range. Add a range like 9-10 or 9:30 to 10:45", 0); bad[0] = true; }
            List<String> dupK = new ArrayList<>();
            for (String k : new String[]{"subject", "day", "time"}) if (by.get(k).size() > 1) dupK.add(k);
            if (dupK.size() >= 2) {
                List<String> names = new ArrayList<>();
                for (String k : dupK) names.add(k.equals("time") ? "time range" : k);
                E(r, by.get(dupK.get(0)).get(1).tok, "This looks like two classes written without a ';' between them (more than one " + String.join(" and more than one ", names) + ")" + (!hint.isEmpty() ? hint : " - end each class with ';'"), 0);
                bad[0] = true;
            }
            if (dupK.size() < 2 && subj.size() > 1) {
                Ast.Attr a = subj.get(0), b = subj.get(1);
                E(r, b.tok, "Two subject names in one class ('" + a.text + "' and '" + b.text + "'). Write one class per statement, or put a name with spaces in quotes: \"Data Structures\"" + hint, 0); bad[0] = true;
            }
            if (dupK.size() < 2 && days.size() > 1) {
                Ast.Attr a = days.get(0), b = days.get(1);
                E(r, b.tok, a.idx == b.idx ? "The day is given twice ('" + a.tok.lexeme + "' and '" + b.tok.lexeme + "')" + hint : "Two different days in one class (" + a.name + " and " + b.name + "). Write one class per day" + hint, 0); bad[0] = true;
            }
            if (dupK.size() < 2 && times.size() > 1) {
                Ast.Attr a = times.get(0), b = times.get(1);
                E(r, b.startTok, "Two time ranges in one class (" + a.startTok.lexeme + "-" + a.endTok.lexeme + " and " + b.startTok.lexeme + "-" + b.endTok.lexeme + "). Write one class per time range" + hint, 0); bad[0] = true;
            }
            if (rooms.size() > 1) { E(r, rooms.get(1).kwTok, "room is given twice in one class" + hint, 0); bad[0] = true; }
            if (teachers.size() > 1) { E(r, teachers.get(1).kwTok, "by is given twice in one class" + hint, 0); bad[0] = true; }
            List<Ast.Attr> names = new ArrayList<>(subj); names.addAll(rooms); names.addAll(teachers);
            for (Ast.Attr a : names) if (a.text.trim().isEmpty()) { E(r, a.tok, "An empty name is not allowed", 0); bad[0] = true; }
            Integer tstart = null, tend = null;
            if (!times.isEmpty()) {
                Ast.Attr t = times.get(0);
                for (Tok tk : new Tok[]{t.startTok, t.endTok}) if (tk.time.minutes == null) { E(r, tk, "'" + tk.lexeme + "' is not a real time: " + tk.time.bad, 0); bad[0] = true; }
                if (t.startTok.time.minutes != null && t.endTok.time.minutes != null) {
                    tstart = t.startTok.time.minutes; tend = t.endTok.time.minutes;
                    if (t.startTok.time.ap == null && "pm".equals(t.endTok.time.ap) && t.startTok.time.h >= 1 && t.startTok.time.h <= 11 && tend > tstart && tend - tstart > 480 && tstart + 720 < tend)
                        r.warnings.add(new Warning(it.line, "'" + t.startTok.lexeme + "' has no am/pm, so it is read as " + hhmm(tstart) + " (24-hour clock) and the class lasts until " + hhmm(tend) + ". If you meant the afternoon, write " + t.startTok.lexeme + "pm-" + t.endTok.lexeme));
                    if (tend < tstart) { E(r, t.endTok, "The class ends before it starts (" + hhmm(tstart) + " to " + hhmm(tend) + ")", 0); bad[0] = true; }
                    else if (tend.equals(tstart)) { E(r, t.endTok, "The class has zero length (" + hhmm(tstart) + " to " + hhmm(tend) + ")", 0); bad[0] = true; }
                }
            }
            if (bad[0]) continue;
            Ast.Attr day = days.get(0);
            Slot s = new Slot();
            s.id = "S" + (++count); s.subject = canonOf(canon, "subject", subj.get(0).text); s.day = day.idx; s.dayName = day.name; s.start = tstart; s.end = tend;
            s.room = rooms.isEmpty() ? "-" : canonOf(canon, "room", rooms.get(0).text);
            s.teacher = teachers.isEmpty() ? "-" : canonOf(canon, "teacher", teachers.get(0).text);
            s.line = it.line; s.startTok = times.get(0).startTok; s.endTok = times.get(0).endTok;
            StringBuilder w = new StringBuilder(); for (Ast.Attr a : it.attrs) { if (w.length() > 0) w.append(' '); w.append(a.kind); }
            s.written = w.toString();
            r.slots.add(s); r.slotOf.put(it, s); seenDays.add(s.day);
        }

        // duplicates and clashes
        Map<String, Slot> seen = new HashMap<>(); List<Slot> unique = new ArrayList<>();
        for (Slot s : r.slots) {
            String k = key(s);
            if (seen.containsKey(k)) {
                Slot o = seen.get(k); s.duplicateOf = o.id;
                r.warnings.add(new Warning(s.line, s.subject + " " + s.dayName + " " + hhmm(s.start) + "-" + hhmm(s.end) + " repeats the class on line " + o.line + " (same subject, day, time, room, by): the optimizer removes it"));
            } else { seen.put(k, s); unique.add(s); }
        }
        for (int i = 0; i < unique.size(); i++) for (int j = i + 1; j < unique.size(); j++) {
            if (j == i + 1 && Thread.currentThread().isInterrupted()) throw new java.util.concurrent.CancellationException("stopped");
            Slot a = unique.get(i), b = unique.get(j);
            if (a.day == b.day && a.start < b.end && b.start < a.end) {
                boolean sameRoom = !a.room.equals("-") && a.room.toLowerCase(Locale.ROOT).equals(b.room.toLowerCase(Locale.ROOT)), sameTeacher = !a.teacher.equals("-") && a.teacher.toLowerCase(Locale.ROOT).equals(b.teacher.toLowerCase(Locale.ROOT));
                ClashPair c = new ClashPair(); c.a = a; c.b = b; c.sameRoom = sameRoom; c.sameTeacher = sameTeacher; r.clashes.add(c);
                if (r.clashes.size() == 201) r.warnings.add(new Warning(b.line, "More than 200 clashes: the rest are not listed here (the clash; statement still prints them, up to 500 lines)"));
                if (r.clashes.size() > 200) continue;
                r.warnings.add(new Warning(b.line, "Clash: " + a.subject + " (" + a.dayName + " " + hhmm(a.start) + "-" + hhmm(a.end) + ", line " + a.line + ") overlaps " + b.subject + " (" + hhmm(b.start) + "-" + hhmm(b.end) + ")" + (sameRoom ? ", same room " + a.room : "") + (sameTeacher ? ", same teacher " + a.teacher : "")));
            }
        }
        // subject table
        Map<String, Object[]> subjMap = new LinkedHashMap<>();
        for (Slot s : unique) {
            String k = s.subject.toLowerCase(Locale.ROOT);
            Object[] rec = subjMap.get(k);
            if (rec == null) { rec = new Object[]{s.subject, 0, 0, new TreeSet<Integer>(), new LinkedHashSet<String>(), new LinkedHashSet<String>(), s.line}; subjMap.put(k, rec); }
            rec[1] = (Integer) rec[1] + 1; rec[2] = (Integer) rec[2] + (s.end - s.start);
            @SuppressWarnings("unchecked") Set<Integer> ds = (Set<Integer>) rec[3]; ds.add(s.day);
            @SuppressWarnings("unchecked") Set<String> rs = (Set<String>) rec[4]; if (!s.room.equals("-")) rs.add(s.room);
            @SuppressWarnings("unchecked") Set<String> ts = (Set<String>) rec[5]; if (!s.teacher.equals("-")) ts.add(s.teacher);
        }
        for (Object[] rec : subjMap.values()) {
            SubjectRow sr = new SubjectRow(); sr.name = (String) rec[0]; sr.classes = (Integer) rec[1]; sr.minutes = (Integer) rec[2]; sr.line = (Integer) rec[6];
            @SuppressWarnings("unchecked") Set<Integer> ds = (Set<Integer>) rec[3]; for (int d : ds) sr.days.add(Lang.DAY_NAMES[d]);
            @SuppressWarnings("unchecked") Set<String> rs = (Set<String>) rec[4]; sr.rooms.addAll(rs);
            @SuppressWarnings("unchecked") Set<String> ts = (Set<String>) rec[5]; sr.teachers.addAll(ts);
            r.subjects.add(sr);
        }
        r.warnings.sort(Comparator.comparingInt(w -> w.line));
        return r;
    }

    private static String key(Slot s) {
        return s.subject.toLowerCase(Locale.ROOT) + "|" + s.day + "|" + s.start + "|" + s.end + "|" + s.room.toLowerCase(Locale.ROOT) + "|" + s.teacher.toLowerCase(Locale.ROOT);
    }
    private static String canonOf(Map<String, Map<String, String>> canon, String kind, String text) {
        String k = text.toLowerCase(Locale.ROOT);
        return canon.get(kind).computeIfAbsent(k, x -> text);
    }
    private static void E(Result r, Tok tok, String msg, int len) {
        Problem p = new Problem("semantic", tok.line, tok.col, len > 0 ? len : Math.max(1, tok.lexeme.length()), msg);
        p.start = tok.start; r.errors.add(p);
    }
}
