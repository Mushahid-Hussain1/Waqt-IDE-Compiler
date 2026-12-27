package waqt;

import java.util.*;
import java.util.regex.*;

/** Grammar toolkit: read a grammar, FIRST/FOLLOW, LL(1) table, left recursion, left factoring, ambiguity search. */
public final class Grammar {
    private Grammar() {}
    public static final String EPS = "ε";

    public static final class Prod {
        public int id; public String lhs; public List<String> rhs; public String family; public int line;
        public List<String> director; public boolean nullable;
        public String text() { return lhs + " → " + (rhs.isEmpty() ? EPS : String.join(" ", rhs)); }
    }
    public static final class Conflict { public String nt, term; public List<Integer> prods; }
    public static final class LeftRec { public String nt; public List<String> cycle; public boolean immediate; }
    public static final class PrefixIssue { public String nt, symbol; public List<Integer> prods; }
    public static final class GErr { public int line; public String msg; GErr(int l, String m) { line = l; msg = m; } }
    public static final class Raw { public List<Prod> prods = new ArrayList<>(); public List<String> nts = new ArrayList<>(), terms = new ArrayList<>(); public String start; public List<GErr> errors = new ArrayList<>(); }
    public static final class SeqFirst { public Set<String> set = new LinkedHashSet<>(); public boolean nullable; }

    public static final class Model {
        public List<Prod> prods = new ArrayList<>();
        public List<String> nts = new ArrayList<>(), terms = new ArrayList<>(), termsAll = new ArrayList<>();
        public String start;
        public Map<String, List<Prod>> byLhs = new LinkedHashMap<>();
        public Set<String> isNT = new HashSet<>();
        public Set<String> nullable = new LinkedHashSet<>();
        public Map<String, Set<String>> first = new LinkedHashMap<>(), follow = new LinkedHashMap<>();
        public Map<String, Map<String, List<Integer>>> table = new LinkedHashMap<>();
        public List<Conflict> conflicts = new ArrayList<>();
        public List<LeftRec> leftRec = new ArrayList<>();
        public List<PrefixIssue> prefixIssues = new ArrayList<>();
        public List<GErr> errors = new ArrayList<>();
        public boolean isLL1, empty;
        public int cells;
        public SeqFirst firstSeq(List<String> seq) {
            SeqFirst r = new SeqFirst();
            for (String s : seq) {
                if (isNT.contains(s)) { r.set.addAll(first.get(s)); if (!nullable.contains(s)) { r.nullable = false; return r; } }
                else { r.set.add(s); r.nullable = false; return r; }
            }
            r.nullable = true; return r;
        }
        public Prod cellProd(String nt, String t) {
            Map<String, List<Integer>> row = table.get(nt);
            List<Integer> ids = row == null ? null : row.get(t);
            return ids == null ? null : prods.get(ids.get(0) - 1);
        }
    }

    /* ---------- 1. read a grammar from text ---------- */
    private static final Pattern RULE = Pattern.compile("^(\\S+)\\s*(?:->|→|::=)\\s*(.*)$");
    private static final Set<String> EPS_WORDS = new HashSet<>(Arrays.asList("eps", "ε", "epsilon", "λ", "lambda"));

    public static Raw parseGrammarText(String text, String startHint) {
        Raw g = new Raw();
        String family = "", cur = null;
        String[] lines = text.split("\r?\n", -1);
        for (int li = 0; li < lines.length; li++) {
            String line = lines[li].trim();
            if (line.isEmpty() || line.startsWith("//")) continue;
            if (line.charAt(0) == '#') { family = line.replaceFirst("^#+\\s*", ""); continue; }
            String lhs, rest;
            if (line.charAt(0) == '|') {
                if (cur == null) { g.errors.add(new GErr(li + 1, "A line starting with '|' needs a rule above it")); continue; }
                lhs = cur; rest = line.substring(1);
            } else {
                Matcher m = RULE.matcher(line);
                if (!m.matches()) { g.errors.add(new GErr(li + 1, "Expected   Name -> symbols ...")); continue; }
                lhs = m.group(1); rest = m.group(2); cur = lhs;
            }
            List<String> alt = new ArrayList<>();
            String r = rest.trim();
            List<String> toks = new ArrayList<>();
            if (!r.isEmpty()) for (String t : r.split("\\s+")) if (!t.isEmpty()) toks.add(t);
            for (String tok : toks) {
                if (tok.equals("|")) { flush(g, lhs, alt, family, li + 1); alt = new ArrayList<>(); } else alt.add(tok);
            }
            flush(g, lhs, alt, family, li + 1);
        }
        for (Prod p : g.prods) if (!g.nts.contains(p.lhs)) g.nts.add(p.lhs);
        Set<String> isNT = new HashSet<>(g.nts);
        for (Prod p : g.prods) for (String s : p.rhs) if (!isNT.contains(s) && !g.terms.contains(s)) g.terms.add(s);
        g.start = startHint != null && isNT.contains(startHint) ? startHint : (g.nts.isEmpty() ? null : g.nts.get(0));
        if (g.prods.isEmpty()) g.errors.add(new GErr(1, "The grammar is empty"));
        return g;
    }
    private static void flush(Raw g, String lhs, List<String> alt, String family, int line) {
        List<String> a = new ArrayList<>();
        for (String s : alt) if (!EPS_WORDS.contains(s)) a.add(s);
        Prod p = new Prod(); p.id = g.prods.size() + 1; p.lhs = lhs; p.rhs = a; p.family = family; p.line = line;
        g.prods.add(p);
    }

    /* ---------- 2. analysis ---------- */
    public static Model analyze(Raw g) {
        Model m = new Model();
        m.prods = g.prods; m.nts = g.nts; m.terms = g.terms; m.start = g.start; m.errors = g.errors;
        m.isNT = new HashSet<>(g.nts);
        m.termsAll = new ArrayList<>(g.terms); m.termsAll.add("$");
        for (String n : g.nts) { m.byLhs.put(n, new ArrayList<>()); m.first.put(n, new LinkedHashSet<>()); m.follow.put(n, new LinkedHashSet<>()); m.table.put(n, new LinkedHashMap<>()); }
        for (Prod p : g.prods) m.byLhs.get(p.lhs).add(p);

        boolean ch = true;
        while (ch) {
            ch = false;
            for (Prod p : g.prods) {
                if (!m.nullable.contains(p.lhs) && allNullable(p.rhs, m.nullable)) { m.nullable.add(p.lhs); ch = true; }
            }
        }
        ch = true;
        while (ch) {
            ch = false;
            for (Prod p : g.prods) {
                Set<String> f = m.first.get(p.lhs);
                for (String s : p.rhs) {
                    if (m.isNT.contains(s)) {
                        for (String t : new ArrayList<>(m.first.get(s))) if (f.add(t)) ch = true;
                        if (!m.nullable.contains(s)) break;
                    } else { if (f.add(s)) ch = true; break; }
                }
            }
        }
        m.follow.get(m.start).add("$");
        ch = true;
        while (ch) {
            ch = false;
            for (Prod p : g.prods)
                for (int i = 0; i < p.rhs.size(); i++) {
                    String s = p.rhs.get(i);
                    if (!m.isNT.contains(s)) continue;
                    SeqFirst r = m.firstSeq(p.rhs.subList(i + 1, p.rhs.size()));
                    Set<String> f = m.follow.get(s);
                    for (String t : r.set) if (f.add(t)) ch = true;
                    if (r.nullable) for (String t : new ArrayList<>(m.follow.get(p.lhs))) if (f.add(t)) ch = true;
                }
        }
        for (Prod p : g.prods) {
            SeqFirst r = m.firstSeq(p.rhs);
            Set<String> dir = new LinkedHashSet<>(r.set);
            if (r.nullable) dir.addAll(m.follow.get(p.lhs));
            p.director = new ArrayList<>();
            for (String t : m.termsAll) if (dir.contains(t)) p.director.add(t);
            p.nullable = r.nullable;
            for (String t : dir) m.table.get(p.lhs).computeIfAbsent(t, k -> new ArrayList<>()).add(p.id);
        }
        for (Map.Entry<String, Map<String, List<Integer>>> e : m.table.entrySet())
            for (Map.Entry<String, List<Integer>> c : e.getValue().entrySet()) {
                m.cells++;
                if (c.getValue().size() > 1) { Conflict k = new Conflict(); k.nt = e.getKey(); k.term = c.getKey(); k.prods = new ArrayList<>(c.getValue()); m.conflicts.add(k); }
            }

        // left recursion
        Map<String, Set<String>> edges = new LinkedHashMap<>();
        for (String n : g.nts) edges.put(n, new LinkedHashSet<>());
        for (Prod p : g.prods)
            for (String s : p.rhs) {
                if (m.isNT.contains(s)) edges.get(p.lhs).add(s);
                if (!(m.isNT.contains(s) && m.nullable.contains(s))) break;
            }
        for (String a : g.nts) {
            Map<String, String> prev = new LinkedHashMap<>();
            ArrayDeque<String> q = new ArrayDeque<>();
            for (String b : edges.get(a)) { prev.put(b, a); q.add(b); }
            boolean found = false;
            while (!q.isEmpty() && !found) {
                String x = q.poll();
                if (x.equals(a)) { found = true; break; }
                for (String y : edges.get(x)) if (!prev.containsKey(y)) { prev.put(y, x); q.add(y); }
            }
            if (found) {
                LinkedList<String> path = new LinkedList<>(); path.add(a); String x = a;
                do { x = prev.get(x); path.addFirst(x); } while (!x.equals(a) && path.size() < 50);
                LeftRec lr = new LeftRec(); lr.nt = a; lr.cycle = new ArrayList<>(path); lr.immediate = path.size() == 2;
                m.leftRec.add(lr);
            }
        }
        // common prefixes
        for (String nt : g.nts) {
            Map<String, List<Integer>> groups = new LinkedHashMap<>();
            for (Prod p : m.byLhs.get(nt)) if (!p.rhs.isEmpty()) groups.computeIfAbsent(p.rhs.get(0), k -> new ArrayList<>()).add(p.id);
            for (Map.Entry<String, List<Integer>> e : groups.entrySet())
                if (e.getValue().size() > 1) { PrefixIssue pi = new PrefixIssue(); pi.nt = nt; pi.symbol = e.getKey(); pi.prods = e.getValue(); m.prefixIssues.add(pi); }
        }
        m.isLL1 = m.conflicts.isEmpty();
        return m;
    }
    private static boolean allNullable(List<String> rhs, Set<String> nullable) {
        for (String s : rhs) if (!nullable.contains(s)) return false;
        return true;
    }

    public static Model build(String text, String start) {
        Raw g = parseGrammarText(text, start);
        if (!g.errors.isEmpty() && g.prods.isEmpty()) {
            Model m = new Model(); m.empty = true; m.errors = g.errors; m.termsAll.add("$"); return m;
        }
        return analyze(g);
    }

    /* ---------- 3. transformations ---------- */
    public static final class Transform {
        public Map<String, List<List<String>>> rules; public List<String> order, log = new ArrayList<>(); public String text;
    }
    private static Map<String, List<List<String>>> rulesOf(Model m) {
        Map<String, List<List<String>>> rules = new LinkedHashMap<>();
        for (String n : m.nts) { List<List<String>> alts = new ArrayList<>(); for (Prod p : m.byLhs.get(n)) alts.add(new ArrayList<>(p.rhs)); rules.put(n, alts); }
        return rules;
    }
    public static String rulesToText(Map<String, List<List<String>>> rules, List<String> order) {
        List<String> lines = new ArrayList<>();
        for (String nt : order) {
            List<List<String>> alts = rules.get(nt);
            String pad = nt.length() < 14 ? " ".repeat(14 - nt.length()) : " ";
            for (int i = 0; i < alts.size(); i++) {
                List<String> a = alts.get(i);
                String rhs = a.isEmpty() ? "eps" : String.join(" ", a);
                lines.add(i == 0 ? nt + pad + "-> " + rhs : " ".repeat(Math.max(nt.length(), 14)) + " |  " + rhs);
            }
        }
        return String.join("\n", lines);
    }
    private static String fresh(String base, Set<String> used) { String n = base; while (used.contains(n)) n += "'"; used.add(n); return n; }
    private static List<String> cat(List<String> a, List<String> b) { List<String> r = new ArrayList<>(a); r.addAll(b); return r; }

    public static Transform removeLeftRecursion(Model model) {
        Map<String, List<List<String>>> rules = rulesOf(model);
        List<String> order = new ArrayList<>(model.nts), out = new ArrayList<>();
        Transform tr = new Transform();
        Set<String> used = new HashSet<>(model.nts); used.addAll(model.terms);
        for (int i = 0; i < order.size(); i++) {
            String Ai = order.get(i);
            for (int j = 0; j < i; j++) {
                String Aj = order.get(j);
                List<List<String>> next = new ArrayList<>();
                for (List<String> alt : rules.get(Ai)) {
                    if (!alt.isEmpty() && alt.get(0).equals(Aj)) {
                        for (List<String> ajalt : rules.get(Aj)) next.add(cat(ajalt, alt.subList(1, alt.size())));
                        tr.log.add("Indirect: substituted " + Aj + " inside " + Ai + " → " + String.join(" ", alt));
                    } else next.add(alt);
                }
                rules.put(Ai, next);
            }
            List<List<String>> alts = rules.get(Ai), rec = new ArrayList<>(), non = new ArrayList<>();
            for (List<String> a : alts) {
                if (!a.isEmpty() && a.get(0).equals(Ai) && a.size() > 1) rec.add(a);
                if (a.isEmpty() || !a.get(0).equals(Ai)) non.add(a);
            }
            out.add(Ai);
            if (!rec.isEmpty()) {
                String Ap = fresh(Ai + "'", used);
                List<List<String>> src = non.isEmpty() ? List.of(new ArrayList<String>()) : non, nr = new ArrayList<>();
                for (List<String> b : src) nr.add(cat(b, List.of(Ap)));
                rules.put(Ai, nr);
                List<List<String>> pr = new ArrayList<>();
                for (List<String> a : rec) pr.add(cat(a.subList(1, a.size()), List.of(Ap)));
                pr.add(new ArrayList<>());
                rules.put(Ap, pr);
                out.add(Ap);
                StringBuilder alpha = new StringBuilder(), beta = new StringBuilder();
                for (int k = 0; k < rec.size(); k++) { if (k > 0) alpha.append(" | "); alpha.append(String.join(" ", rec.get(k).subList(1, rec.get(k).size()))); }
                for (int k = 0; k < non.size(); k++) { if (k > 0) beta.append(" | "); beta.append(non.get(k).isEmpty() ? "ε" : String.join(" ", non.get(k))); }
                tr.log.add("Immediate: " + Ai + " → " + Ai + " α | β   became   " + Ai + " → β " + Ap + ",  " + Ap + " → α " + Ap + " | ε   (α = " + alpha + " ; β = " + beta + ")");
            }
        }
        tr.rules = rules; tr.order = out; tr.text = rulesToText(rules, out);
        return tr;
    }

    public static Transform leftFactor(String text) { return leftFactor(build(text, null)); }
    public static Transform leftFactor(Model model) {
        Map<String, List<List<String>>> rules = rulesOf(model);
        List<String> order = new ArrayList<>(model.nts);
        Transform tr = new Transform();
        Set<String> used = new HashSet<>(model.nts); used.addAll(model.terms);
        for (int guard = 0; guard < 200; guard++) {
            boolean changed = false;
            for (String nt : new ArrayList<>(order)) {
                List<List<String>> alts = rules.get(nt);
                Map<String, List<Integer>> groups = new LinkedHashMap<>();
                for (int i = 0; i < alts.size(); i++) if (!alts.get(i).isEmpty()) groups.computeIfAbsent(alts.get(i).get(0), k -> new ArrayList<>()).add(i);
                List<Integer> g = null;
                for (List<Integer> v : groups.values()) if (v.size() > 1) { g = v; break; }
                if (g == null) continue;
                List<List<String>> grp = new ArrayList<>();
                for (int i : g) grp.add(alts.get(i));
                List<String> lcp = new ArrayList<>(grp.get(0));
                for (List<String> a : grp) {
                    int k = 0; while (k < lcp.size() && k < a.size() && lcp.get(k).equals(a.get(k))) k++;
                    lcp = new ArrayList<>(lcp.subList(0, k));
                }
                String Np = fresh(nt + "'", used);
                List<List<String>> rest = new ArrayList<>();
                for (int i = 0; i < alts.size(); i++) if (!g.contains(i)) rest.add(alts.get(i));
                rest.add(cat(lcp, List.of(Np)));
                rules.put(nt, rest);
                List<List<String>> np = new ArrayList<>();
                for (List<String> a : grp) np.add(new ArrayList<>(a.subList(lcp.size(), a.size())));
                rules.put(Np, np);
                order.add(order.indexOf(nt) + 1, Np);
                tr.log.add("Factored common prefix \"" + String.join(" ", lcp) + "\" of " + nt + " (" + grp.size() + " alternatives) into new rule " + Np);
                changed = true; break;
            }
            if (!changed) break;
        }
        tr.rules = rules; tr.order = order; tr.text = rulesToText(rules, order);
        return tr;
    }

    /* ---------- 4. bounded ambiguity test ---------- */
    public static final class Witness { public String text; public int trees; public List<List<String>> derivations = new ArrayList<>(); public List<List<Integer>> paths = new ArrayList<>(); }
    public static final class Ambiguity { public int strings, count, maxLen; public boolean truncated; public Witness witness; }
    private static final class Form { List<String> form; int n; List<List<Integer>> paths = new ArrayList<>(); }

    public static Ambiguity ambiguityCheck(Model model, int maxLen, int maxForms, int maxLevels) {
        Map<String, Double> minY = new HashMap<>();
        for (String n : model.nts) minY.put(n, Double.POSITIVE_INFINITY);
        boolean ch = true;
        while (ch) {
            ch = false;
            for (Prod p : model.prods) {
                double s = 0;
                for (String x : p.rhs) s += model.isNT.contains(x) ? minY.get(x) : 1;
                if (s < minY.get(p.lhs)) { minY.put(p.lhs, s); ch = true; }
            }
        }
        Map<String, Form> level = new LinkedHashMap<>();
        Form f0 = new Form(); f0.form = new ArrayList<>(List.of(model.start)); f0.n = 1; f0.paths.add(new ArrayList<>());
        level.put(String.join("\u0001", f0.form), f0);
        Map<String, Form> found = new LinkedHashMap<>();
        boolean truncated = false; int formsSeen = 0;
        for (int lv = 0; lv < maxLevels && !level.isEmpty(); lv++) {
            Map<String, Form> next = new LinkedHashMap<>();
            for (Form e : level.values()) {
                int idx = -1;
                for (int i = 0; i < e.form.size(); i++) if (model.isNT.contains(e.form.get(i))) { idx = i; break; }
                if (idx < 0) {
                    String s = String.join(" ", e.form);
                    Form f = found.computeIfAbsent(s, k -> { Form z = new Form(); z.n = 0; return z; });
                    f.n += e.n;
                    for (List<Integer> p : e.paths) if (f.paths.size() < 2) f.paths.add(p);
                    continue;
                }
                for (Prod p : model.byLhs.get(e.form.get(idx))) {
                    List<String> nf = new ArrayList<>(e.form.subList(0, idx)); nf.addAll(p.rhs); nf.addAll(e.form.subList(idx + 1, e.form.size()));
                    double ml = 0;
                    for (String s : nf) ml += model.isNT.contains(s) ? minY.get(s) : 1;
                    if (ml > maxLen) continue;
                    String k = String.join("\u0001", nf);
                    Form t = next.get(k);
                    if (t == null) { t = new Form(); t.form = nf; t.n = 0; next.put(k, t); }
                    t.n += e.n;
                    for (List<Integer> pp : e.paths) if (t.paths.size() < 2) { List<Integer> np = new ArrayList<>(pp); np.add(p.id); t.paths.add(np); }
                }
            }
            formsSeen += next.size();
            if (formsSeen > maxForms) { truncated = true; break; }
            level = next;
        }
        List<Map.Entry<String, Form>> amb = new ArrayList<>();
        for (Map.Entry<String, Form> e : found.entrySet()) if (e.getValue().n > 1) amb.add(e);
        amb.sort(Comparator.comparingInt(e -> e.getKey().isEmpty() ? 1 : e.getKey().split(" ").length));
        Ambiguity a = new Ambiguity(); a.strings = found.size(); a.truncated = truncated; a.maxLen = maxLen; a.count = amb.size();
        if (!amb.isEmpty()) {
            Witness w = new Witness(); Map.Entry<String, Form> e = amb.get(0);
            w.text = e.getKey(); w.trees = e.getValue().n;
            for (List<Integer> path : e.getValue().paths) {
                List<String> form = new ArrayList<>(List.of(model.start)), steps = new ArrayList<>(); steps.add(String.join(" ", form));
                for (int id : path) {
                    Prod p = model.prods.get(id - 1);
                    int i = 0; while (i < form.size() && !model.isNT.contains(form.get(i))) i++;
                    List<String> nf = new ArrayList<>(form.subList(0, i)); nf.addAll(p.rhs); nf.addAll(form.subList(i + 1, form.size()));
                    form = nf; steps.add(form.isEmpty() ? EPS : String.join(" ", form));
                }
                w.derivations.add(steps); w.paths.add(path);
            }
            a.witness = w;
        }
        return a;
    }
}
