package waqt;

import java.util.*;
import java.util.function.Function;

/** Phase 2: the table-driven, non-recursive LL(1) predictive parser (explicit stack, panic-mode error recovery). */
public final class LL1 {
    private LL1() {}

    public static final class Node {
        public int id; public String sym; public List<Node> children = new ArrayList<>();
        public Integer prod; public Tok tok; public boolean isTerm, isEps, isEnd, err; public int step;
        public List<Tok> skipped;
        public Node(int id, String sym, boolean isTerm) { this.id = id; this.sym = sym; this.isTerm = isTerm; }
    }
    public static final class Act {
        public String t; public Tok tok; public int prod, count; public String msg;
        Act(String t) { this.t = t; }
    }
    public static final class Step { public int n, pos; public List<String> stack; public String la; public Act act; }

    public interface Expected { String text(Set<String> set, String sym, Tok prev); }

    public static final class Opts {
        public Set<String> sync = new HashSet<>(), quietEnd = new HashSet<>(List.of(";")), dropAt = new HashSet<>();
        public boolean recover = true;
        public Function<Tok, String> describe = t -> t.kind.equals("$") ? "end of input" : "'" + t.lexeme + "'";
        public Expected expected = (set, sym, prev) -> { List<String> l = new ArrayList<>(); for (String x : set) l.add("'" + x + "'"); return String.join(", ", l); };
        public int maxSteps = 0, maxStack = 0;
    }
    public static final class Result {
        public Node root; public List<Step> steps = new ArrayList<>(); public List<Problem> errors = new ArrayList<>(); public boolean accepted;
    }

    public static Result parse(Grammar.Model model, List<Tok> tokens, Opts opts) {
        if (opts == null) opts = new Opts();
        final boolean recover = opts.recover;
        Result res = new Result();
        int[] nid = {0};
        Node rootNode = new Node(nid[0]++, model.start, false);
        Deque<Node> stack = new ArrayDeque<>();      // top = first
        Node endMark = new Node(nid[0]++, "$", true); endMark.isEnd = true;
        stack.push(endMark); stack.push(rootNode);
        int pos = 0, quietUntil = 0, n = 0;
        int MAXSTEPS = opts.maxSteps > 0 ? opts.maxSteps : Math.max(60000, 40 * tokens.size() + 1000);
        int STACKMAX = opts.maxStack > 0 ? opts.maxStack : 100 + 4 * tokens.size();

        while (!stack.isEmpty() && n < MAXSTEPS) {
            Node top = stack.peek();
            Tok la = tokens.get(pos);
            n++;
            List<String> snap = new ArrayList<>(stack.size());
            for (Node x : stack) snap.add(x.sym);                // top first
            int len = la.lexeme == null || la.lexeme.isEmpty() ? 1 : la.lexeme.length();
            if (top.isEnd) {
                if (la.kind.equals("$")) { res.steps.add(step(n, snap, pos, la.kind, new Act("accept"))); stack.pop(); break; }
                String msg = "Unexpected " + opts.describe.apply(la) + " after the end of the program";
                if (pos >= quietUntil) { res.errors.add(problem(la, len, msg, null)); quietUntil = pos + 6; }
                Act a = new Act("error"); a.msg = msg;
                res.steps.add(step(n, snap, pos, la.kind, a));
                if (!recover) break;
                if (rootNode.skipped == null) rootNode.skipped = new ArrayList<>();
                rootNode.skipped.add(la);
                pos++; continue;
            }
            if (top.isTerm) {
                if (top.sym.equals(la.kind)) {
                    top.tok = la; top.step = n; stack.pop();
                    Act a = new Act("match"); a.tok = la;
                    res.steps.add(step(n, snap, pos, la.kind, a));
                    if (!la.kind.equals("$")) pos++;
                    if (opts.quietEnd.contains(top.sym)) quietUntil = 0;
                } else {
                    String msg = "Expected " + opts.expected.text(new LinkedHashSet<>(List.of(top.sym)), top.sym, null) + " but found " + opts.describe.apply(la);
                    if (pos >= quietUntil) { res.errors.add(problem(la, len, msg, List.of(top.sym))); quietUntil = pos + 6; }
                    Act a = new Act("error"); a.msg = msg;
                    res.steps.add(step(n, snap, pos, la.kind, a));
                    if (!recover) break;
                    top.err = true; stack.pop();
                }
                continue;
            }
            Map<String, List<Integer>> row = model.table.get(top.sym);
            List<Integer> ids = row == null ? null : row.get(la.kind);
            if (ids != null) {
                Grammar.Prod p = model.prods.get(ids.get(0) - 1);
                top.prod = p.id; top.step = n; stack.pop();
                Act a = new Act("expand"); a.prod = p.id;
                res.steps.add(step(n, snap, pos, la.kind, a));
                if (p.rhs.isEmpty()) { Node e = new Node(nid[0]++, Grammar.EPS, true); e.isEps = true; e.step = n; top.children.add(e); }
                else {
                    for (String s : p.rhs) top.children.add(new Node(nid[0]++, s, !model.isNT.contains(s)));
                    for (int i = top.children.size() - 1; i >= 0; i--) stack.push(top.children.get(i));
                    if (stack.size() > STACKMAX) {
                        res.errors.add(problem(la, 1, "The stack keeps growing (" + stack.size() + " symbols): this grammar is left-recursive, so a top-down parser expands it forever", new ArrayList<>()));
                        break;
                    }
                }
            } else {
                Set<String> exp = stackExpected(model, stack);
                Tok prevTok = pos > 0 ? tokens.get(pos - 1) : null;
                String msg = "Expected " + opts.expected.text(exp, top.sym, prevTok) + " but found " + opts.describe.apply(la);
                if (pos >= quietUntil) { res.errors.add(problem(la, len, msg, new ArrayList<>(exp))); quietUntil = pos + 6; }
                Act a = new Act("error"); a.msg = msg;
                res.steps.add(step(n, snap, pos, la.kind, a));
                if (!recover) break;
                int pos0 = pos;
                // panic mode: skip until a safe token
                Set<String> stop = new HashSet<>(opts.sync);
                Set<String> f = model.follow.get(top.sym); if (f != null) stop.addAll(f);
                if (row != null) stop.addAll(row.keySet());
                stop.add("$");
                int sk = 0;
                while (!stop.contains(tokens.get(pos).kind)) { pos++; sk++; }
                if (sk > 0) { if (top.skipped == null) top.skipped = new ArrayList<>(); top.skipped.addAll(tokens.subList(pos0, pos)); }
                if (sk > 0) { Act s = new Act("skip"); s.count = sk; res.steps.add(step(++n, snap, pos, tokens.get(pos).kind, s)); }
                if (row != null && row.containsKey(tokens.get(pos).kind)) continue;
                if (sk == 0 && opts.dropAt.contains(top.sym) && !tokens.get(pos).kind.equals("$")) {
                    Act s = new Act("skip"); s.count = 1;
                    res.steps.add(step(++n, snap, pos, tokens.get(pos).kind, s));
                    if (top.skipped == null) top.skipped = new ArrayList<>();
                    top.skipped.add(tokens.get(pos)); pos++; continue;
                }
                top.err = true; stack.pop();
            }
        }
        if (!stack.isEmpty() && n >= MAXSTEPS)
            res.errors.add(problem(tokens.get(pos), 1, "The parser gave up after " + MAXSTEPS + " steps: the program is too large to analyse", new ArrayList<>()));
        res.root = rootNode;
        res.accepted = res.errors.isEmpty() && !res.steps.isEmpty() && res.steps.get(res.steps.size() - 1).act.t.equals("accept");
        return res;
    }

    private static Step step(int n, List<String> stack, int pos, String la, Act act) {
        Step s = new Step(); s.n = n; s.stack = stack; s.pos = pos; s.la = la; s.act = act; return s;
    }
    private static Problem problem(Tok la, int len, String msg, List<String> expected) {
        Problem p = new Problem("syntax", la.line, la.col, len, msg); p.expected = expected; p.start = la.start; return p;
    }
    private static Set<String> stackExpected(Grammar.Model model, Deque<Node> stack) {
        Set<String> set = new LinkedHashSet<>();
        for (Node x : stack) {
            if (x.isEnd) { set.add("$"); break; }
            if (x.isTerm) { set.add(x.sym); break; }
            set.addAll(model.first.get(x.sym));
            if (!model.nullable.contains(x.sym)) break;
        }
        return set;
    }
}
