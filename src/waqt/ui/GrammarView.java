package waqt.ui;

import waqt.*;
import javax.swing.*;
import javax.swing.table.*;
import java.awt.*;
import java.util.*;
import java.util.List;

/** Phase 2: the grammar, the parser that was chosen and why, the checklist, FIRST/FOLLOW. */
public final class GrammarView extends View {
    @Override public String id() { return "grammar"; }
    @Override public String title() { return "Grammar"; }
    @Override public String phase() { return "parser"; }

    @Override public void refresh() {
        Grammar.Model m = WaqtCompiler.model(); Vx.Usage us = Vx.usage(res()); LL1.Step cs = Vx.curStep(ses);
        int curProd = cs != null && cs.act.t.equals("expand") ? cs.act.prod : -1;
        Ui.Page p = Ui.page();
        p.add(Ui.h1("Phase 2 · The grammar"));
        p.add(Ui.lead("A context-free grammar with " + m.prods.size() + " productions. It is written so that a predictive LL(1) parser can read it with one token of lookahead and never guess, never backtrack."));
        p.add(Ui.gap(8));

        Ui.Card parser = Ui.card(Ui.label("Parser used: LL(1) table-driven predictive parser", Font.BOLD, 15f, Ui.accent), Ui.gap(4),
            Ui.para("Non-recursive. An explicit stack holds the symbols still to be matched. At each step the parser looks at the top of the stack and the next token: a non-terminal is replaced using the cell of the LL(1) table, a terminal is matched and consumed. Left-to-right input, Leftmost derivation, 1 token of lookahead: L L (1)."),
            Ui.gap(6),
            Ui.para("Why this parser: the grammar is already LL(1) (no conflicts), so the simplest parser is enough. It is easy to explain on a board (stack + table), it reports errors at the exact token, and its trace is what the Trace tab animates."));
        parser.tint(Ui.accentSoft, Ui.accent);
        p.add(parser); p.add(Ui.gap(10));
        p.add(Ui.wrap(Ui.stat("" + m.prods.size(), "productions"), Ui.stat("" + m.nts.size(), "non-terminals"), Ui.stat("" + (m.termsAll.size() - 1), "terminals (+ $)"), Ui.stat("" + m.cells, "table cells"), Ui.stat("" + m.conflicts.size(), "conflicts")));
        p.add(Ui.gap(10));

        Set<String> fam = new LinkedHashSet<>(); for (Grammar.Prod pr : m.prods) fam.add(pr.family);
        Ui.Card ck = Ui.card(Ui.label("Checklist: what the grammar had to satisfy", Font.BOLD, 14f, Ui.text), Ui.gap(6));
        check(ck, true, "1. Context-free grammar", "Every rule has exactly one non-terminal on the left. " + m.prods.size() + " rules for " + m.nts.size() + " non-terminals, in " + fam.size() + " groups (below).");
        check(ck, m.isLL1, "2. Ambiguity removed", "Waqt has no operators, so there is no priority or associativity to settle. Both lists are written right-recursively (StmtList → Stmt StmtList | ε) and every statement ends with ;, so the parser always knows where a statement stops. An LL(1) grammar cannot be ambiguous.");
        check(ck, m.leftRec.isEmpty(), "3. Left recursion removed", "The natural draft StmtList → StmtList Stmt and AttrList → AttrList Attr would loop forever in a top-down parser, so the lists are written right-recursively. Left-recursive cycles found (direct and indirect): " + m.leftRec.size() + ". The Lab tab replays this fix on the draft.");
        check(ck, m.prefixIssues.isEmpty(), "4. Left factoring done", "The draft had alternatives starting with the same symbol: room id | room str, by id | by str, time - time | time to time. They are merged into room Name, by Name and time RangeSep time. Common prefixes left: " + m.prefixIssues.size() + ".");
        check(ck, m.conflicts.isEmpty(), "5. Non-determinism removed", "Each of the " + m.cells + " filled cells of the LL(1) table contains exactly one production, so the parser always knows what to do. Conflicts: " + m.conflicts.size() + ".");
        check(ck, true, "6. Syntax Directed Definition", "Every production has a semantic rule (attributes .node, .list, .text, .start/.end; all synthesized) that builds the AST. See the SDD tab.");
        p.add(ck);

        p.add(Ui.h2("The " + m.prods.size() + " productions"));
        JLabel hint = Ui.small(cs == null ? "Rows of the current program's parse are marked “used”. Open the Trace tab and step through to highlight one rule." : "The rule of the current trace step is highlighted.");
        p.add(hint); p.add(Ui.gap(6));
        Object[][] rows = new Object[m.prods.size()][];
        for (int i = 0; i < rows.length; i++) {
            Grammar.Prod pr = m.prods.get(i); int n = us.prods.getOrDefault(pr.id, 0);
            rows[i] = new Object[]{"P" + pr.id, Ui.prodHtml(pr, m), String.join("  ", pr.director), n == 0 ? "" : "used " + n + "×", pr.family.replaceFirst("^\\d+\\.\\s*", "")};
        }
        JTable t = Ui.table(new String[]{"P#", "Production", "Predicted when the lookahead is …", "Used", "Group"}, rows);
        Ui.widths(t, 46, 260, 260, 70, 160);
        final int cp = curProd;
        t.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable tb, Object v, boolean s, boolean f, int r, int c) {
                JLabel l = (JLabel) super.getTableCellRendererComponent(tb, v, s, false, r, c);
                int id = m.prods.get(tb.convertRowIndexToModel(r)).id; boolean used = us.prods.containsKey(id);
                l.setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10)); l.setFont(c == 2 ? Ui.mono(12f) : Ui.sans(c == 0 ? Font.BOLD : Font.PLAIN, 13f));
                l.setBackground(id == cp ? Ui.accentSoft : used ? Ui.okSoft : (r % 2 == 0 ? Ui.panel : Ui.blend(Ui.panel, Ui.panel2, .45)));
                l.setForeground(c == 0 ? Ui.accent : c == 3 ? Ui.ok : c == 2 || c == 4 ? Ui.muted : Ui.text); l.setOpaque(true); return l;
            }
        });
        TableRowSorter<TableModel> sorter = new TableRowSorter<>(t.getModel()); t.setRowSorter(sorter);
        JComponent box = Ui.tableBox(t);
        JTextField q = Ui.filterField("Search a rule (Stmt, AttrList, time …)", s -> {
            String w = s.trim().toLowerCase(Locale.ROOT);
            sorter.setRowFilter(w.isEmpty() ? null : new RowFilter<TableModel, Integer>() { public boolean include(Entry<? extends TableModel, ? extends Integer> en) {
                Grammar.Prod pr = m.prods.get(en.getIdentifier()); return (pr.lhs + " " + String.join(" ", pr.rhs) + " " + pr.family).toLowerCase(Locale.ROOT).contains(w); } });
            box.revalidate();
        });
        p.add(q); p.add(Ui.gap(8)); p.add(box);

        p.add(Ui.h2("FIRST and FOLLOW sets"));
        p.add(Ui.lead("Production A → α goes into table cell [A, a] for every terminal a in FIRST(α); and if α can vanish (ε), also for every a in FOLLOW(A)."));
        p.add(Ui.gap(6));
        Object[][] ff = new Object[m.nts.size()][];
        for (int i = 0; i < ff.length; i++) { String nt = m.nts.get(i); ff[i] = new Object[]{nt, m.nullable.contains(nt) ? "yes" : "", String.join("  ", m.first.get(nt)), String.join("  ", m.follow.get(nt))}; }
        JTable ft = Ui.table(new String[]{"Non-terminal", "ε?", "FIRST", "FOLLOW"}, ff); Ui.widths(ft, 130, 40, 280, 280);
        p.add(Ui.tableBox(ft));
        setContent(Ui.scrollPage(p));
    }

    private void check(Ui.Card card, boolean ok, String title, String how) {
        JPanel row = new JPanel(new BorderLayout(10, 0)); row.setOpaque(false); row.setAlignmentX(Component.LEFT_ALIGNMENT); row.setBorder(BorderFactory.createEmptyBorder(5, 0, 5, 0));
        JComponent mark = Ui.mark(ok ? "check" : "cross", ok ? Ui.ok : Ui.err);
        JPanel body = Ui.col(); body.add(Ui.label(title, Font.BOLD, 13.5f, Ui.text)); body.add(Ui.lead(how));
        JPanel mk = new JPanel(new BorderLayout()); mk.setOpaque(false); mk.add(mark, BorderLayout.NORTH); row.add(mk, BorderLayout.WEST); row.add(body, BorderLayout.CENTER);
        card.add(row);
    }
}
