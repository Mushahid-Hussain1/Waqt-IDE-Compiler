package waqt;

import java.util.*;

/** Phase 1: lexical analysis. Recognises names, "quoted names", days, times (9, 9:30, 9am, 2:30pm), - to ; and keywords. */
public final class Lexer {
    public static final class Result {
        public final List<Tok> tokens = new ArrayList<>();
        public final List<Problem> errors = new ArrayList<>();
        public final List<int[]> comments = new ArrayList<>();   // {start, end, line}
    }

    static boolean isDigit(char c) { return c >= '0' && c <= '9'; }
    static boolean isAlpha(char c) { return (c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z') || c == '_'; }
    static boolean isWord(char c) { return isAlpha(c) || isDigit(c); }
    static String pad2(long x) { return x < 10 ? "0" + x : String.valueOf(x); }

    /** value of a time token: minutes after midnight, or the reason why it is not a real time */
    static Tok.TimeVal timeValue(long h, int m, String ap, String digits) {
        Tok.TimeVal t = new Tok.TimeVal(); t.h = h; t.m = m; t.ap = ap;
        if (m > 59) { t.bad = "minutes must be 00-59 (found " + m + ")"; return t; }
        if (ap != null) {
            if (h < 1 || h > 12) { t.bad = "with " + ap + " the hour must be 1-12 (found " + hourText(h, digits) + ")"; return t; }
            t.minutes = (int) ((h % 12) * 60 + m + (ap.equals("pm") ? 720 : 0));
            return t;
        }
        if (h > 24 || (h == 24 && m > 0)) {
            String found = h > 99999 ? "a huge hour" : h >= 100 ? String.valueOf(h) : h + ":" + pad2(m);
            String more = (h >= 100 && h <= 2400 && h % 100 < 60) ? ". Did you mean " + (h / 100) + ":" + pad2(h % 100) + "?" : "";
            t.bad = "the hour must be 0-23, or exactly 24:00 (found " + found + ")" + more;
            return t;
        }
        t.minutes = (int) (h * 60 + m);
        return t;
    }

    static String stripZeros(String d) { int k = 0; while (k < d.length() - 1 && d.charAt(k) == '0') k++; return d.substring(k); }
    static long parseHour(String digits) {
        String d = stripZeros(digits);
        if (d.length() > 15) return 1_000_000_000_000_000L;
        return Long.parseLong(d);
    }
    /** the hour as JavaScript would print it (very long numbers become a double) */
    static String hourText(long h, String digits) {
        String d = stripZeros(digits);
        if (d.length() <= 15) return String.valueOf(h);
        double dv = Double.parseDouble(d);
        if (Double.isInfinite(dv)) return "an enormous number";   // 309+ digits: a double overflows (was a crash)
        java.math.BigDecimal bd = new java.math.BigDecimal(Double.toString(dv)).stripTrailingZeros();
        String ds = bd.unscaledValue().toString(); int k = ds.length(), n = k - bd.scale();
        if (n <= 21) return n >= k ? ds + "0".repeat(n - k) : ds;
        return ds.charAt(0) + (k > 1 ? "." + ds.substring(1) : "") + "e+" + (n - 1);
    }

    public static Result lex(String src) {
        final Result res = new Result();
        final int n = src.length();
        int i = 0, line = 1, lineStart = 0;
        while (i < n) {
            char c = src.charAt(i);
            if (c == '\n') { i++; line++; lineStart = i; continue; }
            if (c == '\r') { i++; if (i >= n || src.charAt(i) != '\n') { line++; lineStart = i; } continue; }
            if (c == ' ' || c == '\t' || c == ' ' || c == '﻿' || c == '​') { i++; continue; }
            if (c == '/' && i + 1 < n && src.charAt(i + 1) == '/') {
                int j = i; while (j < n && src.charAt(j) != '\n' && src.charAt(j) != '\r') j++;
                res.comments.add(new int[]{i, j, line}); i = j; continue;
            }
            if (c == '/' && i + 1 < n && src.charAt(i + 1) == '*') {
                int j = src.indexOf("*/", i + 2); j = j < 0 ? n : j + 2;
                err(res, line, lineStart, "/* ... */ comments are not supported. A comment starts with // and runs to the end of the line", i, j - i);
                for (int q = i; q < j; q++) if (src.charAt(q) == '\n') { line++; lineStart = q + 1; }
                i = j; continue;
            }
            if (c == '"') {
                int j = i + 1; while (j < n && src.charAt(j) != '"' && src.charAt(j) != '\n') j++;
                if (j >= n || src.charAt(j) != '"') { err(res, line, lineStart, "Unterminated name: the closing \" is missing", i, j - i); i = j; continue; }
                Tok t = push(res, "str", src.substring(i, j + 1), i, line, lineStart, "text");
                t.strValue = src.substring(i + 1, j); i = j + 1; continue;
            }
            if (isDigit(c)) {
                int j = i; while (j < n && isDigit(src.charAt(j))) j++;
                final int hEnd = j;
                long h = parseHour(src.substring(i, j));
                int m = 0;
                if (j < n && src.charAt(j) == ':') {
                    if (isDigit(at(src, j + 1)) && isDigit(at(src, j + 2)) && !isDigit(at(src, j + 3))) { m = Integer.parseInt(src.substring(j + 1, j + 3)); j += 3; }
                    else {
                        int k = j + 1; while (k < n && isDigit(src.charAt(k))) k++;
                        String hh = src.substring(i, j);
                        err(res, line, lineStart, "Minutes need exactly two digits, like " + hh + ":05 or " + hh + ":30", i, k - i);
                        Tok t = push(res, "time", src.substring(i, k), i, line, lineStart, "time");
                        t.time = badTime(h, 0, "minutes need exactly two digits"); i = k; continue;
                    }
                }
                String ap = null;
                String rest = src.substring(j, Math.min(n, j + 2)).toLowerCase(Locale.ROOT);
                if ((rest.equals("am") || rest.equals("pm")) && !isWord(at(src, j + 2))) { ap = rest; j += 2; }
                else if (isAlpha(at(src, j))) {
                    int k = j; while (k < n && isWord(src.charAt(k))) k++;
                    err(res, line, lineStart, "'" + src.substring(i, k) + "' is not a time. A time looks like 9, 9:30, 9am or 2:30pm", i, k - i);
                    Tok t = push(res, "time", src.substring(i, k), i, line, lineStart, "time");
                    t.time = badTime(h, m, "not a time"); i = k; continue;
                }
                Tok t = push(res, "time", src.substring(i, j), i, line, lineStart, "time");
                t.time = timeValue(h, m, ap, src.substring(i, hEnd));
                i = j; continue;
            }
            if (isAlpha(c)) {
                int j = i; while (j < n && isWord(src.charAt(j))) j++;
                String w = src.substring(i, j), lw = w.toLowerCase(Locale.ROOT);
                if (Lang.KW.contains(lw)) push(res, lw, w, i, line, lineStart, "keyword");
                else if (Lang.DAYS.containsKey(lw)) {
                    Tok t = push(res, "day", w, i, line, lineStart, "day");
                    int d = Lang.DAYS.get(lw); t.day = new Tok.DayVal(d, Lang.DAY_NAMES[d]);
                } else push(res, "id", w, i, line, lineStart, "identifier");
                i = j; continue;
            }
            if (c == '-' || c == '–' || c == '—') { push(res, "-", String.valueOf(c), i, line, lineStart, "separator"); i++; continue; }
            if (c == ';') { push(res, ";", ";", i, line, lineStart, "delimiter"); i++; continue; }
            err(res, line, lineStart, "Unexpected character '" + c + "'", i, 1);
            i++;
        }
        Tok eof = new Tok(); eof.kind = "$"; eof.lexeme = ""; eof.line = line; eof.col = i - lineStart + 1; eof.start = n; eof.end = n; eof.cat = "eof";
        res.tokens.add(eof);
        return res;
    }

    private static char at(String s, int i) { return i < s.length() ? s.charAt(i) : '\0'; }

    private static Tok.TimeVal badTime(long h, int m, String why) {
        Tok.TimeVal v = new Tok.TimeVal(); v.h = h; v.m = m; v.ap = null; v.minutes = null; v.bad = why; return v;
    }

    private static Tok push(Result res, String kind, String lexeme, int start, int line, int lineStart, String cat) {
        Tok t = new Tok(); t.kind = kind; t.lexeme = lexeme; t.line = line; t.col = start - lineStart + 1;
        t.start = start; t.end = start + lexeme.length(); t.cat = cat;
        res.tokens.add(t); return t;
    }

    private static void err(Result res, int line, int lineStart, String msg, int start, int len) {
        Problem p = new Problem("lexical", line, start - lineStart + 1, len <= 0 ? 1 : len, msg);
        p.start = start; res.errors.add(p);
    }
}
