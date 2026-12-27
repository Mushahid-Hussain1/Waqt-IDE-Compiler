package waqt.ui;

import waqt.*;
import javax.swing.*;
import javax.swing.table.*;
import java.awt.*;
import java.util.*;
import java.util.List;

/** Phase 1: the tokens the lexer produced, and how it recognises them. */
public final class TokensView extends View {
    @Override public String id() { return "tokens"; }
    @Override public String title() { return "Tokens"; }
    @Override public String phase() { return "lexer"; }

    @Override public void refresh() {
        WaqtCompiler.Result r = res(); if (r == null) return;
        Ui.Page p = Ui.page();
        p.add(Ui.h1("Phase 1 · Lexical analysis"));
        p.add(Ui.lead("The lexer reads the characters of your program and groups them into tokens. The Token column is exactly the terminal symbol the grammar and the LL(1) table use. Spaces and // comments are thrown away."));
        p.add(Ui.gap(8));

        List<Tok> toks = new ArrayList<>(); for (Tok t : r.lex.tokens) if (!t.kind.equals("$")) toks.add(t);
        if (!r.lex.errors.isEmpty()) {
            Ui.Card c = Ui.card(Ui.label("Lexical errors (" + r.lex.errors.size() + ")", Font.BOLD, 14f, Ui.err), Ui.gap(6));
            c.tint(Ui.errSoft, Ui.err);
            for (Problem e : r.lex.errors) {
                JLabel l = Ui.html("<b style='color:" + Ui.hex(Ui.err) + "'>" + e.line + ":" + e.col + "</b> &nbsp; " + Ui.esc(e.msg), 13f);
                l.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)); l.setBorder(BorderFactory.createEmptyBorder(2, 0, 2, 0));
                l.addMouseListener(new java.awt.event.MouseAdapter() { public void mouseClicked(java.awt.event.MouseEvent ev) { ses.gotoLine(e.line, e.col); } });
                c.add(l);
            }
            p.add(c); p.add(Ui.gap(10));
        }

        Map<String, Integer> cnt = new LinkedHashMap<>();
        for (String k : new String[]{"identifier", "day", "time", "text", "keyword", "separator", "delimiter"}) cnt.put(k, 0);
        for (Tok t : toks) cnt.merge(Vx.cat(t), 1, Integer::sum);
        List<Component> tiles = new ArrayList<>(); tiles.add(Ui.stat(String.valueOf(toks.size()), "tokens"));
        for (Map.Entry<String, Integer> e : cnt.entrySet()) tiles.add(Ui.stat(String.valueOf(e.getValue()), e.getKey().equals("text") ? "quoted names" : e.getKey() + "s"));
        p.add(Ui.wrap(tiles.toArray(new Component[0])));
        p.add(Ui.gap(10));

        int shown = Math.min(toks.size(), 2000);
        Object[][] rows = new Object[shown][];
        for (int i = 0; i < shown; i++) {
            Tok t = toks.get(i);
            String val = t.kind.equals("time") ? (t.time.minutes != null ? t.time.minutes + " min" : "invalid") : t.kind.equals("day") ? "day " + t.day.idx + " (" + t.day.name + ")" : t.kind.equals("str") ? "\"" + t.strValue + "\" → " + t.strValue : "";
            rows[i] = new Object[]{i + 1, t.line + ":" + t.col, t.kind, t.lexeme, Vx.cat(t), val};
        }
        JTable table = Ui.table(new String[]{"#", "Line:Col", "Token (terminal)", "Lexeme", "Category", "Value computed"}, rows);
        Ui.widths(table, 46, 80, 130, 160, 100, 180);
        table.getColumnModel().getColumn(2).setCellRenderer(new TokenRenderer(true)); table.getColumnModel().getColumn(4).setCellRenderer(new TokenRenderer(false));
        TableRowSorter<TableModel> sorter = new TableRowSorter<>(table.getModel()); table.setRowSorter(sorter);
        JComponent box = Ui.tableBox(table);
        JTextField f = Ui.filterField("Filter tokens (id, keyword, time, day …)", s -> {
            String q = s.trim().toLowerCase(Locale.ROOT);
            sorter.setRowFilter(q.isEmpty() ? null : new RowFilter<TableModel, Integer>() {
                public boolean include(Entry<? extends TableModel, ? extends Integer> en) { for (int i = 1; i < en.getValueCount(); i++) if (String.valueOf(en.getValue(i)).toLowerCase(Locale.ROOT).contains(q)) return true; return false; }
            });
            box.revalidate();
        });
        p.add(f); p.add(Ui.gap(8)); p.add(box);
        Ui.onRowClick(table, row -> { Tok t = toks.get(row); ses.gotoLine(t.line, t.col); });
        if (toks.size() > shown) p.add(Ui.small("Only the first " + shown + " tokens are listed."));

        p.add(Ui.h2("How the lexer recognises tokens"));
        Object[][] rules = {
            {"id", "subject, room or teacher name", "[A-Za-z_][A-Za-z0-9_]*"},
            {"str", "a name with spaces", "\" [^\"\\n]* \""},
            {"day", "Mon … Sunday (any case)", "Mon | Monday | Tue | Tues | Tuesday | Wed | Weds | Wednesday | Thu | Thur | Thurs | Thursday | Fri | Friday | Sat | Saturday | Sun | Sunday"},
            {"time", "9   9:30   9am   2:30pm", "[0-9]+ ( : [0-9]{2} )? ( am | pm )?"},
            {"-", "range separator (not a minus)", "-   (also – and —)"},
            {";", "end of a statement", ";"},
            {"comment", "ignored", "// … until the end of the line"}};
        p.add(Ui.tableBox(new String[]{"Token", "Meaning", "Pattern"}, rules, 90, 220, 520));
        p.add(Ui.gap(10));
        List<Component> kws = new ArrayList<>(); for (String k : Lang.KEYWORDS) kws.add(Ui.chip(k, Ui.ACCENT));
        Ui.Card kc = Ui.card(Ui.label("Keywords (" + Lang.KEYWORDS.length + ") — write one in quotes to use it as a name", Font.BOLD, 13.5f, Ui.text), Ui.gap(6), Ui.wrap(kws.toArray(new Component[0])), Ui.gap(4),
            Ui.lead("A word is read as letters, digits and underscores; then the lexer checks the keyword list, then the day list (case-insensitive); anything else is an identifier. A digit run becomes a time token and the lexer already computes its minutes (9am → 540). The lexer does not decide whether 9 is a start or an end: that is the parser's job."));
        p.add(kc);
        setContent(Ui.scrollPage(p));
    }

    private static final class TokenRenderer extends DefaultTableCellRenderer {
        private final boolean bold;
        TokenRenderer(boolean bold) { this.bold = bold; }
        @Override public Component getTableCellRendererComponent(JTable t, Object v, boolean s, boolean f, int r, int c) {
            JLabel l = (JLabel) super.getTableCellRendererComponent(t, v, s, false, r, c);
            String k = String.valueOf(v); Color col = Ui.text;
            if (k.equals("keyword") || Lang.KW.contains(k)) col = Ui.kw; else if (k.equals("day")) col = Ui.dayC; else if (k.equals("time")) col = Ui.timeC; else if (k.equals("text") || k.equals("str")) col = Ui.strC;
            else if (k.equals("separator") || k.equals("delimiter") || k.equals("-") || k.equals(";")) col = Ui.muted;
            l.setForeground(col); l.setFont(Ui.sans(bold ? Font.BOLD : Font.PLAIN, 13f)); l.setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10));
            l.setBackground(s ? Ui.accentSoft : (r % 2 == 0 ? Ui.panel : Ui.blend(Ui.panel, Ui.panel2, .45)));
            return l;
        }
    }
}
