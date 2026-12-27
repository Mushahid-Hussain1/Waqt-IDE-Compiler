package waqt.ui;

import waqt.*;
import javax.swing.*;
import java.awt.*;
import java.util.*;
import java.util.List;

/** Phase 3: class table, subject table, errors, warnings, clashes, the rules checked. */
public final class SemanticView extends View {
    @Override public String id() { return "semantic"; }
    @Override public String title() { return "Semantic"; }
    @Override public String phase() { return "semantic"; }

    @Override public void refresh() {
        WaqtCompiler.Result r = res(); if (r == null) return;
        if (r.sem == null) { setContent(notReached("semantic")); return; }
        Semantic.Result sem = r.sem;
        Ui.Page p = Ui.page();
        p.add(Ui.h1("Phase 3 · Semantic analysis"));
        p.add(Ui.lead("The syntax is fine, but does the program make sense? The analyzer walks the AST, checks the rules below, builds the timetable table (one row per class) and the subject table, and looks for duplicates and clashes."));
        p.add(Ui.gap(8));
        if (sem.errors.isEmpty()) { Ui.Card c = Ui.card(Ui.iconRow("check", "No semantic errors", 14f, Ui.ok)); c.tint(Ui.okSoft, Ui.ok); p.add(c); }
        else {
            Ui.Card c = Ui.card(Ui.label(sem.errors.size() + " semantic error(s)", Font.BOLD, 14f, Ui.err), Ui.gap(6)); c.tint(Ui.errSoft, Ui.err);
            for (Problem e : sem.errors) c.add(link("<b style='color:" + Ui.hex(Ui.err) + "'>" + e.line + ":" + e.col + "</b> &nbsp; " + Ui.esc(e.msg), e.line, e.col));
            p.add(c);
        }
        if (!sem.warnings.isEmpty()) {
            p.add(Ui.gap(8)); Ui.Card c = Ui.card(Ui.label(sem.warnings.size() + " warning(s)", Font.BOLD, 14f, Ui.warn), Ui.gap(6)); c.tint(Ui.warnSoft, Ui.warn);
            int shown = 0; for (Semantic.Warning w : sem.warnings) { if (shown++ >= 40) break; c.add(link("<b style='color:" + Ui.hex(Ui.warn) + "'>line " + w.line + "</b> &nbsp; " + Ui.esc(w.msg), w.line, 1)); }
            if (sem.warnings.size() > 40) c.add(Ui.small("… and " + (sem.warnings.size() - 40) + " more"));
            p.add(c);
        }

        p.add(Ui.h2("Class table (one row per valid class)"));
        int shown = Math.min(1500, sem.slots.size()); Object[][] rows = new Object[shown][];
        for (int i = 0; i < shown; i++) { Semantic.Slot s = sem.slots.get(i);
            rows[i] = new Object[]{s.id, s.subject, s.dayName, Lang.hhmm(s.start), Lang.hhmm(s.end), s.room, s.teacher, s.line, s.written + (s.duplicateOf != null ? "   · duplicate of " + s.duplicateOf : "")}; }
        if (shown == 0) p.add(Ui.lead("No classes in this program."));
        else {
            JTable t = Ui.table(new String[]{"#", "Subject", "Day", "Start", "End", "Room", "By", "Line", "Written order"}, rows); Ui.widths(t, 44, 130, 56, 72, 72, 64, 70, 54, 200);
            Ui.onRowClick(t, row -> ses.gotoLine(sem.slots.get(row).line, 1)); p.add(Ui.tableBox(t));
            if (sem.slots.size() > shown) p.add(Ui.small("Only the first " + shown + " classes are listed."));
        }

        p.add(Ui.h2("Subject table"));
        if (sem.subjects.isEmpty()) p.add(Ui.lead("No subjects yet."));
        else {
            Object[][] sr = new Object[Math.min(800, sem.subjects.size())][];
            for (int i = 0; i < sr.length; i++) { Semantic.SubjectRow x = sem.subjects.get(i); sr[i] = new Object[]{x.name, x.classes, x.minutes, String.join(", ", x.days), x.rooms.isEmpty() ? "-" : String.join(", ", x.rooms), x.teachers.isEmpty() ? "-" : String.join(", ", x.teachers)}; }
            JTable t = Ui.table(new String[]{"Subject", "Classes", "Minutes/week", "Days", "Rooms", "Teachers"}, sr); Ui.widths(t, 160, 70, 100, 170, 140, 160);
            Ui.onRowClick(t, row -> ses.gotoLine(sem.subjects.get(row).line, 1)); p.add(Ui.tableBox(t));
        }

        p.add(Ui.h2("Clashes found while analysing (" + sem.clashes.size() + ")"));
        if (sem.clashes.isEmpty()) p.add(Ui.lead("No two classes overlap."));
        else {
            Ui.Card c = Ui.card(); int n = 0;
            for (Semantic.ClashPair k : sem.clashes) { if (n++ >= 100) break;
                c.add(Ui.html("<b>" + Ui.esc(k.a.dayName) + "</b> &nbsp; " + Ui.esc(k.a.subject) + " " + Lang.hhmm(k.a.start) + "-" + Lang.hhmm(k.a.end) + " overlaps " + Ui.esc(k.b.subject) + " " + Lang.hhmm(k.b.start) + "-" + Lang.hhmm(k.b.end)
                    + (k.sameRoom ? " · same room " + Ui.esc(k.a.room) : "") + (k.sameTeacher ? " · same teacher " + Ui.esc(k.a.teacher) : ""), 13f)); }
            if (sem.clashes.size() > 100) c.add(Ui.small("… and " + (sem.clashes.size() - 100) + " more"));
            p.add(c);
        }

        p.add(Ui.h2("Rules checked"));
        Ui.Card rc = Ui.card();
        for (String[] x : Lang.SEM_RULES) {
            JPanel row = new JPanel(new BorderLayout(10, 0)); row.setOpaque(false); row.setAlignmentX(Component.LEFT_ALIGNMENT); row.setBorder(BorderFactory.createEmptyBorder(3, 0, 3, 0));
            JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0)); left.setOpaque(false); left.setPreferredSize(new Dimension(52, 24)); left.add(Ui.chip(x[0], Ui.ACCENT));
            JPanel lw = new JPanel(new BorderLayout()); lw.setOpaque(false); lw.add(left, BorderLayout.NORTH);
            row.add(lw, BorderLayout.WEST); row.add(Ui.para(x[1]), BorderLayout.CENTER); rc.add(row);
        }
        p.add(rc);
        setContent(Ui.scrollPage(p));
    }

    private JLabel link(String html, int line, int col) {
        JLabel l = Ui.html(html, 13f); l.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)); l.setBorder(BorderFactory.createEmptyBorder(2, 0, 2, 0));
        l.addMouseListener(new java.awt.event.MouseAdapter() { public void mouseClicked(java.awt.event.MouseEvent ev) { ses.gotoLine(line, col); } });
        return l;
    }
}
