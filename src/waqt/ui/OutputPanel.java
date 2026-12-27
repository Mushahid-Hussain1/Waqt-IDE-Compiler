package waqt.ui;

import waqt.*;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.util.*;
import java.util.List;
import java.util.regex.*;

/** Under the editor: the problems (each with the line of code and a marker under the exact place; click to jump) or the output of the program. */
public final class OutputPanel extends JPanel {
    private final Session ses;
    private final Ui.Page body = Ui.page();
    private final JScrollPane sp;
    private List<String> lines = new ArrayList<>();

    public OutputPanel(Session ses) {
        super(new BorderLayout()); this.ses = ses; setBackground(Ui.bg);
        body.setBorder(new EmptyBorder(6, 2, 12, 6));
        sp = Ui.scroll(body); sp.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        add(sp, BorderLayout.CENTER);
    }

    public void update(WaqtCompiler.Result r) {
        body.removeAll();
        if (r == null) { body.revalidate(); body.repaint(); return; }
        lines = new ArrayList<>(Arrays.asList(r.source.replace("\r", "").split("\n", -1)));

        if (!r.problems.isEmpty()) {
            int n = r.problems.size();
            body.add(header(n + (n == 1 ? " problem" : " problems"), r.failedAt != null ? "stopped at the " + r.failedAt + " phase" : "", Ui.ERR));
            for (Problem p : r.problems) body.add(card(p.phase, p.line, p.col, Math.max(1, p.len), p.msg, Ui.err, Ui.errSoft));
        } else {
            int classes = r.run == null ? 0 : r.run.timetable.size();
            body.add(header("Output", classes + (classes == 1 ? " class" : " classes") + " in the timetable", Ui.OK));
            boolean any = false;
            if (r.run != null) for (VM.Out o : r.run.output) { any = true; body.add(outputRow(o)); body.add(Ui.gap(6)); }
            if (!any) body.add(Ui.lead("Compiled and ran. Add  free Mon;  or  clash;  at the end of the program to ask a question."));
        }
        if (!r.warnings.isEmpty()) {
            body.add(Ui.gap(8)); body.add(header(r.warnings.size() + (r.warnings.size() == 1 ? " warning" : " warnings"), "the program still runs", Ui.WARN));
            int shown = 0;
            for (Semantic.Warning w : r.warnings) {
                if (shown++ >= 30) { body.add(Ui.small("… and " + (r.warnings.size() - 30) + " more warnings (see the Semantic view)")); break; }
                body.add(card("warning", w.line, 1, 0, w.msg, Ui.warn, Ui.warnSoft));
            }
        }
        body.add(Box.createVerticalGlue());
        body.revalidate(); body.repaint();
        sp.getVerticalScrollBar().setValue(0);
    }

    private JComponent header(String title, String note, int kind) {
        JPanel h = new JPanel(new BorderLayout()); h.setOpaque(false); h.setAlignmentX(Component.LEFT_ALIGNMENT); h.setBorder(new EmptyBorder(2, 4, 8, 4));
        h.add(Ui.label(title, Font.BOLD, 14f, Ui.chipFg(kind)), BorderLayout.WEST);
        if (!note.isEmpty()) h.add(Ui.label(note, Font.PLAIN, 12f, Ui.muted), BorderLayout.EAST);
        h.setMaximumSize(new Dimension(Integer.MAX_VALUE, h.getPreferredSize().height + 2));
        return h;
    }

    /* ---------------- program output ---------------- */
    private static final Pattern FREE = Pattern.compile("^free (\\w+): (.*)$");
    private static final Pattern RANGE = Pattern.compile("(\\d\\d):(\\d\\d)-(\\d\\d):(\\d\\d)");

    private JComponent outputRow(VM.Out o) {
        if (o.kind.equals("free")) {
            Matcher m = FREE.matcher(o.text);
            if (m.matches()) {
                List<int[]> gaps = new ArrayList<>(); Matcher rm = RANGE.matcher(m.group(2));
                while (rm.find()) gaps.add(new int[]{Integer.parseInt(rm.group(1)) * 60 + Integer.parseInt(rm.group(2)), Integer.parseInt(rm.group(3)) * 60 + Integer.parseInt(rm.group(4))});
                return new FreeBar(m.group(1), gaps, m.group(2).contains("(no classes)"));
            }
        }
        if (o.kind.equals("clash")) return o.text.toLowerCase(Locale.ROOT).contains("no clash") ? textCard("check", o.text, Ui.ok, Ui.okSoft) : textCard("warn", o.text, Ui.warn, Ui.warnSoft);
        return textCard("chev", o.text, Ui.accent, Ui.accentSoft);
    }

    private JComponent textCard(String icon, String text, Color fg, Color bg) {
        JPanel row = new JPanel(new BorderLayout(10, 0)) {
            @Override protected void paintComponent(Graphics g0) { Graphics2D g = (Graphics2D) g0.create(); Ui.quality(g); g.setColor(Ui.alpha(bg, 190)); g.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12); g.setColor(fg); g.fillRoundRect(0, 6, 3, getHeight() - 12, 3, 3); g.dispose(); }
            @Override public Dimension getMaximumSize() { return new Dimension(Integer.MAX_VALUE, getPreferredSize().height); }
        };
        row.setOpaque(false); row.setAlignmentX(Component.LEFT_ALIGNMENT); row.setBorder(new EmptyBorder(9, 14, 9, 12));
        JPanel ic = new JPanel(new BorderLayout()); ic.setOpaque(false); ic.add(Ui.mark(icon, fg), BorderLayout.NORTH); row.add(ic, BorderLayout.WEST);
        JTextArea t = new JTextArea(text); t.setEditable(false); t.setOpaque(false); t.setLineWrap(true); t.setWrapStyleWord(true); t.setFont(Ui.mono(12.5f)); t.setForeground(Ui.text); t.setBorder(null);
        row.add(t, BorderLayout.CENTER);
        return row;
    }

    /** one day of the free-time answer, drawn as a bar from 08:00 to 18:00 */
    private final class FreeBar extends JComponent {
        final String day; final List<int[]> gaps; final boolean empty;
        FreeBar(String day, List<int[]> gaps, boolean empty) { this.day = day; this.gaps = gaps; this.empty = empty; setAlignmentX(Component.LEFT_ALIGNMENT); setOpaque(false); setToolTipText("Free periods on " + day + " between 08:00 and 18:00"); }
        @Override public Dimension getPreferredSize() { return new Dimension(200, 62); }
        @Override public Dimension getMaximumSize() { return new Dimension(Integer.MAX_VALUE, 62); }
        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create(); Ui.quality(g); int w = getWidth(), h = getHeight();
            g.setColor(Ui.panel); g.fillRoundRect(0, 0, w - 1, h - 1, 12, 12); g.setColor(Ui.border); g.drawRoundRect(0, 0, w - 1, h - 1, 12, 12);
            g.setFont(Ui.sans(Font.BOLD, 13f)); g.setColor(Ui.text); g.drawString("Free " + day, 14, 22);
            g.setFont(Ui.sans(Font.PLAIN, 11.5f)); g.setColor(Ui.muted); String note = empty ? "no classes" : gaps.size() + (gaps.size() == 1 ? " free period" : " free periods"); FontMetrics fm = g.getFontMetrics(); g.drawString(note, w - 14 - fm.stringWidth(note), 22);
            int x0 = 14, x1 = w - 14, y = 31, bh = 14; double sc = (x1 - x0) / (double) (VM.WIN_END - VM.WIN_START);
            g.setColor(Ui.panel2); g.fillRoundRect(x0, y, x1 - x0, bh, 8, 8);
            g.setColor(Ui.alpha(Ui.warn, 90)); // busy time shows as a darker track behind the green parts
            g.fillRoundRect(x0, y, x1 - x0, bh, 8, 8);
            for (int[] gp : gaps) {
                int a = x0 + (int) ((gp[0] - VM.WIN_START) * sc), b = x0 + (int) ((gp[1] - VM.WIN_START) * sc);
                g.setColor(Ui.ok); g.fillRoundRect(a, y, Math.max(4, b - a), bh, 8, 8);
            }
            g.setFont(Ui.sans(Font.PLAIN, 10.5f)); g.setColor(Ui.muted); fm = g.getFontMetrics();
            for (int hr = 8; hr <= 18; hr += 2) { int x = x0 + (int) ((hr * 60 - VM.WIN_START) * sc); String s = String.format("%02d", hr); g.setColor(Ui.alpha(Ui.muted, 120)); g.drawLine(x, y + bh, x, y + bh + 3); g.setColor(Ui.muted); g.drawString(s, x - fm.stringWidth(s) / 2, y + bh + 14); }
            g.dispose();
        }
    }

    /* ---------------- problems ---------------- */
    private JComponent card(String phase, int line, int col, int len, String msg, Color fg, Color bg) {
        JPanel c = new JPanel() {
            boolean hover;
            { setLayout(new BoxLayout(this, BoxLayout.Y_AXIS)); addMouseListener(new MouseAdapter() { public void mouseEntered(MouseEvent e) { hover = true; repaint(); } public void mouseExited(MouseEvent e) { hover = false; repaint(); } }); }
            @Override protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create(); Ui.quality(g);
                g.setColor(hover ? Ui.panel : Ui.blend(Ui.panel, bg, .18)); g.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
                g.setColor(hover ? fg : Ui.border); g.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
                g.setColor(fg); g.fillRoundRect(0, 8, 3, getHeight() - 16, 3, 3); g.dispose();
            }
            @Override public Dimension getMaximumSize() { return new Dimension(Integer.MAX_VALUE, getPreferredSize().height); }
        };
        c.setOpaque(false); c.setAlignmentX(Component.LEFT_ALIGNMENT); c.setBorder(new EmptyBorder(10, 14, 10, 12)); c.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        boolean isWarn = phase.equals("warning");
        JPanel top = new JPanel(new BorderLayout()); top.setOpaque(false); top.setAlignmentX(Component.LEFT_ALIGNMENT);
        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0)); left.setOpaque(false);
        Ui.Chip badge = Ui.chip(phase.toUpperCase(Locale.ROOT), isWarn ? Ui.WARN : Ui.ERR); left.add(badge);
        left.add(Ui.label(isWarn ? "line " + line : "line " + line + ", column " + col, Font.BOLD, 12f, fg));
        top.add(left, BorderLayout.WEST); top.add(Ui.label("go to line  ↗", Font.PLAIN, 11.5f, Ui.muted), BorderLayout.EAST);
        top.setMaximumSize(new Dimension(Integer.MAX_VALUE, top.getPreferredSize().height));
        c.add(top); c.add(Ui.gap(6));
        Ui.WrapText t = new Ui.WrapText(msg, Ui.sans(Font.PLAIN, 13.5f), false); c.add(t);
        if (line >= 1 && line <= lines.size() && !lines.get(line - 1).isBlank()) { c.add(Ui.gap(6)); c.add(new Snippet(line, lines.get(line - 1), col, len, fg)); }
        MouseAdapter click = new MouseAdapter() { public void mouseClicked(MouseEvent e) { ses.gotoLine(line, col); } };
        addClick(c, click);
        JPanel wrap = new JPanel(new BorderLayout()); wrap.setOpaque(false); wrap.setAlignmentX(Component.LEFT_ALIGNMENT); wrap.setBorder(new EmptyBorder(0, 0, 8, 0)); wrap.add(c);
        wrap.setMaximumSize(new Dimension(Integer.MAX_VALUE, 2000));
        return wrap;
    }
    private static void addClick(Component c, MouseAdapter m) {
        c.addMouseListener(m);
        if (c instanceof Container) for (Component k : ((Container) c).getComponents()) addClick(k, m);
    }

    /** the line of the program with a marker under the place of the error */
    private static final class Snippet extends JComponent {
        final int line, col, len; final String text; final Color fg;
        Snippet(int line, String text, int col, int len, Color fg) { this.line = line; this.text = text.replace("\t", "  "); this.col = col; this.len = len; this.fg = fg; setAlignmentX(Component.LEFT_ALIGNMENT); }
        @Override public Dimension getPreferredSize() { return new Dimension(200, 44); }
        @Override public Dimension getMaximumSize() { return new Dimension(Integer.MAX_VALUE, 44); }
        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create(); Ui.quality(g); int w = getWidth(), h = getHeight();
            g.setColor(Ui.panel2); g.fillRoundRect(0, 0, w, h, 9, 9);
            Font f = Ui.mono(12.5f); g.setFont(f); FontMetrics fm = g.getFontMetrics(); int cw = fm.charWidth('0');
            String num = String.valueOf(line); int gut = 12 + fm.stringWidth("000") + 8;
            g.setColor(Ui.muted); g.drawString(num, gut - 8 - fm.stringWidth(num), 18); g.setColor(Ui.border); g.drawLine(gut, 6, gut, 22);
            int maxCh = Math.max(10, (w - gut - 18) / cw), c0 = Math.max(0, col - 1), shift = 0;
            if (c0 + Math.max(1, len) > maxCh) shift = Math.max(0, c0 - maxCh / 2);
            String shown = text.substring(Math.min(shift, text.length())); if (shown.length() > maxCh) shown = shown.substring(0, maxCh);
            int tx = gut + 10; g.setColor(Ui.text); g.drawString(shown, tx, 18);
            int ux = tx + (c0 - shift) * cw, uw = Math.max(cw, Math.min(len, Math.max(1, text.length() - c0)) * cw);
            if (c0 >= text.length()) { ux = tx + Math.min(text.length(), maxCh) * cw; uw = cw; }
            g.setColor(Ui.alpha(fg, 40)); g.fillRoundRect(ux - 1, 4, uw + 2, 19, 5, 5);
            g.setColor(fg); g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)); g.draw(new Line2D.Double(ux, 28, ux + uw, 28));
            Path2D tri = new Path2D.Double(); double mx = ux + Math.min(uw, cw) / 2.0; tri.moveTo(mx - 3.5, 36); tri.lineTo(mx + 3.5, 36); tri.lineTo(mx, 31); tri.closePath(); g.fill(tri);
            g.dispose();
        }
    }
}
