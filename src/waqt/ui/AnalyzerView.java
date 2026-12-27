package waqt.ui;

import waqt.*;
import javax.swing.*;
import java.awt.*;
import java.util.*;
import java.util.List;

/** Two reports: how big this program is, and the formal checks of the grammar. */
public final class AnalyzerView extends View {
    @Override public String id() { return "analyzer"; }
    @Override public String title() { return "Analyzer"; }
    @Override public String group() { return "tool"; }

    @Override public void refresh() {
        WaqtCompiler.Result r = res(); Grammar.Model m = WaqtCompiler.model();
        Ui.Page p = Ui.page();
        p.add(Ui.h1("Analyzer"));
        p.add(Ui.lead("Two reports: how big and how expensive this program is, and the formal checks of the grammar."));
        if (r != null) {
            String[] lines = r.source.split("\n", -1); int code = 0, comments = 0;
            for (String l : lines) { String t = l.trim(); if (t.isEmpty()) continue; if (t.startsWith("//")) comments++; else code++; }
            List<Tok> toks = new ArrayList<>(); Set<String> ids = new HashSet<>(); for (Tok t : r.lex.tokens) if (!t.kind.equals("$")) { toks.add(t); if (t.kind.equals("id")) ids.add(t.lexeme); }
            int[] cd = new int[2]; count(r.parse.root, 1, cd); int maxStack = 0; for (LL1.Step s : r.parse.steps) maxStack = Math.max(maxStack, s.stack.size());
            p.add(Ui.h2("This program"));
            p.add(Ui.wrap(Ui.stat("" + code, "code lines"), Ui.stat("" + comments, "comment lines"), Ui.stat("" + toks.size(), "tokens"), Ui.stat("" + ids.size(), "distinct names"),
                Ui.stat("" + r.parse.steps.size(), "parser steps"), Ui.stat("" + maxStack, "max stack depth"), Ui.stat("" + cd[0], "parse-tree nodes"), Ui.stat("" + cd[1], "parse-tree depth")));
            p.add(Ui.gap(8));
            if (r.ast != null) {
                Map<String, Integer> c = new LinkedHashMap<>(); for (String k : new String[]{"Slot", "Free", "Clash", "Subject", "Day", "Time", "Room", "Teacher"}) c.put(k, 0);
                for (Ast.Stmt s : r.ast.items) { c.merge(s.k, 1, Integer::sum); if (s.k.equals("Slot")) for (Ast.Attr a : s.attrs) c.merge(Character.toUpperCase(a.kind.charAt(0)) + a.kind.substring(1), 1, Integer::sum); }
                StringBuilder a = new StringBuilder(), b = new StringBuilder();
                for (String k : new String[]{"Slot", "Free", "Clash"}) a.append(a.length() > 0 ? "   ·   " : "").append(k).append(' ').append(c.get(k));
                for (String k : new String[]{"Subject", "Day", "Time", "Room", "Teacher"}) b.append(b.length() > 0 ? "   ·   " : "").append(k).append(' ').append(c.get(k));
                JPanel two = new JPanel(new GridLayout(1, 2, 12, 0)) { @Override public Dimension getMaximumSize() { return new Dimension(Integer.MAX_VALUE, getPreferredSize().height); } }; two.setOpaque(false); two.setAlignmentX(Component.LEFT_ALIGNMENT);
                two.add(Ui.card(Ui.label("Statements", Font.BOLD, 13.5f, Ui.text), Ui.gap(6), Ui.para(a.toString())));
                two.add(Ui.card(Ui.label("Class details", Font.BOLD, 13.5f, Ui.text), Ui.gap(6), Ui.para(b.toString()))); p.add(two); p.add(Ui.gap(8));
            }
            double tot = 0; for (double v : r.timings.values()) tot += v; if (tot <= 0) tot = 1;
            Ui.Card tc = Ui.card(Ui.label(String.format(Locale.ROOT, "Time spent in each phase   (%.2f ms in total)", tot), Font.BOLD, 13.5f, Ui.text), Ui.gap(8));
            final double total = tot;
            for (Map.Entry<String, Double> e : r.timings.entrySet()) tc.add(bar(e.getKey(), e.getValue(), total));
            p.add(tc);
        }
        p.add(Ui.h2("Grammar checks (official Waqt grammar)"));
        Ui.Card gc = Ui.card();
        for (Tests.Check c : Tests.grammarChecks()) gc.add(check(c.status.equals("pass"), c.name, c.detail));
        p.add(gc); p.add(Ui.gap(10));
        List<Component> nl = new ArrayList<>(); for (String x : m.nullable) nl.add(Ui.chip(x, Ui.ACCENT));
        JPanel two = new JPanel(new GridLayout(1, 2, 12, 0)) { @Override public Dimension getMaximumSize() { return new Dimension(Integer.MAX_VALUE, getPreferredSize().height); } }; two.setOpaque(false); two.setAlignmentX(Component.LEFT_ALIGNMENT);
        two.add(Ui.card(Ui.label("Nullable non-terminals (can derive ε)", Font.BOLD, 13.5f, Ui.text), Ui.gap(6), Ui.wrap(nl.toArray(new Component[0]))));
        two.add(Ui.card(Ui.label("Left recursion detector", Font.BOLD, 13.5f, Ui.text), Ui.gap(4), Ui.lead("Builds the relation “A can start with B” (looking through ε-able symbols) and searches for a cycle A => ... => A. Result: " + (m.leftRec.isEmpty() ? "no cycle" : m.leftRec.size() + " cycle(s)") + " in " + m.nts.size() + " non-terminals. Open the Lab with a left-recursive grammar to see a positive result.")));
        p.add(two);
        setContent(Ui.scrollPage(p));
    }

    private static void count(LL1.Node n, int d, int[] out) { out[0]++; out[1] = Math.max(out[1], d); for (LL1.Node c : n.children) count(c, d + 1, out); }

    static JComponent check(boolean ok, String name, String detail) {
        JPanel row = new JPanel(new BorderLayout(10, 0)); row.setOpaque(false); row.setAlignmentX(Component.LEFT_ALIGNMENT); row.setBorder(BorderFactory.createEmptyBorder(5, 0, 5, 0));
        JComponent mark = Ui.mark(ok ? "check" : "cross", ok ? Ui.ok : Ui.err);
        JPanel body = Ui.col(); body.add(Ui.label(name, Font.BOLD, 13.5f, Ui.text)); body.add(Ui.lead(detail));
        JPanel mk = new JPanel(new BorderLayout()); mk.setOpaque(false); mk.add(mark, BorderLayout.NORTH); row.add(mk, BorderLayout.WEST); row.add(body, BorderLayout.CENTER); return row;
    }
    private JComponent bar(String name, double v, double tot) {
        JComponent c = new JComponent() {
            @Override public Dimension getPreferredSize() { return new Dimension(300, 24); }
            @Override public Dimension getMaximumSize() { return new Dimension(Integer.MAX_VALUE, 24); }
            @Override protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create(); Ui.quality(g); g.setFont(Ui.sans(Font.PLAIN, 12.5f)); g.setColor(Ui.text); g.drawString(name, 0, 16);
                int x0 = 90, x1 = getWidth() - 80; g.setColor(Ui.panel2); g.fillRoundRect(x0, 6, x1 - x0, 12, 12, 12);
                g.setColor(Ui.accent); g.fillRoundRect(x0, 6, (int) Math.max(4, (x1 - x0) * v / tot), 12, 12, 12);
                g.setColor(Ui.muted); g.setFont(Ui.mono(11.5f)); String s = String.format(Locale.ROOT, "%.2f ms", v); g.drawString(s, getWidth() - g.getFontMetrics().stringWidth(s), 16); g.dispose();
            }
        };
        c.setAlignmentX(Component.LEFT_ALIGNMENT); return c;
    }
}
