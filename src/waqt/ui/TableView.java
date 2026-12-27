package waqt.ui;

import waqt.*;
import javax.swing.*;
import javax.swing.table.*;
import java.awt.*;
import java.util.*;
import java.util.List;

/** The LL(1) predictive table: rows are non-terminals, columns are the next token. */
public final class TableView extends View {
    @Override public String id() { return "table"; }
    @Override public String title() { return "LL(1) table"; }
    @Override public String phase() { return "parser"; }

    @Override public void refresh() {
        Grammar.Model m = WaqtCompiler.model(); Vx.Usage us = Vx.usage(res()); LL1.Step cs = Vx.curStep(ses);
        String curNt = cs != null && cs.act.t.equals("expand") ? cs.stack.get(0) : null, curT = cs != null && cs.act.t.equals("expand") ? cs.la : null;
        Ui.Page p = Ui.page();
        p.add(Ui.h1("The LL(1) predictive table"));
        p.add(Ui.lead("Rows are non-terminals (the top of the stack). Columns are the next token (the lookahead). A cell holds the number of the production to expand. " + m.cells + " filled cells, " + m.conflicts.size() + " conflicts. An empty cell means a syntax error."));
        p.add(Ui.gap(6));
        p.add(Ui.wrap(Ui.chip("filled", Ui.NEUTRAL), Ui.chip("used by this program", Ui.OK), Ui.chip("current trace step", Ui.ACCENT), Ui.chip("conflict", Ui.ERR), Ui.small("   Click a cell to see its rule.")));
        p.add(Ui.gap(8));

        List<String> cols = new ArrayList<>(); cols.add("Non-terminal  \\  token"); cols.addAll(m.termsAll);
        Object[][] rows = new Object[m.nts.size()][cols.size()];
        for (int i = 0; i < m.nts.size(); i++) {
            rows[i][0] = m.nts.get(i);
            for (int j = 0; j < m.termsAll.size(); j++) {
                List<Integer> ids = m.table.get(m.nts.get(i)).get(m.termsAll.get(j));
                if (ids != null) { StringBuilder sb = new StringBuilder(); for (int id : ids) { if (sb.length() > 0) sb.append('/'); sb.append('P').append(id); } rows[i][j + 1] = sb.toString(); }
                else rows[i][j + 1] = "";
            }
        }
        JTable t = Ui.table(cols.toArray(new String[0]), rows);
        t.setRowHeight(34); t.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS); t.setCellSelectionEnabled(true);
        t.getColumnModel().getColumn(0).setPreferredWidth(150); for (int j = 1; j < cols.size(); j++) t.getColumnModel().getColumn(j).setPreferredWidth(64);
        t.getTableHeader().setPreferredSize(new Dimension(100, 34));
        t.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable tb, Object v, boolean sel, boolean f, int r, int c) {
                JLabel l = (JLabel) super.getTableCellRendererComponent(tb, v, false, false, r, c); l.setOpaque(true);
                String nt = m.nts.get(r), term = c > 0 ? m.termsAll.get(c - 1) : null; String s = String.valueOf(v);
                if (c == 0) { l.setFont(Ui.sans(Font.BOLD, 13f)); l.setForeground(Ui.accent); l.setBackground(Ui.panel2); l.setHorizontalAlignment(SwingConstants.LEFT); l.setBorder(BorderFactory.createEmptyBorder(0, 12, 0, 8)); return l; }
                l.setHorizontalAlignment(SwingConstants.CENTER); l.setFont(Ui.mono(Font.BOLD, 12.5f)); l.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 1, Ui.border));
                List<Integer> ids = m.table.get(nt).get(term);
                if (ids == null) { l.setBackground(Ui.panel); l.setForeground(Ui.muted); return l; }
                boolean cur = nt.equals(curNt) && term.equals(curT), used = us.cells.containsKey(nt + "|" + term);
                if (ids.size() > 1) { l.setBackground(Ui.errSoft); l.setForeground(Ui.err); }
                else if (cur) { l.setBackground(Ui.accent); l.setForeground(Ui.dark ? Color.BLACK : Color.WHITE); }
                else if (used) { l.setBackground(Ui.okSoft); l.setForeground(Ui.ok); }
                else { l.setBackground(Ui.panel2); l.setForeground(Ui.text); }
                if (sel) l.setBorder(BorderFactory.createLineBorder(Ui.accent, 2));
                return l;
            }
        });
        JScrollPane sp = Ui.scroll(t); sp.getViewport().setBackground(Ui.panel);
        sp.setAlignmentX(Component.LEFT_ALIGNMENT);
        int h = 34 + 34 * m.nts.size() + 14; sp.setPreferredSize(new Dimension(300, h)); sp.setMaximumSize(new Dimension(Integer.MAX_VALUE, h));
        sp.setBorder(BorderFactory.createLineBorder(Ui.border));
        p.add(sp); p.add(Ui.gap(12));

        Ui.Card info = Ui.card(); info.add(Ui.lead("Click a cell above."));
        p.add(info);
        t.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseClicked(java.awt.event.MouseEvent e) {
                int r = t.rowAtPoint(e.getPoint()), c = t.columnAtPoint(e.getPoint()); if (r < 0 || c < 1) return;
                String nt = m.nts.get(r), term = m.termsAll.get(c - 1); List<Integer> ids = m.table.get(nt).get(term);
                info.removeAll();
                if (ids == null) {
                    info.add(Ui.label("table[" + nt + "][" + term + "] is empty", Font.BOLD, 13.5f, Ui.err));
                    info.add(Ui.para("If " + nt + " is on top of the stack and the next token is " + term + ", the parser reports a syntax error here."));
                } else {
                    info.add(Ui.label("table[" + nt + "][" + term + "]", Font.BOLD, 13.5f, Ui.text)); info.add(Ui.gap(4));
                    for (int id : ids) info.add(Ui.html("<b style='color:" + Ui.hex(Ui.accent) + "'>P" + id + "</b> &nbsp; " + Ui.prodHtml(m.prods.get(id - 1), m).replace("<html>", "").replace("</html>", ""), 14f));
                    info.add(Ui.gap(4));
                    info.add(Ui.para("So when " + nt + " is on top of the stack and the next token is " + term + ", the parser expands it with this rule."));
                }
                info.revalidate(); info.repaint();
            }
        });
        setContent(Ui.scrollPage(p));
    }
}
