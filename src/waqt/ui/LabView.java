package waqt.ui;

import waqt.*;
import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.List;

/** Parser generator lab: paste any grammar, analyse it, fix it automatically, test the generated LL(1) parser. */
public final class LabView extends View {
    private static final class Preset { final String name, start, sample; final java.util.function.Supplier<String> text; Preset(String n, String s, java.util.function.Supplier<String> t, String sample) { name = n; start = s; text = t; this.sample = sample; } @Override public String toString() { return name; } }
    private static final Preset[] PRESETS = {
        new Preset("Waqt FIRST DRAFT (left recursive, not LL(1)) - use the fix buttons", "Program", () -> GrammarData.DRAFT_TEXT, "id day time - time ;"),
        new Preset("Waqt FINAL grammar (18 rules, LL(1))", "Program", () -> GrammarData.GRAMMAR_TEXT, "id day time - time room id ; free day ; clash ;"),
        new Preset("Waqt part: TimeRange (needs left factoring)", "TimeRange", () -> "TimeRange -> time - time | time to time", "time to time"),
        new Preset("Ambiguous expressions  E → E + E | E * E", "E", () -> "E -> E + E | E * E | ( E ) | id", "id + id * id"),
        new Preset("Layered expressions (left-recursive, unambiguous)", "E", () -> "E -> E + T | T\nT -> T * F | F\nF -> ( E ) | id", "id + id * id"),
        new Preset("Dangling else", "S", () -> "S -> if E then S | if E then S else S | a\nE -> b", "if b then if b then a else a"),
        new Preset("Indirect left recursion", "S", () -> "S -> A a | b\nA -> A c | S d | eps", "b a"),
        new Preset("Already LL(1): balanced brackets", "S", () -> "S -> ( S ) S | eps", "( ( ) ) ( )")};

    private static int presetIdx = 0; private static String gText = null, gStart = null, sample = null;
    private JTextArea area; private JTextField startF, inputF; private JPanel out, parseOut; private JComboBox<Preset> combo;
    private Grammar.Model lastModel; private final Map<String, Grammar.Transform> tx = new HashMap<>();
    private boolean loading;

    @Override public String id() { return "lab"; }
    @Override public String title() { return "Lab"; }
    @Override public String group() { return "tool"; }

    @Override public void refresh() {
        if (gText == null) { Preset p = PRESETS[presetIdx]; gText = p.text.get(); gStart = p.start; sample = p.sample; }
        Ui.Page p = Ui.page();
        p.add(Ui.h1("Lab · parser generator"));
        p.add(Ui.lead("Paste any grammar (A -> x y | z, use eps for ε). The tool computes FIRST / FOLLOW, builds the LL(1) table, finds left recursion, common prefixes and ambiguity, and can fix the grammar automatically. Then it runs the generated table-driven parser on a token string you type."));
        p.add(Ui.gap(8));

        combo = new JComboBox<>(PRESETS); combo.setSelectedIndex(presetIdx); Ui.styleCombo(combo); combo.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
        startF = new JTextField(gStart, 8); startF.setFont(Ui.mono(12.5f)); Ui.styleField(startF); startF.setMaximumSize(new Dimension(120, 30));
        JPanel top = new JPanel(new BorderLayout(8, 0)) { @Override public Dimension getMaximumSize() { return new Dimension(Integer.MAX_VALUE, getPreferredSize().height); } };
        top.setOpaque(false); top.setAlignmentX(Component.LEFT_ALIGNMENT); top.add(combo, BorderLayout.CENTER);
        JPanel st = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0)); st.setOpaque(false); st.add(Ui.label("start symbol", Font.PLAIN, 12.5f, Ui.muted)); st.add(startF); top.add(st, BorderLayout.EAST);
        p.add(top); p.add(Ui.gap(8));

        area = new JTextArea(gText, 11, 40); area.setFont(Ui.mono(13f)); area.setBackground(Ui.panel); area.setForeground(Ui.text); area.setCaretColor(Ui.accent); area.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10)); area.setTabSize(2);
        JScrollPane sp = Ui.scroll(area); sp.setBorder(BorderFactory.createLineBorder(Ui.border)); sp.setAlignmentX(Component.LEFT_ALIGNMENT); sp.setPreferredSize(new Dimension(300, 230)); sp.setMaximumSize(new Dimension(Integer.MAX_VALUE, 230));
        p.add(sp); p.add(Ui.gap(8));
        out = Ui.col(); parseOut = Ui.col();

        p.add(Ui.wrap(Ui.button("Analyze", Ui.PRIMARY, () -> report(model(), null)), Ui.button("Remove left recursion", Ui.SECONDARY, this::doLR), Ui.button("Left factor", Ui.SECONDARY, this::doLF),
            Ui.button("Check ambiguity", Ui.SECONDARY, this::doAmb), Ui.button("Save LL(1) table (.csv)", Ui.GHOST, this::saveCsv)));
        p.add(Ui.h2("Test the generated parser"));
        inputF = new JTextField(sample, 30); inputF.setFont(Ui.mono(13f)); Ui.styleField(inputF); inputF.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));
        JPanel pr = new JPanel(new BorderLayout(8, 0)) { @Override public Dimension getMaximumSize() { return new Dimension(Integer.MAX_VALUE, getPreferredSize().height); } };
        pr.setOpaque(false); pr.setAlignmentX(Component.LEFT_ALIGNMENT); pr.add(inputF, BorderLayout.CENTER); pr.add(Ui.button("Parse", Ui.PRIMARY, this::doParse), BorderLayout.EAST);
        p.add(pr); p.add(Ui.small("terminals separated by spaces")); p.add(Ui.gap(8));
        p.add(parseOut);
        p.add(Ui.h2("Analysis"));
        p.add(out);

        combo.addActionListener(e -> {
            if (loading) return; Preset pp = (Preset) combo.getSelectedItem(); presetIdx = combo.getSelectedIndex(); gText = pp.text.get(); gStart = pp.start; sample = pp.sample;
            area.setText(gText); startF.setText(gStart); inputF.setText(sample); parseOut.removeAll(); parseOut.revalidate(); report(model(), null);
        });
        setContent(Ui.scrollPage(p));
        report(model(), null);
    }

    private Grammar.Model model() { gText = area.getText(); gStart = startF.getText().trim(); sample = inputF.getText(); return Grammar.build(gText, gStart.isEmpty() ? null : gStart); }
    private static String chipText(Collection<String> c) { return String.join("  ", c); }

    private void report(Grammar.Model m, JComponent extra) {
        out.removeAll();
        if (m.empty) {
            Ui.Card c = Ui.card(Ui.label("Cannot read the grammar", Font.BOLD, 14f, Ui.err)); c.tint(Ui.errSoft, Ui.err);
            for (Grammar.GErr e : m.errors) c.add(Ui.para("line " + e.line + ": " + e.msg)); out.add(c); out.revalidate(); out.repaint(); return;
        }
        lastModel = m;
        out.add(Ui.wrap(Ui.stat("" + m.prods.size(), "productions"), Ui.stat("" + m.nts.size(), "non-terminals"), Ui.stat("" + m.cells, "table cells"), Ui.stat(m.isLL1 ? "LL(1)" : "not LL(1)", m.conflicts.size() + " conflicts")));
        out.add(Ui.gap(8));
        Ui.Card c = Ui.card();
        StringBuilder lr = new StringBuilder(); for (Grammar.LeftRec x : m.leftRec) { if (lr.length() > 0) lr.append("\n"); lr.append(String.join(" => ", x.cycle)).append(x.immediate ? "  (immediate)" : "  (indirect)"); }
        c.add(AnalyzerView.check(m.leftRec.isEmpty(), "Left recursion", m.leftRec.isEmpty() ? "none" : lr.toString()));
        StringBuilder pf = new StringBuilder(); for (Grammar.PrefixIssue x : m.prefixIssues) { if (pf.length() > 0) pf.append("\n"); pf.append(x.nt + ": rules "); for (int i = 0; i < x.prods.size(); i++) pf.append(i > 0 ? ", " : "").append("P").append(x.prods.get(i)); pf.append(" all start with " + x.symbol); }
        c.add(AnalyzerView.check(m.prefixIssues.isEmpty(), "Common prefixes (left factoring)", m.prefixIssues.isEmpty() ? "none" : pf.toString()));
        StringBuilder cf = new StringBuilder(); int k = 0; for (Grammar.Conflict x : m.conflicts) { if (k++ >= 12) break; if (cf.length() > 0) cf.append("\n"); cf.append("[" + x.nt + "][" + x.term + "] = "); for (int i = 0; i < x.prods.size(); i++) cf.append(i > 0 ? " / " : "").append("P").append(x.prods.get(i)); }
        c.add(AnalyzerView.check(m.conflicts.isEmpty(), "Table conflicts (non-determinism)", m.conflicts.isEmpty() ? "none: one production per cell" : cf.toString()));
        c.add(AnalyzerView.check(m.isLL1, "Ambiguity", m.isLL1 ? "not ambiguous: every LL(1) grammar has exactly one parse tree per sentence" : "not LL(1), so ambiguity is possible: press “Check ambiguity”"));
        out.add(c);
        if (extra != null) { out.add(Ui.gap(8)); out.add(extra); }

        out.add(Ui.h2("FIRST / FOLLOW"));
        Object[][] ff = new Object[m.nts.size()][]; for (int i = 0; i < ff.length; i++) { String nt = m.nts.get(i); ff[i] = new Object[]{nt, m.nullable.contains(nt) ? "yes" : "", chipText(m.first.get(nt)), chipText(m.follow.get(nt))}; }
        out.add(Ui.tableBox(new String[]{"Non-terminal", "ε?", "FIRST", "FOLLOW"}, ff, 120, 50, 250, 250));
        if (m.nts.size() <= 40) {
            out.add(Ui.h2("LL(1) table"));
            List<String> cols = new ArrayList<>(); cols.add(""); cols.addAll(m.termsAll);
            Object[][] rows = new Object[m.nts.size()][cols.size()];
            for (int i = 0; i < rows.length; i++) { rows[i][0] = m.nts.get(i); for (int j = 0; j < m.termsAll.size(); j++) { List<Integer> ids = m.table.get(m.nts.get(i)).get(m.termsAll.get(j)); StringBuilder sb = new StringBuilder(); if (ids != null) for (int id : ids) { if (sb.length() > 0) sb.append('/'); sb.append('P').append(id); } rows[i][j + 1] = sb.toString(); } }
            JTable t = Ui.table(cols.toArray(new String[0]), rows); t.setAutoResizeMode(JTable.AUTO_RESIZE_OFF); t.setRowHeight(28);
            t.getColumnModel().getColumn(0).setPreferredWidth(110); for (int j = 1; j < cols.size(); j++) t.getColumnModel().getColumn(j).setPreferredWidth(Math.max(54, 12 + 8 * cols.get(j).length()));
            t.setDefaultRenderer(Object.class, new javax.swing.table.DefaultTableCellRenderer() {
                @Override public Component getTableCellRendererComponent(JTable tb, Object v, boolean s, boolean f, int r, int c2) {
                    JLabel l = (JLabel) super.getTableCellRendererComponent(tb, v, false, false, r, c2); l.setOpaque(true); String sv = String.valueOf(v);
                    l.setHorizontalAlignment(c2 == 0 ? SwingConstants.LEFT : SwingConstants.CENTER); l.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 1, Ui.border)); l.setFont(c2 == 0 ? Ui.sans(Font.BOLD, 12.5f) : Ui.mono(Font.BOLD, 12f));
                    if (c2 == 0) { l.setBackground(Ui.panel2); l.setForeground(Ui.accent); } else if (sv.contains("/")) { l.setBackground(Ui.errSoft); l.setForeground(Ui.err); } else if (!sv.isEmpty()) { l.setBackground(Ui.accentSoft); l.setForeground(Ui.accent); } else { l.setBackground(Ui.panel); l.setForeground(Ui.muted); }
                    return l;
                }
            });
            JScrollPane tsp = Ui.scroll(t); tsp.setBorder(BorderFactory.createLineBorder(Ui.border)); tsp.setAlignmentX(Component.LEFT_ALIGNMENT); int h = Math.min(360, 32 + 28 * rows.length + 14); tsp.setPreferredSize(new Dimension(300, h)); tsp.setMaximumSize(new Dimension(Integer.MAX_VALUE, h)); tsp.getViewport().setBackground(Ui.panel);
            out.add(tsp); out.add(Ui.gap(6));
            StringBuilder ps = new StringBuilder(); int n = 0; for (Grammar.Prod pr : m.prods) { if (n++ >= 60) break; ps.append("P").append(pr.id).append(":  ").append(pr.text()).append("\n"); }
            out.add(Ui.codeBox(ps.toString().trim()));
        }
        out.revalidate(); out.repaint();
    }

    private JComponent transformBlock(String title, Grammar.Transform res, String kind) {
        Grammar.Model after = Grammar.build(res.text, lastModel != null ? lastModel.start : null); boolean ok = !after.empty && after.isLL1;
        Ui.Card c = Ui.card(Ui.label(title, Font.BOLD, 14f, Ui.accent), Ui.gap(4)); c.tint(Ui.accentSoft, Ui.accent);
        if (res.log.isEmpty()) c.add(Ui.lead("Nothing to change.")); else for (String l : res.log) c.add(Ui.para(l));
        c.add(Ui.gap(6)); c.add(Ui.codeBox(res.text.trim())); c.add(Ui.gap(8));
        List<Component> row = new ArrayList<>(); row.add(Ui.chip("after: " + (after.empty ? "unreadable" : ok ? "LL(1): yes" : "still not LL(1): " + after.conflicts.size() + " conflict(s)"), ok ? Ui.OK : Ui.ERR));
        if (!after.empty && !after.leftRec.isEmpty()) row.add(Ui.chip("left recursion remains", Ui.ERR));
        row.add(Ui.button("Use this grammar as input", Ui.PRIMARY, () -> { area.setText(res.text); report(model(), null); ses.toast("Grammar replaced"); }));
        c.add(Ui.wrap(row.toArray(new Component[0])));
        if (!ok && !after.empty && after.leftRec.isEmpty() && after.prefixIssues.isEmpty()) { c.add(Ui.gap(4)); c.add(Ui.lead("No left recursion and no common prefix are left, but conflicts remain: the grammar is ambiguous or has a redundant alternative (for example a list written L → L x | x | ε). Left-recursion removal and left factoring cannot fix that; the grammar writer must remove it by hand.")); }
        return c;
    }
    private void doLR() { Grammar.Model m = model(); if (m.empty) { report(m, null); return; } Grammar.Transform r = Grammar.removeLeftRecursion(m); tx.put("lr", r); report(m, transformBlock("After removing left recursion", r, "lr")); }
    private void doLF() { Grammar.Model m = model(); if (m.empty) { report(m, null); return; } Grammar.Transform r = Grammar.leftFactor(m); tx.put("lf", r); report(m, transformBlock("After left factoring", r, "lf")); }

    private void doAmb() {
        Grammar.Model m = model(); if (m.empty) { report(m, null); return; }
        long t0 = System.nanoTime(); Grammar.Ambiguity a = Grammar.ambiguityCheck(m, 9, 120000, 60); double dt = (System.nanoTime() - t0) / 1e6; Ui.Card c;
        if (a.witness != null) {
            c = Ui.card(Ui.label("Ambiguous!", Font.BOLD, 14f, Ui.err), Ui.gap(4), Ui.para("The sentence “" + a.witness.text + "” has " + a.witness.trees + " different parse trees (two leftmost derivations below)."));
            c.tint(Ui.errSoft, Ui.err); int i = 1;
            for (List<String> d : a.witness.derivations) { c.add(Ui.gap(6)); c.add(Ui.label("Derivation " + i++, Font.BOLD, 13f, Ui.text)); c.add(Ui.codeBox(String.join("\n=> ", d))); }
        } else {
            c = Ui.card(Ui.label("No ambiguity found", Font.BOLD, 14f, a.truncated ? Ui.warn : Ui.accent), Ui.gap(4), Ui.para("Among " + a.strings + " sentences of up to " + a.maxLen + " terminals (" + String.format(Locale.ROOT, "%.0f", dt) + " ms)" + (a.truncated ? " - the search was cut off for size" : "") + ". A bounded search can find ambiguity but cannot prove its absence; LL(1) is the proof."));
            c.tint(a.truncated ? Ui.warnSoft : Ui.accentSoft, a.truncated ? Ui.warn : Ui.accent);
        }
        report(m, c);
    }

    private void doParse() {
        Grammar.Model m = model(); report(m, null); parseOut.removeAll();
        if (m.empty) return;
        if (!m.leftRec.isEmpty()) {
            StringBuilder nts = new StringBuilder(); for (Grammar.LeftRec x : m.leftRec) { if (nts.length() > 0) nts.append(", "); nts.append(x.nt); }
            Ui.Card c = Ui.card(Ui.label("Not parsed: this grammar is left-recursive", Font.BOLD, 14f, Ui.err), Ui.gap(4), Ui.para("(" + nts + "). A top-down parser would expand it forever. Press “Remove left recursion”, then “Use this grammar as input”.")); c.tint(Ui.errSoft, Ui.err);
            parseOut.add(c); parseOut.revalidate(); parseOut.repaint(); return;
        }
        List<Tok> toks = new ArrayList<>(); int col = 1;
        for (String w : inputF.getText().trim().split("\\s+")) { if (w.isEmpty()) continue; Tok t = new Tok(); t.kind = w; t.lexeme = w; t.line = 1; t.col = col++; toks.add(t); }
        Tok end = new Tok(); end.kind = "$"; end.lexeme = ""; end.line = 1; end.col = col; toks.add(end);
        List<String> bad = new ArrayList<>(); for (Tok t : toks) if (!t.kind.equals("$") && !m.terms.contains(t.kind)) bad.add(t.kind);
        LL1.Opts o = new LL1.Opts(); o.recover = false; o.describe = t -> t.kind.equals("$") ? "end of input" : "'" + t.kind + "'";
        LL1.Result res = LL1.parse(m, toks, o);
        boolean acc = res.accepted && res.errors.isEmpty();
        Ui.Card rc = Ui.card(Ui.iconRow(acc ? "check" : "cross", acc ? "ACCEPTED" : "REJECTED", 15f, acc ? Ui.ok : Ui.err)); rc.tint(acc ? Ui.okSoft : Ui.errSoft, acc ? Ui.ok : Ui.err);
        if (!res.errors.isEmpty()) rc.add(Ui.para(res.errors.get(0).msg));
        if (!bad.isEmpty()) rc.add(Ui.lead("Unknown terminal(s): " + String.join(", ", bad) + ". The grammar's terminals are: " + String.join(" ", m.terms)));
        parseOut.add(rc); parseOut.add(Ui.gap(8));
        int shown = Math.min(400, res.steps.size()); Object[][] rows = new Object[shown][];
        for (int i = 0; i < shown; i++) { LL1.Step s = res.steps.get(i); String act = s.act.t.equals("expand") ? m.prods.get(s.act.prod - 1).text() : s.act.t.equals("match") ? "match " + s.la : s.act.t.equals("accept") ? "ACCEPT" : s.act.msg != null ? s.act.msg : s.act.t; rows[i] = new Object[]{s.n, String.join(" ", s.stack), s.la, act}; }
        JTable t = Ui.table(new String[]{"#", "Stack (top first)", "Lookahead", "Action"}, rows); Ui.widths(t, 40, 260, 80, 260);
        JScrollPane sp = Ui.scroll(t); sp.setBorder(BorderFactory.createLineBorder(Ui.border)); sp.setAlignmentX(Component.LEFT_ALIGNMENT); sp.setPreferredSize(new Dimension(300, 260)); sp.setMaximumSize(new Dimension(Integer.MAX_VALUE, 260)); sp.getViewport().setBackground(Ui.panel);
        parseOut.add(Ui.label("Steps", Font.BOLD, 13.5f, Ui.text)); parseOut.add(Ui.gap(4)); parseOut.add(sp); parseOut.add(Ui.gap(8));
        StringBuilder tree = new StringBuilder(); drawTree(res.root, "", true, true, tree, new int[]{0});
        parseOut.add(Ui.label("Parse tree", Font.BOLD, 13.5f, Ui.text)); parseOut.add(Ui.gap(4)); parseOut.add(Ui.codeBox(tree.toString().trim()));
        parseOut.revalidate(); parseOut.repaint();
    }
    private void drawTree(LL1.Node n, String prefix, boolean last, boolean root, StringBuilder sb, int[] count) {
        if (count[0]++ > 600) { if (count[0] == 602) sb.append(prefix).append("…\n"); return; }
        sb.append(root ? "" : prefix + (last ? "└─ " : "├─ ")).append(n.sym).append('\n');
        String np = root ? "" : prefix + (last ? "   " : "│  ");
        for (int i = 0; i < n.children.size(); i++) drawTree(n.children.get(i), np, i == n.children.size() - 1, false, sb, count);
    }

    private void saveCsv() {
        Grammar.Model m = model(); if (m.empty) return;
        JFileChooser fc = new JFileChooser(); fc.setSelectedFile(new File("ll1_table.csv")); if (fc.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        StringBuilder sb = new StringBuilder("nonterminal"); for (String t : m.termsAll) sb.append(',').append(csv(t)); sb.append('\n');
        for (String nt : m.nts) { sb.append(csv(nt)); for (String t : m.termsAll) { List<Integer> ids = m.table.get(nt).get(t); StringBuilder c = new StringBuilder(); if (ids != null) for (int id : ids) { if (c.length() > 0) c.append(" / "); c.append(m.prods.get(id - 1).text()); } sb.append(',').append(csv(c.toString())); } sb.append('\n'); }
        try { Files.writeString(fc.getSelectedFile().toPath(), sb.toString(), StandardCharsets.UTF_8); ses.toast("Saved " + fc.getSelectedFile().getName()); } catch (Exception e) { ses.toast("Could not save: " + e.getMessage()); }
    }
    private static String csv(String s) { return s.contains(",") || s.contains("\"") || s.contains("\n") ? "\"" + s.replace("\"", "\"\"") + "\"" : s; }
}
