package waqt.ui;

import waqt.*;
import javax.swing.*;
import javax.swing.table.*;
import java.awt.*;
import java.util.*;
import java.util.List;

/** Runs every built-in test (programs and grammar properties) and shows the result. */
public final class TestsView extends View {
    private static List<Tests.Row> rows; private static boolean onlyFailed;
    @Override public String id() { return "tests"; }
    @Override public String title() { return "Tests"; }
    @Override public String group() { return "tool"; }

    @Override public void refresh() {
        if (rows == null) rows = Tests.runAll();
        List<Tests.Check> g = Tests.grammarChecks();
        int pass = 0; for (Tests.Row r : rows) if (r.status.equals("pass")) pass++; int fail = rows.size() - pass;
        int gp = 0; for (Tests.Check c : g) if (c.status.equals("pass")) gp++; double ms = 0; for (Tests.Row r : rows) ms += r.ms;
        Ui.Page p = Ui.page();
        p.add(Ui.h1("Tester"));
        p.add(Ui.lead("Every test compiles a small program and checks the result: the right output, or the right kind and message of error. For good programs the tester also runs the TAC before and after optimization and the VM, and requires that all three agree (this checks the optimizer and code generator on every test program; it is a test, not a proof)."));
        p.add(Ui.gap(8));
        p.add(Ui.wrap(stat(pass + " / " + rows.size(), "program tests passed", fail == 0), stat(gp + " / " + g.size(), "grammar checks passed", gp == g.size()), Ui.stat(String.format(Locale.ROOT, "%.0f ms", ms), "total time")));
        p.add(Ui.gap(8));
        p.add(Ui.wrap(Ui.button("Run all tests again", Ui.PRIMARY, () -> { rows = null; keepScroll = true; refresh(); ses.toast("Tests finished"); }),
            Ui.button(onlyFailed ? "Show all" : "Show failed only", Ui.SECONDARY, () -> { onlyFailed = !onlyFailed; keepScroll = true; refresh(); }), Ui.small("Click a test to load its program in the editor.")));
        p.add(Ui.h2("Grammar properties"));
        Ui.Card gc = Ui.card(); for (Tests.Check c : g) gc.add(AnalyzerView.check(c.status.equals("pass"), c.name, c.detail)); p.add(gc);
        List<String> groups = new ArrayList<>(); for (Tests.Row r : rows) if (!groups.contains(r.group)) groups.add(r.group);
        for (String gr : groups) {
            List<Tests.Row> list = new ArrayList<>(); for (Tests.Row r : rows) if (r.group.equals(gr) && (!onlyFailed || !r.status.equals("pass"))) list.add(r);
            if (list.isEmpty()) continue;
            p.add(Ui.h2(gr + " (" + list.size() + ")"));
            Object[][] data = new Object[list.size()][]; for (int i = 0; i < data.length; i++) { Tests.Row r = list.get(i); data[i] = new Object[]{r.status.equals("pass") ? "PASS" : "FAIL", r.name, r.detail}; }
            JTable t = Ui.table(new String[]{"", "Test", "Detail"}, data); Ui.widths(t, 56, 300, 330); t.setRowHeight(28);
            t.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
                @Override public Component getTableCellRendererComponent(JTable tb, Object v, boolean s, boolean f, int r, int c) {
                    JLabel l = (JLabel) super.getTableCellRendererComponent(tb, v, false, false, r, c); l.setOpaque(true); l.setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10)); boolean ok = "PASS".equals(tb.getValueAt(r, 0)) || !"FAIL".equals(tb.getValueAt(r, 0));
                    boolean passed = !"FAIL".equals(tb.getValueAt(r, 0)); l.setBackground(passed ? (r % 2 == 0 ? Ui.panel : Ui.blend(Ui.panel, Ui.panel2, .45)) : Ui.errSoft);
                    l.setFont(c == 0 ? Ui.sans(Font.BOLD, 11.5f) : Ui.sans(Font.PLAIN, 12.5f)); l.setForeground(c == 0 ? (passed ? Ui.ok : Ui.err) : c == 2 ? Ui.muted : Ui.text); l.setToolTipText(String.valueOf(v)); return l;
                }
            });
            Ui.onRowClick(t, row -> ses.setSource(list.get(row).src, "test.waqt"));
            p.add(Ui.tableBox(t));
        }
        setContent(Ui.scrollPage(p));
    }
    private static JComponent stat(String big, String cap, boolean good) {
        JComponent s = Ui.stat(big, cap);
        JPanel w = new JPanel(new BorderLayout()) { @Override protected void paintBorder(Graphics g0) { Graphics2D g = (Graphics2D) g0.create(); Ui.quality(g); g.setColor(good ? Ui.ok : Ui.err); g.setStroke(new BasicStroke(2f)); g.drawRoundRect(1, 1, getWidth() - 3, getHeight() - 3, 12, 12); g.dispose(); } };
        w.setOpaque(false); w.add(s); return w;
    }
}
