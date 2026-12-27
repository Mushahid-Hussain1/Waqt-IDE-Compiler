package waqt.ui;

import waqt.*;
import javax.swing.*;
import java.awt.*;
import java.awt.geom.*;
import java.util.*;
import java.util.List;

/** Result of running the program: a weekly grid and a list. */
public final class TimetableView extends View {
    private static final String[] DAYS = {"Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"};
    @Override public String id() { return "timetable"; }
    @Override public String title() { return "Timetable"; }
    @Override public String phase() { return "run"; }

    @Override public void refresh() {
        WaqtCompiler.Result r = res(); if (r == null) return;
        if (r.run == null) { setContent(notReached("run")); return; }
        Ui.Page p = Ui.page();
        p.add(Ui.h1("Timetable (what the program built)"));
        p.add(Ui.lead("This is the result of running the target code on the virtual machine. Each block is one class. A red border means it overlaps another class."));
        p.add(Ui.gap(8));
        List<VM.Row> rows = r.run.timetable;
        if (rows.isEmpty()) { p.add(Ui.para("No classes yet. Add a class such as  Math Mon 9-10;")); setContent(Ui.scrollPage(p)); return; }
        p.add(Ui.wrap(Ui.stat("" + rows.size(), "classes"), Ui.stat("" + new HashSet<>(rows.stream().map(x -> x.subject.toLowerCase()).toList()).size(), "subjects"), Ui.stat("" + r.run.steps, "VM steps")));
        p.add(Ui.gap(8));
        Grid g = new Grid(rows); JScrollPane sp = Ui.scroll(g); sp.setAlignmentX(Component.LEFT_ALIGNMENT); sp.setBorder(BorderFactory.createLineBorder(Ui.border)); sp.getViewport().setBackground(Ui.panel);
        sp.setPreferredSize(new Dimension(300, g.pxHeight() + 40)); sp.setMaximumSize(new Dimension(Integer.MAX_VALUE, g.pxHeight() + 40)); sp.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED);
        p.add(sp);

        p.add(Ui.h2("As a list"));
        int shown = Math.min(2000, rows.size()); Object[][] data = new Object[shown][];
        for (int i = 0; i < shown; i++) { VM.Row x = rows.get(i); data[i] = new Object[]{DAYS[x.day], Lang.hhmm(x.start) + "-" + Lang.hhmm(x.end), x.subject, x.room, x.teacher}; }
        p.add(Ui.tableBox(new String[]{"Day", "Time", "Subject", "Room", "By"}, data, 70, 130, 220, 110, 140));
        if (rows.size() > shown) p.add(Ui.small("Only the first " + shown + " classes are listed."));
        setContent(Ui.scrollPage(p));
    }

    /** the weekly grid */
    static final class Grid extends JComponent implements Scrollable {
        static final double PX = 1.15; static final int LEFT = 54, HEAD = 30, MINCOL = 100;
        final List<VM.Row> rows; final List<Integer> days = new ArrayList<>(); final int lo, hi; final Set<Integer> over = new HashSet<>(); final List<String> subs = new ArrayList<>();
        Grid(List<VM.Row> rows) {
            this.rows = rows; Set<Integer> used = new HashSet<>(); int l = VM.WIN_START, h = VM.WIN_END;
            for (VM.Row x : rows) { used.add(x.day); l = Math.min(l, x.start); h = Math.max(h, x.end); }
            for (int i = 0; i < 7; i++) if (i < 5 || used.contains(i)) days.add(i);
            lo = Math.floorDiv(l, 60) * 60; hi = (int) Math.ceil(h / 60.0) * 60;
            for (VM.Row x : rows) { String k = x.subject.toLowerCase(); if (!subs.contains(k)) subs.add(k); }
            if (rows.size() <= 3000) for (int i = 0; i < rows.size(); i++) for (int j = i + 1; j < rows.size(); j++) { VM.Row a = rows.get(i), b = rows.get(j); if (a.day == b.day && a.start < b.end && b.start < a.end) { over.add(i); over.add(j); } }
            ToolTipManager.sharedInstance().registerComponent(this); setOpaque(true); setBackground(Ui.panel);
        }
        int pxHeight() { return (int) ((hi - lo) * PX) + HEAD + 10; }
        @Override public Dimension getPreferredSize() { return new Dimension(LEFT + days.size() * (MINCOL + 8), pxHeight()); }
        private double colW() { return Math.max(MINCOL, (getWidth() - LEFT - 8) / (double) days.size()); }
        private Rectangle2D[] rects(int i) {
            VM.Row x = rows.get(i); int dcol = days.indexOf(x.day); if (dcol < 0) return null;
            List<VM.Row> same = new ArrayList<>(); for (VM.Row y : rows) if (y.day == x.day && y.start < x.end && x.start < y.end) same.add(y);
            int idx = same.indexOf(x); double w = colW() / same.size(); double cx = LEFT + dcol * colW();
            return new Rectangle2D[]{new Rectangle2D.Double(cx + idx * w + 2, HEAD + (x.start - lo) * PX, w - 4, Math.max(18, (x.end - x.start) * PX - 2))};
        }
        @Override public String getToolTipText(java.awt.event.MouseEvent e) {
            for (int i = rows.size() - 1; i >= 0; i--) { Rectangle2D[] r = rects(i); if (r != null && r[0].contains(e.getPoint())) return VM.rowText(rows.get(i)); } return null;
        }
        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create(); Ui.quality(g); g.setColor(Ui.panel); g.fillRect(0, 0, getWidth(), getHeight());
            double cw = colW(); Font hf = Ui.sans(Font.BOLD, 13f), tf = Ui.sans(Font.PLAIN, 11f);
            for (int k = 0; k <= (hi - lo) / 60; k++) { double y = HEAD + k * 60 * PX; g.setColor(Ui.border); g.draw(new Line2D.Double(LEFT, y, LEFT + cw * days.size(), y)); g.setFont(tf); g.setColor(Ui.muted); String s = Lang.hhmm(lo + k * 60); g.drawString(s, LEFT - 8 - g.getFontMetrics().stringWidth(s), (float) y + 4); }
            for (int d = 0; d < days.size(); d++) { double x = LEFT + d * cw; g.setColor(Ui.border); g.draw(new Line2D.Double(x, HEAD - 4, x, HEAD + (hi - lo) * PX)); g.setFont(hf); g.setColor(Ui.text); String s = DAYS[days.get(d)]; g.drawString(s, (float) (x + (cw - g.getFontMetrics().stringWidth(s)) / 2), 19); }
            g.setColor(Ui.border); g.draw(new Line2D.Double(LEFT, HEAD - 4, LEFT + cw * days.size(), HEAD - 4));
            Font bf = Ui.sans(Font.BOLD, 11.5f), nf = Ui.sans(Font.PLAIN, 11f);
            for (int i = 0; i < rows.size(); i++) {
                Rectangle2D[] rr = rects(i); if (rr == null) continue; Rectangle2D r = rr[0]; VM.Row x = rows.get(i);
                Color f = Ui.nameColor(x.subject), e = Ui.nameColorEdge(x.subject); RoundRectangle2D rrr = new RoundRectangle2D.Double(r.getX(), r.getY(), r.getWidth(), r.getHeight(), 8, 8);
                g.setColor(f); g.fill(rrr); g.setColor(over.contains(i) ? Ui.err : e); g.setStroke(new BasicStroke(over.contains(i) ? 2.2f : 1f)); g.draw(rrr);
                Shape old = g.getClip(); g.clip(rrr); g.setColor(Ui.dark ? Color.WHITE : new Color(0x1B2530)); float ty = (float) r.getY() + 14;
                g.setFont(bf); g.drawString(x.subject, (float) r.getX() + 6, ty); ty += 13; g.setFont(nf);
                g.drawString(Lang.hhmm(x.start) + "-" + Lang.hhmm(x.end), (float) r.getX() + 6, ty); ty += 13;
                if (!x.room.equals("-")) { g.drawString(x.room, (float) r.getX() + 6, ty); ty += 13; } if (!x.teacher.equals("-")) g.drawString(x.teacher, (float) r.getX() + 6, ty);
                g.setClip(old);
            }
            g.dispose();
        }
        public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 20; }
        public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return 120; }
        public boolean getScrollableTracksViewportWidth() { return getParent() instanceof JViewport && ((JViewport) getParent()).getWidth() > getPreferredSize().width; }
        public boolean getScrollableTracksViewportHeight() { return false; }
    }
}
