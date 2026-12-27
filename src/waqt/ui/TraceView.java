package waqt.ui;

import waqt.*;
import javax.swing.*;
import javax.swing.table.*;
import java.awt.*;
import java.util.*;
import java.util.List;

/** Phase 2: watch the LL(1) parser work, one step at a time. */
public final class TraceView extends View {
    private static final int CAP = 4000;
    private javax.swing.Timer timer;
    private JLabel lbl; private JSlider slider; private Rich explain; private Ui.Card explainCard; private JPanel stackBox, inputBox; private JTable table; private Ui.Btn playBtn; private JComboBox<String> speed;
    private boolean adjusting;
    private List<LL1.Step> steps; private Grammar.Model m; private List<Tok> toks;

    @Override public String id() { return "trace"; }
    @Override public String title() { return "Parser trace"; }
    @Override public String phase() { return "parser"; }

    private void stop() { if (timer != null) { timer.stop(); timer = null; } if (playBtn != null) playBtn.setText("Play  ▶"); }

    @Override public void refresh() {
        stop();
        WaqtCompiler.Result r = res(); if (r == null) return;
        steps = r.parse.steps; m = r.model; toks = r.lex.tokens;
        Ui.Page p = Ui.page();
        p.add(Ui.h1("Phase 2 · LL(1) parser trace"));
        p.add(Ui.lead("Watch the parser work, one step at a time. The top of the stack and the lookahead token decide everything."));
        p.add(Ui.gap(8));
        if (steps.isEmpty()) { p.add(Ui.para("No steps to show.")); setContent(Ui.scrollPage(p)); return; }
        if (ses.traceStep() < 0 || ses.traceStep() >= steps.size()) ses.setTraceStep(0);

        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4)) { @Override public Dimension getMaximumSize() { return new Dimension(Integer.MAX_VALUE, getPreferredSize().height); } };
        bar.setOpaque(false); bar.setAlignmentX(Component.LEFT_ALIGNMENT);
        bar.add(Ui.button("|◀", Ui.SECONDARY, () -> { stop(); go(0); }));
        bar.add(Ui.button("◀ Back", Ui.SECONDARY, () -> { stop(); go(ses.traceStep() - 1); }));
        playBtn = Ui.button("Play  ▶", Ui.PRIMARY, this::togglePlay); bar.add(playBtn);
        bar.add(Ui.button("Next ▶", Ui.SECONDARY, () -> { stop(); go(ses.traceStep() + 1); }));
        bar.add(Ui.button("▶|", Ui.SECONDARY, () -> { stop(); go(steps.size() - 1); }));
        slider = new JSlider(0, Math.max(0, steps.size() - 1), ses.traceStep()); slider.setOpaque(false); slider.setPreferredSize(new Dimension(220, 28));
        slider.addChangeListener(e -> { if (!adjusting) { stop(); go(slider.getValue()); } });
        bar.add(slider);
        lbl = Ui.label("", Font.BOLD, 12.5f, Ui.text); bar.add(lbl);
        speed = new JComboBox<>(new String[]{"slow", "normal", "fast", "very fast"}); speed.setSelectedIndex(1); Ui.styleCombo(speed);
        speed.addActionListener(e -> { if (timer != null) timer.setDelay(delay()); });
        bar.add(speed);
        p.add(bar); p.add(Ui.gap(8));

        explain = new Rich("", 13.5f); explainCard = Ui.card(explain); p.add(explainCard); p.add(Ui.gap(10));

        stackBox = Ui.col(); inputBox = new JPanel(new Ui.WrapLayout(FlowLayout.LEFT, 5, 5)); inputBox.setOpaque(false);
        JPanel vis = new JPanel(new GridLayout(1, 2, 14, 0)) { @Override public Dimension getMaximumSize() { return new Dimension(Integer.MAX_VALUE, getPreferredSize().height); } };
        vis.setOpaque(false); vis.setAlignmentX(Component.LEFT_ALIGNMENT);
        JPanel a = Ui.col(); a.add(Ui.label("Stack (top first)", Font.BOLD, 13.5f, Ui.text)); a.add(Ui.gap(6)); a.add(stackBox);
        JPanel b = Ui.col(); b.add(Ui.label("Input tokens", Font.BOLD, 13.5f, Ui.text)); b.add(Ui.gap(6)); Ui.Card ic = Ui.card(inputBox); b.add(ic);
        JPanel aw = new JPanel(new BorderLayout()); aw.setOpaque(false); aw.add(a, BorderLayout.NORTH);
        JPanel bw = new JPanel(new BorderLayout()); bw.setOpaque(false); bw.add(b, BorderLayout.NORTH);
        vis.add(aw); vis.add(bw); p.add(vis);

        p.add(Ui.h2("All steps"));
        int shown = Math.min(CAP, steps.size());
        Object[][] rows = new Object[shown][];
        for (int i = 0; i < shown; i++) { LL1.Step s = steps.get(i); rows[i] = new Object[]{s.n, stackHtml(s), s.la, actHtml(s, r)}; }
        table = Ui.table(new String[]{"#", "Stack (top → bottom)", "Lookahead", "Action"}, rows);
        Ui.widths(table, 50, 330, 90, 380); table.setAutoResizeMode(JTable.AUTO_RESIZE_SUBSEQUENT_COLUMNS);
        table.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable tb, Object v, boolean s, boolean f, int row, int c) {
                JLabel l = (JLabel) super.getTableCellRendererComponent(tb, v, false, false, row, c);
                LL1.Step st = steps.get(row); l.setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10)); l.setOpaque(true); l.setFont(Ui.sans(Font.PLAIN, 12.5f)); l.setForeground(Ui.text);
                boolean cur = row == ses.traceStep();
                Color bgc = cur ? Ui.accentSoft : st.act.t.equals("error") ? Ui.errSoft : st.act.t.equals("expand") ? Ui.panel : st.act.t.equals("match") ? Ui.blend(Ui.panel, Ui.okSoft, .5) : Ui.panel2;
                l.setBackground(bgc); if (c == 2) { l.setFont(Ui.mono(Font.BOLD, 12f)); l.setForeground(Ui.timeC); } return l;
            }
        });
        table.addMouseListener(new java.awt.event.MouseAdapter() { @Override public void mouseClicked(java.awt.event.MouseEvent e) { int row = table.rowAtPoint(e.getPoint()); if (row >= 0) { stop(); go(row); } } });
        JScrollPane sp = Ui.scroll(table); sp.setAlignmentX(Component.LEFT_ALIGNMENT); sp.setBorder(BorderFactory.createLineBorder(Ui.border));
        sp.setPreferredSize(new Dimension(300, 330)); sp.setMaximumSize(new Dimension(Integer.MAX_VALUE, 330)); sp.getViewport().setBackground(Ui.panel);
        p.add(sp);
        if (steps.size() > shown) p.add(Ui.small("Only the first " + shown + " steps are listed."));
        setContent(Ui.scrollPage(p));
        update(false);
    }

    private int delay() { switch (speed.getSelectedIndex()) { case 0: return 700; case 2: return 80; case 3: return 15; default: return 300; } }
    private void togglePlay() {
        if (timer != null) { stop(); return; }
        if (ses.traceStep() >= steps.size() - 1) go(0);
        playBtn.setText("Pause  ❚❚");
        timer = new javax.swing.Timer(delay(), e -> { if (ses.traceStep() >= steps.size() - 1) stop(); else go(ses.traceStep() + 1); });
        timer.start();
    }
    private void go(int i) { ses.setTraceStep(Math.min(Math.max(0, i), steps.size() - 1)); update(true); }

    private String stackHtml(LL1.Step s) {
        StringBuilder sb = new StringBuilder("<html>"); int k = 0;
        for (String x : s.stack) { if (k++ == 14) { sb.append(" <span style='color:" + Ui.hex(Ui.muted) + "'>… +" + (s.stack.size() - 14) + "</span>"); break; } sb.append(Ui.symHtml(x, m)).append(' '); }
        return sb.append("</html>").toString();
    }
    private String actHtml(LL1.Step s, WaqtCompiler.Result r) {
        switch (s.act.t) {
            case "expand": return Ui.prodHtml(m.prods.get(s.act.prod - 1), m).replace("<html>", "<html><b>P" + s.act.prod + "</b> &nbsp; ");
            case "match": return "<html>match <b>" + Ui.esc(s.act.tok.kind) + "</b></html>";
            case "accept": return r.parse.errors.isEmpty() ? "<html><b style='color:" + Ui.hex(Ui.ok) + "'>ACCEPT</b></html>" : "<html><b>END</b> (with errors)</html>";
            case "skip": return "skip " + s.act.count + " token(s) (panic mode)";
            default: return "<html><span style='color:" + Ui.hex(Ui.err) + "'>ERROR</span> " + Ui.esc(s.act.msg) + "</html>";
        }
    }

    private void update(boolean scroll) {
        WaqtCompiler.Result r = res(); int i = ses.traceStep(); if (i < 0 || i >= steps.size()) return; LL1.Step s = steps.get(i);
        adjusting = true; slider.setValue(i); adjusting = false;
        lbl.setText("step " + s.n + " of " + steps.get(steps.size() - 1).n);
        // stack
        stackBox.removeAll(); int SHOW = 16;
        for (int k = 0; k < Math.min(SHOW, s.stack.size()); k++) {
            String x = s.stack.get(k); JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 2)); row.setOpaque(false); row.setAlignmentX(Component.LEFT_ALIGNMENT);
            row.add(Ui.chip(x + (k == 0 ? "   ← top" : ""), k == 0 ? Ui.ACCENT : m.isNT.contains(x) ? Ui.NEUTRAL : Ui.WARN)); row.setMaximumSize(new Dimension(Integer.MAX_VALUE, row.getPreferredSize().height)); stackBox.add(row);
        }
        if (s.stack.size() > SHOW) stackBox.add(Ui.small("… " + (s.stack.size() - SHOW) + " more"));
        // input
        inputBox.removeAll(); int from = Math.max(0, s.pos - 4), to = Math.min(toks.size(), s.pos + 24);
        if (from > 0) inputBox.add(Ui.small("…"));
        for (int idx = from; idx < to; idx++) {
            Tok t = toks.get(idx); String txt = t.kind + (t.kind.equals("id") || t.kind.equals("str") ? " " + (t.lexeme.length() > 8 ? t.lexeme.substring(0, 8) + "…" : t.lexeme) : "");
            inputBox.add(Ui.chip(txt, idx == s.pos ? Ui.ACCENT : idx < s.pos ? Ui.NEUTRAL : Ui.WARN));
        }
        if (to < toks.size()) inputBox.add(Ui.small("…"));
        // explanation
        String top = s.stack.get(0), la = s.la; boolean er = false; String e; String perr = String.valueOf(r.parse.errors.size());
        switch (s.act.t) {
            case "expand": {
                Grammar.Prod p = m.prods.get(s.act.prod - 1);
                e = "Top of stack is the non-terminal <code>" + Ui.esc(top) + "</code>, the lookahead is <code>" + Ui.esc(la) + "</code>. Table cell <code>[" + Ui.esc(top) + "][" + Ui.esc(la) + "]</code> holds <b>P" + p.id + "</b>: " + Ui.prodHtml(p, m).replace("<html>", "").replace("</html>", "") + ". "
                    + (p.rhs.isEmpty() ? "This is an ε-rule: <code>" + Ui.esc(la) + "</code> is in FOLLOW(" + Ui.esc(top) + "), so <code>" + Ui.esc(top) + "</code> just disappears (pop, push nothing)."
                        : "Pop <code>" + Ui.esc(top) + "</code> and push its right side so that <code>" + Ui.esc(p.rhs.get(0)) + "</code> is on top.");
                break; }
            case "match": e = "Top of stack is the terminal <code>" + Ui.esc(top) + "</code> and it equals the lookahead <code>" + Ui.esc(la) + "</code>. <b>Match</b>: consume the token and pop the stack."; break;
            case "accept": e = "Only <code>$</code> is left on the stack and the input is also at <code>$</code>. <b>" + (r.parse.errors.isEmpty() ? "ACCEPT</b>: the program is syntactically correct." : "END</b>: parsing finished, but " + perr + " syntax error(s) were reported (see Problems). The program is NOT accepted."); break;
            case "skip": e = "Panic-mode recovery: skipped <b>" + s.act.count + "</b> token(s) until a safe token (one that can follow or start the current construct)."; break;
            default: er = true; e = "<b>Syntax error.</b> " + Ui.esc(s.act.msg) + ".<br>Reason: " + (m.isNT.contains(top) ? "the table cell <code>[" + Ui.esc(top) + "][" + Ui.esc(la) + "]</code> is empty." : "the stack wants <code>" + Ui.esc(top) + "</code> but the next token is <code>" + Ui.esc(la) + "</code>.");
        }
        explain.set(e, 13.5f);
        explainCard.tint(er ? Ui.errSoft : Ui.accentSoft, er ? Ui.err : Ui.accent);
        stackBox.revalidate(); stackBox.repaint(); inputBox.revalidate(); inputBox.repaint(); explainCard.revalidate();
        if (i < table.getRowCount()) { table.repaint(); if (scroll) table.scrollRectToVisible(table.getCellRect(Math.min(table.getRowCount() - 1, i + 3), 0, true)); if (scroll) table.scrollRectToVisible(table.getCellRect(Math.max(0, i - 3), 0, true)); }
        getRootPane(); repaint();
    }
}
