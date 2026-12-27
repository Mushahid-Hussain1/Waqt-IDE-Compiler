package waqt.ui;

import waqt.*;
import javax.swing.*;
import javax.swing.event.*;
import javax.swing.text.*;
import javax.swing.undo.UndoManager;
import java.awt.*;
import java.awt.event.*;
import java.util.*;
import java.util.List;
import java.util.function.Consumer;

/** The program editor: line numbers, syntax colours, wavy underline under errors. */
public final class CodeEditor extends JPanel {
    private final JTextPane pane;
    private final StyledDocument doc;
    private final Gutter gutter = new Gutter();
    private final JScrollPane scroll;
    private final UndoManager undo = new UndoManager();
    private final javax.swing.Timer hl;
    private boolean busy;
    private Consumer<String> onChange = s -> {};
    private List<Problem> problems = new ArrayList<>(); private String problemText = "";
    private final Set<Integer> errLines = new HashSet<>(), warnLines = new HashSet<>();
    private Consumer<int[]> onCaret = a -> {};
    private List<Semantic.Warning> warns = new ArrayList<>();

    private final SimpleAttributeSet base = new SimpleAttributeSet(), aKw = new SimpleAttributeSet(), aDay = new SimpleAttributeSet(), aTime = new SimpleAttributeSet(),
        aStr = new SimpleAttributeSet(), aCom = new SimpleAttributeSet(), aPunct = new SimpleAttributeSet();

    public CodeEditor() {
        super(new BorderLayout());
        pane = new JTextPane() {
            @Override public boolean getScrollableTracksViewportWidth() { return getUI().getPreferredSize(this).width <= getParent().getWidth(); }
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setColor(Ui.panel); g2.fillRect(0, 0, getWidth(), getHeight());
                try {
                    Rectangle r = modelToView2D(getCaretPosition()).getBounds();
                    g2.setColor(Ui.blend(Ui.panel, Ui.accentSoft, .55)); g2.fillRect(0, r.y, getWidth(), r.height);
                } catch (BadLocationException ignored) { }
                g2.dispose();
                super.paintComponent(g);
                Graphics2D g3 = (Graphics2D) g.create(); Ui.quality(g3); paintOverlay(g3); g3.dispose();
            }
        };
        pane.setOpaque(false);
        pane.setFont(Ui.mono(14f)); pane.setForeground(Ui.text); pane.setCaretColor(Ui.accent); pane.setSelectionColor(Ui.alpha(Ui.accent, 70)); pane.setSelectedTextColor(Ui.text);
        pane.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
        doc = pane.getStyledDocument();
        StyleConstants.setFontFamily(base, pane.getFont().getFamily()); StyleConstants.setFontSize(base, 14); StyleConstants.setForeground(base, Ui.text);
        style(aKw, Ui.kw, true, false); style(aDay, Ui.dayC, false, false); style(aTime, Ui.timeC, false, false); style(aStr, Ui.strC, false, false);
        style(aCom, Ui.comment, false, true); style(aPunct, Ui.muted, false, false);
        // tab = 2 spaces
        ((AbstractDocument) doc).setDocumentFilter(new DocumentFilter() {
            @Override public void insertString(FilterBypass fb, int off, String s, AttributeSet a) throws BadLocationException { super.insertString(fb, off, s.replace("\t", "  "), a); }
            @Override public void replace(FilterBypass fb, int off, int len, String s, AttributeSet a) throws BadLocationException { super.replace(fb, off, len, s == null ? null : s.replace("\t", "  "), a); }
        });
        doc.addUndoableEditListener(e -> { if (!busy) undo.addEdit(e.getEdit()); });
        pane.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_Z, Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx()), "undo");
        pane.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_Y, Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx()), "redo");
        pane.getActionMap().put("undo", new AbstractAction() { public void actionPerformed(ActionEvent e) { if (undo.canUndo()) undo.undo(); } });
        pane.getActionMap().put("redo", new AbstractAction() { public void actionPerformed(ActionEvent e) { if (undo.canRedo()) undo.redo(); } });
        hl = new javax.swing.Timer(60, e -> highlight()); hl.setRepeats(false);
        doc.addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { changed(); }
            public void removeUpdate(DocumentEvent e) { changed(); }
            public void changedUpdate(DocumentEvent e) { }
        });
        pane.addCaretListener(e -> { gutter.repaint(); pane.repaint(); onCaret.accept(lineCol()); });
        scroll = Ui.scroll(pane); scroll.setRowHeaderView(gutter); scroll.getViewport().setBackground(Ui.panel);
        add(scroll, BorderLayout.CENTER);
    }

    private static void style(SimpleAttributeSet a, Color c, boolean bold, boolean italic) {
        StyleConstants.setForeground(a, c); StyleConstants.setBold(a, bold); StyleConstants.setItalic(a, italic);
    }
    private void changed() { if (busy) return; hl.restart(); pane.repaint(); gutter.revalidate(); gutter.repaint(); onChange.accept(pane.getText().replace("\r\n", "\n")); }

    public void onChange(Consumer<String> c) { onChange = c; }
    public void onCaret(Consumer<int[]> c) { onCaret = c; }
    public String getText() { return text(); }
    private String text() { try { return doc.getText(0, doc.getLength()); } catch (BadLocationException e) { return ""; } }
    public void requestEditorFocus() { pane.requestFocusInWindow(); }

    public void setText(String s) {
        busy = true;
        try { doc.remove(0, doc.getLength()); doc.insertString(0, s, null); } catch (BadLocationException ignored) { }
        busy = false; undo.discardAllEdits(); pane.setCaretPosition(0);
        highlight(); gutter.revalidate(); gutter.repaint(); onChange.accept(s);
    }

    /** colour the text with the lexer */
    private void highlight() {
        String s = text(); busy = true;
        try {
            doc.setCharacterAttributes(0, s.length(), base, true);
            Lexer.Result lx = Lexer.lex(s);
            for (int[] c : lx.comments) doc.setCharacterAttributes(c[0], c[1] - c[0], aCom, false);
            for (Tok t : lx.tokens) {
                if (t.end <= t.start) continue;
                SimpleAttributeSet a = null;
                switch (t.cat) { case "keyword": a = aKw; break; case "day": a = aDay; break; case "time": a = aTime; break; case "text": a = aStr; break; case "delimiter": case "separator": a = aPunct; break; default: }
                if (a != null) doc.setCharacterAttributes(t.start, t.end - t.start, a, false);
            }
        } finally { busy = false; }
        applyProblems();
    }

    /** problems of the last compile: wavy underlines and marks beside the line numbers */
    public void setProblems(List<Problem> errors, List<Semantic.Warning> warnings) {
        problems = errors == null ? new ArrayList<>() : errors; warns = warnings == null ? new ArrayList<>() : warnings; problemText = text();
        errLines.clear(); warnLines.clear();
        for (Problem p : problems) errLines.add(p.line);
        if (warnings != null) for (Semantic.Warning w : warnings) warnLines.add(w.line);
        applyProblems(); gutter.repaint(); pane.repaint();
    }
    private void applyProblems() {
        Highlighter h = pane.getHighlighter(); h.removeAllHighlights();
        int n = doc.getLength();
        // the problems belong to the text that was compiled: while the text has been edited since, show no marks (they would sit on the wrong characters)
        boolean current = text().equals(problemText);
        for (Problem p : current ? problems : new ArrayList<Problem>()) {
            int s = p.start > 0 || p.line == 1 && p.col == 1 ? p.start : offset(p.line, p.col);
            if (s >= n) s = Math.max(0, n - 1);
            int e = Math.min(n, s + Math.max(1, p.len));
            if (e <= s) continue;
            try { h.addHighlight(s, e, new Squiggle()); } catch (BadLocationException ignored) { }
        }
    }
    /** empty-editor hint and the message of each problem at the end of its line */
    private void paintOverlay(Graphics2D g) {
        try {
            if (doc.getLength() == 0) {
                Rectangle r = modelRect(0); g.setFont(Ui.mono(Font.ITALIC, 14f)); g.setColor(Ui.comment);
                g.drawString("Try:  Math Mon 9-10 room A1 by Ali;", r.x + 2, r.y + g.getFontMetrics().getAscent());
                return;
            }
            Set<Integer> done = new HashSet<>(); String s = text();
            List<Object[]> items = new ArrayList<>();
            if (s.equals(problemText)) {
                for (Problem p : problems) items.add(new Object[]{p.line, p.msg, true});
                for (Semantic.Warning w : warns) items.add(new Object[]{w.line, w.msg, false});
            }
            for (Object[] it : items) {
                int line = (Integer) it[0]; if (!done.add(line)) continue;
                int from = offset(line, 1), nl = s.indexOf('\n', from), end = nl < 0 ? s.length() : nl;
                Rectangle r = modelRect(end); boolean err = (Boolean) it[2];
                g.setFont(Ui.sans(Font.PLAIN, 11.5f)); FontMetrics fm = g.getFontMetrics();
                String t = String.valueOf(it[1]); int x = r.x + 20, avail = pane.getWidth() - x - 14;
                if (avail < 110) continue;
                while (fm.stringWidth(t) > avail - 32 && t.length() > 6) t = t.substring(0, t.length() - 2) + "…";
                int pw = fm.stringWidth(t) + 32, ph = Math.min(r.height - 2, fm.getHeight() + 4), py = r.y + (r.height - ph) / 2;
                g.setColor(Ui.alpha(err ? Ui.err : Ui.warn, Ui.dark ? 46 : 30)); g.fillRoundRect(x, py, pw, ph, ph, ph);
                g.setColor(err ? Ui.err : Ui.warn); Ui.drawIcon(g, err ? "cross" : "warn", x + 7, py + (ph - 11) / 2, 11, err ? Ui.err : Ui.warn); g.drawString(t, x + 24, py + (ph - fm.getHeight()) / 2 + fm.getAscent());
            }
        } catch (BadLocationException ignored) { }
    }
    private Rectangle modelRect(int off) throws BadLocationException { return pane.modelToView2D(Math.min(off, doc.getLength())).getBounds(); }

    private int offset(int line, int col) {
        String s = text(); int l = 1, i = 0;
        while (l < line && i < s.length()) { if (s.charAt(i) == '\n') l++; i++; }
        return Math.min(s.length(), i + col - 1);
    }
    private static final class Squiggle implements Highlighter.HighlightPainter {
        public void paint(Graphics g0, int p0, int p1, Shape bounds, JTextComponent c) {
            try {
                Graphics2D g = (Graphics2D) g0.create(); g.setColor(Ui.err); g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                Rectangle a = c.modelToView2D(p0).getBounds(), b = c.modelToView2D(p1).getBounds();
                int y = a.y + a.height - 2;
                if (a.y == b.y) squig(g, a.x, b.x > a.x ? b.x : a.x + 7, y);
                else { Insets in = c.getInsets(); squig(g, a.x, c.getWidth() - in.right, y); }
                g.dispose();
            } catch (BadLocationException ignored) { }
        }
        private void squig(Graphics2D g, int x0, int x1, int y) {
            g.setStroke(new BasicStroke(1.3f)); int[] xs = new int[Math.max(2, (x1 - x0) / 2 + 2)], ys = new int[xs.length]; int k = 0;
            for (int x = x0; x <= x1 && k < xs.length; x += 2, k++) { xs[k] = x; ys[k] = y + ((k % 2 == 0) ? 0 : 2); }
            g.drawPolyline(xs, ys, k);
        }
    }

    /** put the cursor on a line/column and select the token there */
    public void goTo(int line, int col) {
        int off = offset(Math.max(1, line), Math.max(1, col));
        pane.requestFocusInWindow(); pane.setCaretPosition(off);
        try { java.awt.geom.Rectangle2D r = pane.modelToView2D(off); pane.scrollRectToVisible(new Rectangle((int) r.getX(), (int) r.getY() - 40, 10, (int) r.getHeight() + 80)); } catch (BadLocationException ignored) { }
    }
    public int[] lineCol() {
        int pos = pane.getCaretPosition(); String s = text(); int line = 1, last = 0;
        for (int i = 0; i < pos && i < s.length(); i++) if (s.charAt(i) == '\n') { line++; last = i + 1; }
        return new int[]{line, pos - last + 1};
    }
    public int lineCount() { String s = text(); int n = 1; for (int i = 0; i < s.length(); i++) if (s.charAt(i) == '\n') n++; return n; }
    public JTextPane pane() { return pane; }

    /* ---------------- line numbers ---------------- */
    private final class Gutter extends JComponent {
        Gutter() { setOpaque(true); }
        @Override public Dimension getPreferredSize() { int digits = String.valueOf(Math.max(9, lineCount())).length(); return new Dimension(getFontMetrics(Ui.mono(12f)).charWidth('0') * digits + 34, 10); }
        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create(); Ui.quality(g);
            g.setColor(Ui.blend(Ui.panel, Ui.panel2, .6)); g.fillRect(0, 0, getWidth(), getHeight());
            g.setColor(Ui.border); g.drawLine(getWidth() - 1, 0, getWidth() - 1, getHeight());
            g.setFont(Ui.mono(12f)); FontMetrics fm = g.getFontMetrics();
            Rectangle clip = g.getClipBounds(); String s = text(); int line = 1, start = 0, cur = lineCol()[0];
            try {
                while (start <= s.length()) {
                    java.awt.geom.Rectangle2D r = pane.modelToView2D(Math.min(start, s.length()));
                    // the gutter is the row header: its coordinates follow the text pane, so no offset is needed
                    int y = (int) r.getY(), h = (int) r.getHeight();
                    if (y + h >= clip.y && y <= clip.y + clip.height) {
                        boolean isCur = line == cur;
                        g.setColor(isCur ? Ui.text : Ui.muted);
                        String n = String.valueOf(line);
                        g.drawString(n, getWidth() - 12 - fm.stringWidth(n), y + (h - fm.getHeight()) / 2 + fm.getAscent());
                        if (errLines.contains(line)) { g.setColor(Ui.err); g.fillOval(7, y + h / 2 - 3, 7, 7); }
                        else if (warnLines.contains(line)) { g.setColor(Ui.warn); g.fillOval(7, y + h / 2 - 3, 7, 7); }
                    }
                    int nl = s.indexOf('\n', start);
                    if (nl < 0) break;
                    start = nl + 1; line++;
                }
            } catch (BadLocationException ignored) { }
            g.dispose();
        }
    }
}
