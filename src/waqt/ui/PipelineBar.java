package waqt.ui;

import waqt.*;
import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.util.function.Consumer;

/** The eight phases of the compiler as one connected strip. After a run it lights up phase by phase, shows what each phase produced and how long it took, and opens the matching view when clicked. */
public final class PipelineBar extends JComponent {
    private static final class Stage {
        final String name, key, timing, view;
        Stage(String name, String key, String timing, String view) { this.name = name; this.key = key; this.timing = timing; this.view = view; }
    }
    private static final Stage[] ST = {
        new Stage("Lexer", "lexer", "lexer", "tokens"),
        new Stage("Parser", "parser", "parser", "trace"),
        new Stage("AST", null, "ast", "sdd"),
        new Stage("Semantic", "semantic", "semantic", "semantic"),
        new Stage("Three-address", "tac", "tac", "code"),
        new Stage("Optimizer", "opt", "optimizer", "code"),
        new Stage("Stack code", "codegen", "codegen", "code"),
        new Stage("Machine", "run", "run", "timetable"),
    };

    private final Consumer<String> open;
    private WaqtCompiler.Result res;
    private String activeView = "tokens";
    private double reveal = 99;
    private javax.swing.Timer anim;
    private int hover = -1;

    public PipelineBar(Consumer<String> open) {
        this.open = open; setOpaque(false); setPreferredSize(new Dimension(100, 94)); setToolTipText("");
        addMouseMotionListener(new MouseMotionAdapter() { @Override public void mouseMoved(MouseEvent e) { int h = at(e.getX()); if (h != hover) { hover = h; setCursor(Cursor.getPredefinedCursor(h >= 0 ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR)); repaint(); } } });
        addMouseListener(new MouseAdapter() {
            @Override public void mouseExited(MouseEvent e) { hover = -1; repaint(); }
            @Override public void mouseClicked(MouseEvent e) { int h = at(e.getX()); if (h >= 0) PipelineBar.this.open.accept(ST[h].view); }
        });
    }

    public void setActiveView(String id) { if (!id.equals(activeView)) { activeView = id; repaint(); } }

    /** show a new result; with animate the stages light up one after the other */
    public void update(WaqtCompiler.Result r, boolean animate) {
        res = r;
        if (anim != null) anim.stop();
        if (!animate || r == null) { reveal = 99; repaint(); return; }
        reveal = 0;
        anim = new javax.swing.Timer(16, e -> { reveal += 0.2; if (reveal > ST.length + 1.5) { reveal = 99; anim.stop(); } repaint(); });
        anim.start();
    }

    private int at(int x) {
        int w = getWidth(), pad = 20;
        for (int i = 0; i < ST.length; i++) { double cx = pad + (w - 2.0 * pad) * (i + 0.5) / ST.length; if (Math.abs(x - cx) < (w - 2.0 * pad) / ST.length / 2) return i; }
        return -1;
    }

    /** 0 = not reached, 1 = passed, 2 = failed */
    private int status(int i) {
        if (res == null) return 0;
        Stage s = ST[i];
        if (s.key == null) return res.ast != null ? 1 : 0;
        String st = res.phases.get(s.key);
        return st == null ? 0 : st.equals("ok") ? 1 : 2;
    }
    private String detail(int i) {
        if (res == null) return "";
        switch (i) {
            case 0: { int c = 0; for (Tok t : res.lex.tokens) if (!t.kind.equals("$")) c++; return count(c, "token"); }
            case 1: return count(res.parse.steps.size(), "step");
            case 2: return res.ast == null ? "not built" : count(res.ast.items.size(), "statement");
            case 3: return res.sem == null ? "not run" : !res.sem.errors.isEmpty() ? count(res.sem.errors.size(), "error") : res.warnings.isEmpty() ? "no warnings" : count(res.warnings.size(), "warning");
            case 4: return res.tac == null ? "not run" : count(res.tac.size(), "instruction");
            case 5: return res.opt == null ? "not run" : res.tac.size() + " → " + res.opt.code.size();
            case 6: return res.stack == null ? "not run" : count(res.stack.size(), "instruction");
            default: return res.run == null ? "not run" : count(res.run.steps, "step");
        }
    }
    private static String count(int n, String word) { return n + " " + word + (n == 1 ? "" : "s"); }
    private String time(int i) {
        if (res == null || status(i) == 0) return "";
        Double t = res.timings.get(ST[i].timing); if (t == null) return "";
        return t < 0.05 ? "< 0.1 ms" : String.format("%.1f ms", t);
    }
    private boolean active(int i) {
        switch (activeView) {
            case "tokens": return i == 0;
            case "grammar": case "table": case "trace": case "tree": return i == 1;
            case "sdd": return i == 2;
            case "semantic": return i == 3;
            case "code": return i >= 4 && i <= 6;
            case "timetable": return i == 7;
            default: return false;
        }
    }

    @Override public String getToolTipText(MouseEvent e) {
        int i = at(e.getX()); if (i < 0) return null;
        String why = status(i) == 0 && res != null && res.failedAt != null ? " (not reached: the program has a " + res.failedAt + " error)" : "";
        return ST[i].name + ": " + detail(i) + (time(i).isEmpty() ? "" : ", " + time(i)) + why + "  -  click to open";
    }

    @Override protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create(); Ui.quality(g);
        int w = getWidth(), pad = 20, n = ST.length, r = 14, cy = 26; double slot = (w - 2.0 * pad) / n;
        g.setColor(Ui.panel); g.fillRect(0, 0, w, getHeight());
        g.setColor(Ui.border); g.drawLine(0, getHeight() - 1, w, getHeight() - 1);
        // connectors
        for (int i = 0; i < n - 1; i++) {
            double x1 = pad + slot * (i + 0.5) + r + 5, x2 = pad + slot * (i + 1.5) - r - 5;
            g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(Ui.border); g.draw(new Line2D.Double(x1, cy, x2, cy));
            boolean lit = reveal >= i + 1.6 && status(i) == 1 && status(i + 1) != 0;
            if (reveal < i + 2 && reveal > i + 0.6 && status(i) == 1 && status(i + 1) != 0) {
                double f = Math.min(1, (reveal - (i + 0.6)) / 1.0); g.setColor(Ui.ok); g.draw(new Line2D.Double(x1, cy, x1 + (x2 - x1) * f, cy));
            } else if (lit) { g.setColor(Ui.ok); g.draw(new Line2D.Double(x1, cy, x2, cy)); }
        }
        for (int i = 0; i < n; i++) {
            double cx = pad + slot * (i + 0.5); boolean shown = reveal >= i + 0.6; int st = shown ? status(i) : 0;
            // soft highlight behind the stage whose view is open
            if (active(i)) { g.setColor(Ui.alpha(Ui.accent, Ui.dark ? 34 : 22)); g.fill(new RoundRectangle2D.Double(cx - slot / 2 + 3, 5, slot - 6, getHeight() - 11, 14, 14)); }
            else if (hover == i) { g.setColor(Ui.alpha(Ui.muted, 26)); g.fill(new RoundRectangle2D.Double(cx - slot / 2 + 3, 5, slot - 6, getHeight() - 11, 14, 14)); }
            // pulse while this stage is being revealed
            if (reveal < 90 && reveal >= i && reveal < i + 1.6) {
                double f = (reveal - i) / 1.6; g.setColor(Ui.alpha(st == 2 ? Ui.err : Ui.ok, (int) (110 * (1 - f)))); double rr = r + 3 + 9 * f; g.fill(new Ellipse2D.Double(cx - rr, cy - rr, rr * 2, rr * 2));
            }
            Color fill = st == 1 ? Ui.ok : st == 2 ? Ui.err : Ui.panel2, line = st == 1 ? Ui.ok : st == 2 ? Ui.err : Ui.border;
            Ellipse2D c = new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2);
            g.setColor(fill); g.fill(c);
            if (st == 0) { g.setColor(line); g.setStroke(new BasicStroke(1.4f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10, new float[]{3, 3}, 0)); g.draw(c); }
            Color mark = st == 0 ? Ui.muted : (Ui.dark ? new Color(0x10131A) : Color.WHITE);
            g.setColor(mark); g.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            if (st == 1) { g.draw(new Line2D.Double(cx - 5, cy + 0.5, cx - 1.5, cy + 4)); g.draw(new Line2D.Double(cx - 1.5, cy + 4, cx + 5.5, cy - 4)); }
            else if (st == 2) { g.draw(new Line2D.Double(cx - 4.5, cy - 4.5, cx + 4.5, cy + 4.5)); g.draw(new Line2D.Double(cx - 4.5, cy + 4.5, cx + 4.5, cy - 4.5)); }
            else { g.setFont(Ui.sans(Font.BOLD, 12f)); FontMetrics fm = g.getFontMetrics(); String s = String.valueOf(i + 1); g.drawString(s, (float) (cx - fm.stringWidth(s) / 2.0), (float) (cy + (fm.getAscent() - fm.getDescent()) / 2.0 + 0.5)); }
            // labels
            g.setFont(Ui.sans(Font.BOLD, 12.5f)); g.setColor(st == 0 && shown ? Ui.muted : Ui.text); FontMetrics fm = g.getFontMetrics();
            g.drawString(ST[i].name, (float) (cx - fm.stringWidth(ST[i].name) / 2.0), cy + r + 17);
            g.setFont(Ui.sans(Font.PLAIN, 11.5f)); g.setColor(st == 2 ? Ui.err : Ui.muted); fm = g.getFontMetrics();
            String d = shown ? detail(i) : "", t = shown ? time(i) : "";
            if (!d.isEmpty()) g.drawString(d, (float) (cx - fm.stringWidth(d) / 2.0), cy + r + 32);
            if (!t.isEmpty()) { g.setFont(Ui.sans(Font.PLAIN, 10.5f)); g.setColor(Ui.alpha(Ui.muted, 190)); fm = g.getFontMetrics(); g.drawString(t, (float) (cx - fm.stringWidth(t) / 2.0), cy + r + 45); }
        }
        g.dispose();
    }
}
