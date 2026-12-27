package waqt.ui;

import waqt.*;
import javax.swing.*;
import javax.swing.table.*;
import java.awt.*;
import java.util.*;
import java.util.List;

/** Phases 4-6: TAC before / after the optimizer, and the stack-machine code. */
public final class CodeView extends View {
    @Override public String id() { return "code"; }
    @Override public String title() { return "Code"; }
    @Override public String phase() { return "codegen"; }

    @Override public void refresh() {
        WaqtCompiler.Result r = res(); if (r == null) return;
        if (r.tac == null) { setContent(notReached("code generation")); return; }
        Ui.Page p = Ui.page();
        p.add(Ui.h1("Phases 4-6 · Intermediate code, optimization, target code"));
        p.add(Ui.lead("The AST becomes three-address code (TAC): simple instructions with at most one operator. The optimizer then improves it, and the code generator turns it into stack-machine code that the virtual machine runs."));
        p.add(Ui.gap(8));
        p.add(Ui.wrap(Ui.stat("" + r.tac.size(), "TAC instructions"), Ui.stat("" + r.opt.code.size(), "after optimization"), Ui.stat("" + (r.tac.size() - r.opt.code.size()), "removed"), Ui.stat("" + r.stack.size(), "stack-machine instructions")));
        p.add(Ui.gap(10));

        JPanel cols = new JPanel(new GridLayout(1, 2, 12, 0)) { @Override public Dimension getMaximumSize() { return new Dimension(Integer.MAX_VALUE, getPreferredSize().height); } };
        cols.setOpaque(false); cols.setAlignmentX(Component.LEFT_ALIGNMENT);
        List<String> a = new ArrayList<>(), b = new ArrayList<>(), c = new ArrayList<>(); List<Integer> al = new ArrayList<>(), bl = new ArrayList<>(), cl = new ArrayList<>();
        for (Tac.Instr i : r.tac) { a.add(Tac.text(i)); al.add(i.line); }
        for (Tac.Instr i : r.opt.code) { b.add(Tac.text(i)); bl.add(i.line); }
        for (StackCode.Ins i : r.stack) { c.add(i.text()); cl.add(i.line); }
        cols.add(column("1   TAC before", a, al)); cols.add(column("2   TAC after optimization", b, bl));
        p.add(cols); p.add(Ui.gap(12));
        JPanel third = new JPanel(new BorderLayout()); third.setOpaque(false); third.setAlignmentX(Component.LEFT_ALIGNMENT); third.add(column("3   Stack-machine code  (runs on the VM)", c, cl));
        third.setMaximumSize(new Dimension(Integer.MAX_VALUE, 340)); p.add(third);
        p.add(Ui.small("Click an instruction to jump to the source line it came from."));

        p.add(Ui.h2("What the optimizer did"));
        Ui.Card oc = Ui.card();
        if (r.opt.log.isEmpty()) oc.add(Ui.lead("Nothing to optimize in this program."));
        else {
            Map<String, Integer> kinds = new LinkedHashMap<>(); for (Optimizer.Log l : r.opt.log) kinds.merge(l.kind, 1, Integer::sum);
            List<Component> chips = new ArrayList<>(); for (Map.Entry<String, Integer> e : kinds.entrySet()) chips.add(Ui.chip(e.getKey() + " × " + e.getValue(), Ui.ACCENT));
            oc.add(Ui.wrap(chips.toArray(new Component[0]))); oc.add(Ui.gap(6));
            int n = 0; for (Optimizer.Log l : r.opt.log) { if (n++ >= 120) break; oc.add(Ui.html("<b style='color:" + Ui.hex(Ui.accent) + "'>" + Ui.esc(l.kind) + "</b> &nbsp; " + Ui.esc(l.text), 12.5f)); }
            if (r.opt.log.size() > 120) oc.add(Ui.small("… and " + (r.opt.log.size() - 120) + " more"));
        }
        p.add(oc); p.add(Ui.gap(10));
        JPanel two = new JPanel(new GridLayout(1, 2, 12, 0)) { @Override public Dimension getMaximumSize() { return new Dimension(Integer.MAX_VALUE, getPreferredSize().height); } };
        two.setOpaque(false); two.setAlignmentX(Component.LEFT_ALIGNMENT);
        two.add(Ui.card(Ui.label("About the TAC", Font.BOLD, 13.5f, Ui.text), Ui.gap(4), Ui.lead("t1, t2, … are compiler temporaries.\nA time such as 2:30pm is turned into minutes with plain arithmetic: t1 = 2*60; t2 = t1 + 30; t3 = t2 + 720. This is the only real computation the language has.\nslot, free, clash are the three “machine calls” (add a class, print free time, print clashes).\nWaqt has no loops, no branches, no labels: the code is straight-line.")));
        two.add(Ui.card(Ui.label("Optimizations implemented", Font.BOLD, 13.5f, Ui.text), Ui.gap(4), Ui.lead("constant folding (9*60 → 540)\nconstant propagation (t1 replaced by its constant)\ndead temporary removal (a temp nobody reads is deleted)\nduplicate class removal (the timetable is a set)\nHonest note: because every time is a constant, the optimizer folds all arithmetic; the first column shows what it removed.")));
        p.add(two);
        setContent(Ui.scrollPage(p));
    }

    private JComponent column(String title, List<String> lines, List<Integer> src) {
        Object[][] rows = new Object[lines.size()][]; for (int i = 0; i < rows.length; i++) rows[i] = new Object[]{i + 1, lines.get(i)};
        JTable t = new JTable(new javax.swing.table.DefaultTableModel(rows, new String[]{"#", "instruction"}) { public boolean isCellEditable(int r, int c) { return false; } }) {
            @Override public String getToolTipText(java.awt.event.MouseEvent e) { int r = rowAtPoint(e.getPoint()); return r < 0 ? null : lines.get(r) + (src.get(r) > 0 ? "     (source line " + src.get(r) + ")" : ""); }
        };
        Ui.styleTable(t); t.setRowHeight(24); t.setAutoResizeMode(JTable.AUTO_RESIZE_LAST_COLUMN);
        t.getColumnModel().getColumn(0).setPreferredWidth(40); t.getColumnModel().getColumn(0).setMaxWidth(48); t.getColumnModel().getColumn(1).setPreferredWidth(400); t.getTableHeader().setVisible(false); t.getTableHeader().setPreferredSize(new Dimension(0, 0));
        t.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable tb, Object v, boolean s, boolean f, int r, int c) {
                JLabel l = (JLabel) super.getTableCellRendererComponent(tb, v, false, false, r, c); l.setOpaque(true); l.setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 8));
                l.setBackground(s ? Ui.accentSoft : Ui.panel); l.setForeground(c == 1 ? Ui.text : Ui.muted); l.setFont(c == 1 ? Ui.mono(12.5f) : Ui.mono(11.5f)); l.setHorizontalAlignment(c == 0 ? SwingConstants.RIGHT : SwingConstants.LEFT); return l;
            }
        });
        t.addMouseListener(new java.awt.event.MouseAdapter() { @Override public void mouseClicked(java.awt.event.MouseEvent e) { int r = t.rowAtPoint(e.getPoint()); if (r >= 0 && src.get(r) > 0) ses.gotoLine(src.get(r), 1); } });
        JScrollPane sp = Ui.scroll(t); sp.getViewport().setBackground(Ui.panel); sp.setBorder(BorderFactory.createLineBorder(Ui.border));
        JPanel box = new JPanel(new BorderLayout(0, 6)); box.setOpaque(false);
        box.add(Ui.label(title, Font.BOLD, 12.5f, Ui.text), BorderLayout.NORTH); box.add(sp, BorderLayout.CENTER); box.setPreferredSize(new Dimension(200, 300));
        return box;
    }
}
