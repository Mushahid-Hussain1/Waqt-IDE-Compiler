package waqt.web;

import java.util.*;

/** A tiny JSON writer (no library needed): Map, List, String, Number, Boolean, null, int[] and String[]. */
public final class Json {
    private Json() {}

    public static String of(Object o) { StringBuilder sb = new StringBuilder(4096); write(sb, o); return sb.toString(); }

    /** build an ordered object:  obj("a", 1, "b", "x") */
    public static Map<String, Object> obj(Object... kv) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) m.put((String) kv[i], kv[i + 1]);
        return m;
    }

    @SuppressWarnings("unchecked")
    public static void write(StringBuilder sb, Object o) {
        if (o == null) { sb.append("null"); return; }
        if (o instanceof String) { str(sb, (String) o); return; }
        if (o instanceof Boolean) { sb.append(((Boolean) o) ? "true" : "false"); return; }
        if (o instanceof Double || o instanceof Float) {
            double d = ((Number) o).doubleValue();
            if (Double.isNaN(d) || Double.isInfinite(d)) sb.append("null"); else sb.append(d);
            return;
        }
        if (o instanceof Number) { sb.append(o.toString()); return; }
        if (o instanceof Map) {
            sb.append('{'); boolean first = true;
            for (Map.Entry<String, Object> e : ((Map<String, Object>) o).entrySet()) {
                if (!first) sb.append(','); first = false;
                str(sb, e.getKey()); sb.append(':'); write(sb, e.getValue());
            }
            sb.append('}'); return;
        }
        if (o instanceof Collection) {
            sb.append('['); boolean first = true;
            for (Object x : (Collection<Object>) o) { if (!first) sb.append(','); first = false; write(sb, x); }
            sb.append(']'); return;
        }
        if (o instanceof int[]) {
            int[] a = (int[]) o; sb.append('[');
            for (int i = 0; i < a.length; i++) { if (i > 0) sb.append(','); sb.append(a[i]); }
            sb.append(']'); return;
        }
        if (o instanceof String[]) { write(sb, Arrays.asList((Object[]) o)); return; }
        str(sb, String.valueOf(o));
    }

    public static void str(StringBuilder sb, String s) {
        sb.append('"');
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
                case ' ': sb.append("\\u2028"); break;
                case ' ': sb.append("\\u2029"); break;
                default:
                    if (c < 0x20) sb.append(String.format("\\u%04x", (int) c));
                    else if (Character.isSurrogate(c)) {
                        // a lone surrogate would produce invalid UTF-8: keep valid pairs, replace lone ones
                        if (Character.isHighSurrogate(c) && i + 1 < s.length() && Character.isLowSurrogate(s.charAt(i + 1))) { sb.append(c).append(s.charAt(++i)); }
                        else sb.append("\\ufffd");
                    } else sb.append(c);
            }
        }
        sb.append('"');
    }
}
