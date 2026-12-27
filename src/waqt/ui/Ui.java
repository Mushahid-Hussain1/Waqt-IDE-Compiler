package waqt.ui;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.plaf.basic.BasicScrollBarUI;
import javax.swing.table.*;
import waqt.Grammar;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.RoundRectangle2D;
import java.util.*;
import java.util.List;

/** The look of the application: colours (light and dark), fonts and a few small custom widgets. No external library is needed. */
public final class Ui {
    private Ui() {}

    /* ---------------- theme ---------------- */
    public static boolean dark = false;
    public static Color bg, panel, panel2, border, text, muted, accent, accentSoft, ok, okSoft, err, errSoft, warn, warnSoft, kw, dayC, timeC, strC, comment, shadow;
    static { setDark(false); }

    public static void setDark(boolean d) {
        dark = d;
        if (!d) {
            bg = c(0xF4F6F9); panel = c(0xFFFFFF); panel2 = c(0xF0F2F6); border = c(0xE1E5EB); text = c(0x1D2330); muted = c(0x667085);
            accent = c(0x3B5BDB); accentSoft = c(0xE7ECFF); ok = c(0x2B8A3E); okSoft = c(0xE6F6EA); err = c(0xE03131); errSoft = c(0xFDECEC);
            warn = c(0xD9730D); warnSoft = c(0xFFF1E0); kw = c(0x7048E8); dayC = c(0x0C8599); timeC = c(0xD9480F); strC = c(0x2B8A3E); comment = c(0x8A94A6); shadow = new Color(20, 30, 60, 22);
        } else {
            bg = c(0x14161B); panel = c(0x1C1F26); panel2 = c(0x242832); border = c(0x30343F); text = c(0xE6E8EC); muted = c(0x9AA3B2);
            accent = c(0x8EA2FF); accentSoft = c(0x28305A); ok = c(0x5FD07A); okSoft = c(0x1E3A28); err = c(0xFF7B7B); errSoft = c(0x4A2326);
            warn = c(0xFFB04A); warnSoft = c(0x4A3719); kw = c(0xB9A3FF); dayC = c(0x4FD1E5); timeC = c(0xFFA45C); strC = c(0x8FE3A0); comment = c(0x7D8798); shadow = new Color(0, 0, 0, 60);
        }
    }
    private static Color c(int rgb) { return new Color(rgb); }
    public static Color blend(Color a, Color b, double t) {
        return new Color((int) (a.getRed() + (b.getRed() - a.getRed()) * t), (int) (a.getGreen() + (b.getGreen() - a.getGreen()) * t), (int) (a.getBlue() + (b.getBlue() - a.getBlue()) * t));
    }
    public static Color alpha(Color c, int a) { return new Color(c.getRed(), c.getGreen(), c.getBlue(), a); }

    /* ---------------- fonts ---------------- */
    private static String sansName, monoName;
    private static String pick(String... names) {
        Set<String> have = new HashSet<>(Arrays.asList(GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()));
        for (String n : names) if (have.contains(n)) return n;
        return null;
    }
    public static Font sans(int style, float size) {
        if (sansName == null) { String p = pick("Segoe UI", "SF Pro Text", "Helvetica Neue", "Inter", "Roboto", "Noto Sans", "DejaVu Sans", "Liberation Sans"); sansName = p != null ? p : Font.SANS_SERIF; }
        return new Font(sansName, style, 1).deriveFont(style, size);
    }
    public static Font mono(float size) { return mono(Font.PLAIN, size); }
    public static Font mono(int style, float size) {
        if (monoName == null) { String p = pick("JetBrains Mono", "Cascadia Mono", "Cascadia Code", "Consolas", "Menlo", "SF Mono", "DejaVu Sans Mono", "Liberation Mono"); monoName = p != null ? p : Font.MONOSPACED; }
        return new Font(monoName, style, 1).deriveFont(style, size);
    }
    public static void quality(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
    }

    /* ---------------- plain helpers ---------------- */
    public static final int LEFT = 0, RIGHT = 1;
    public static JPanel col() { JPanel p = new JPanel(); p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS)); p.setOpaque(false); p.setAlignmentX(Component.LEFT_ALIGNMENT); return p; }
    public static JPanel row(Component... cs) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0)); p.setOpaque(false); p.setAlignmentX(Component.LEFT_ALIGNMENT);
        for (Component c : cs) p.add(c);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, p.getPreferredSize().height));
        return p;
    }
    public static Component gap(int h) { return Box.createRigidArea(new Dimension(1, h)); }
    public static <T extends JComponent> T left(T c) { c.setAlignmentX(Component.LEFT_ALIGNMENT); return c; }

    /** the font itself when it can draw every character of s, otherwise the logical Dialog font (it falls back to other fonts, so no empty boxes) */
    public static Font fit(Font f, String s) {
        if (s == null || f.canDisplayUpTo(s) < 0) return f;
        return new Font(Font.DIALOG, f.getStyle(), 1).deriveFont(f.getStyle(), f.getSize2D());
    }
    static final java.awt.font.FontRenderContext FRC_FRAC = new java.awt.font.FontRenderContext(null, RenderingHints.VALUE_TEXT_ANTIALIAS_ON, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
    /** label that paints with fractional glyph advances (even letter spacing at any Windows display scale) and is measured the same way */
    public static final class Lbl extends JLabel {
        Lbl(String s) { super(s); }
        @Override protected void paintComponent(Graphics g) { Graphics2D g2 = (Graphics2D) g.create(); quality(g2); super.paintComponent(g2); g2.dispose(); }
        @Override public Dimension getPreferredSize() {
            Dimension d = super.getPreferredSize(); String t = getText();
            if (t != null && getIcon() == null && !t.regionMatches(true, 0, "<html", 0, 5)) {
                Insets in = getInsets(); d.width = Math.max(d.width, (int) Math.ceil(getFont().getStringBounds(t, FRC_FRAC).getWidth()) + in.left + in.right + 2);
            }
            return d;
        }
    }
    public static JLabel label(String s, int style, float size, Color color) {
        JLabel l = new Lbl(s); l.setFont(fit(sans(style, size), s)); l.setForeground(color); l.setAlignmentX(Component.LEFT_ALIGNMENT); return l;
    }
    /** a painted icon followed by bold text on one line (no symbol glyphs, so it looks the same on every system) */
    public static JComponent iconRow(String icon, String text, float size, Color color) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0)); p.setOpaque(false); p.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(mark(icon, color)); p.add(label(text, Font.BOLD, size, color));
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, p.getPreferredSize().height)); return p;
    }
    /** 20 x 20 painted mark: check, cross, warn or chev */
    public static JComponent mark(String icon, Color color) {
        return new JComponent() {
            { setOpaque(false); setAlignmentX(Component.LEFT_ALIGNMENT); setAlignmentY(Component.TOP_ALIGNMENT); }
            @Override public Dimension getPreferredSize() { return new Dimension(20, 20); }
            @Override public Dimension getMaximumSize() { return getPreferredSize(); }
            @Override protected void paintComponent(Graphics g) { Graphics2D g2 = (Graphics2D) g; drawIcon(g2, icon, 3, 3, 14, color); }
        };
    }
    public static JLabel h1(String s) { JLabel l = label(s, Font.BOLD, 21f, text); l.setBorder(new EmptyBorder(0, 0, 4, 0)); return l; }
    public static JLabel h2(String s) { JLabel l = label(s, Font.BOLD, 15f, text); l.setBorder(new EmptyBorder(16, 0, 6, 0)); return l; }
    public static JLabel small(String s) { return label(s, Font.PLAIN, 12f, muted); }

    /** wrapped paragraph that follows the width of its parent */
    public static final class WrapText extends JComponent {
        private String str; private Font font, baseFont; private boolean mutedColor; private int lastW = -1; private List<String> lines = new ArrayList<>();
        WrapText(String t, Font f, boolean muted) { str = t; font = fit(f, t); baseFont = f; mutedColor = muted; setAlignmentX(Component.LEFT_ALIGNMENT); setOpaque(false); }
        public void setText(String t) { str = t; font = fit(baseFont, t); lastW = -1; revalidate(); repaint(); }
        private int width() { int w = getWidth(); if (w <= 0 && getParent() != null) w = getParent().getWidth() - 40; return w <= 40 ? 640 : w; }
        private void wrap(int w) {
            lines = new ArrayList<>(); w -= 3;
            for (String para : str.split("\n", -1)) {
                StringBuilder cur = new StringBuilder();
                for (String word : para.split(" ", -1)) {
                    String t = cur.length() == 0 ? word : cur + " " + word;
                    if (sw(t) > w && cur.length() > 0) { lines.add(cur.toString()); cur = new StringBuilder(word); } else cur = new StringBuilder(t);
                }
                lines.add(cur.toString());
            }
        }
        private static final java.awt.font.FontRenderContext FRC = new java.awt.font.FontRenderContext(null, RenderingHints.VALUE_TEXT_ANTIALIAS_ON, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        private double sw(String t) { return font.getStringBounds(t, FRC).getWidth(); }
        private int lineH() { java.awt.font.LineMetrics lm = font.getLineMetrics("Ag", FRC); return (int) Math.ceil(lm.getAscent() + lm.getDescent() + lm.getLeading()) + 3; }
        @Override public Dimension getPreferredSize() { int w = width(); wrap(w); lastW = w; int lh = lineH(); return new Dimension(w, lines.size() * lh + 4); }
        @Override public Dimension getMaximumSize() { return new Dimension(Integer.MAX_VALUE, getPreferredSize().height); }
        @Override public Dimension getMinimumSize() { return new Dimension(40, getPreferredSize().height); }
        @Override public void setBounds(int x, int y, int w, int h) { super.setBounds(x, y, w, h); if (w != lastW && w > 0) { lastW = w; revalidate(); } }
        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create(); quality(g); g.setFont(font); g.setColor(mutedColor ? muted : text);
            wrap(Math.max(40, getWidth())); int lh = lineH(), y = (int) Math.ceil(font.getLineMetrics("Ag", FRC).getAscent()) + 2;
            for (String s : lines) { g.drawString(s, 0, y); y += lh; }
            g.dispose();
        }
    }
    public static WrapText para(String s) { return new WrapText(s, sans(Font.PLAIN, 13.5f), false); }
    public static WrapText lead(String s) { return new WrapText(s, sans(Font.PLAIN, 13.5f), true); }

    /* ---------------- card ---------------- */
    public static class Card extends JPanel {
        private Color fill, line; private int radius = 12;
        public Card() { this(null, null); }
        public Card(Color fill, Color line) { this.fill = fill; this.line = line; setOpaque(false); setLayout(new BoxLayout(this, BoxLayout.Y_AXIS)); setBorder(new EmptyBorder(12, 14, 12, 14)); setAlignmentX(Component.LEFT_ALIGNMENT); }
        public Card tint(Color f, Color l) { fill = f; line = l; repaint(); return this; }
        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create(); quality(g);
            RoundRectangle2D r = new RoundRectangle2D.Double(0.5, 0.5, getWidth() - 1, getHeight() - 1, radius, radius);
            g.setColor(fill != null ? fill : panel); g.fill(r); g.setColor(line != null ? line : border); g.draw(r); g.dispose();
        }
        @Override public Dimension getMaximumSize() { return new Dimension(Integer.MAX_VALUE, getPreferredSize().height); }
    }
    public static Card card(Component... cs) { Card c = new Card(); for (Component x : cs) { if (x instanceof JComponent) ((JComponent) x).setAlignmentX(Component.LEFT_ALIGNMENT); c.add(x); } return c; }

    /* ---------------- chips and buttons ---------------- */
    public static final int NEUTRAL = 0, OK = 1, ERR = 2, WARN = 3, ACCENT = 4;
    public static Color chipFg(int kind) { switch (kind) { case OK: return ok; case ERR: return err; case WARN: return warn; case ACCENT: return accent; default: return muted; } }
    public static Color chipBg(int kind) { switch (kind) { case OK: return okSoft; case ERR: return errSoft; case WARN: return warnSoft; case ACCENT: return accentSoft; default: return panel2; } }

    public static final class Chip extends JComponent {
        private String text; private int kind; private Font font = sans(Font.BOLD, 11.5f);
        public Chip(String t, int kind) { text = t; font = fit(font, t); this.kind = kind; setOpaque(false); setAlignmentX(Component.LEFT_ALIGNMENT); }
        public void set(String t, int k) { text = t; font = fit(font, t); kind = k; revalidate(); repaint(); }
        @Override public Dimension getPreferredSize() { FontMetrics fm = getFontMetrics(font); return new Dimension(fm.stringWidth(text) + 18, fm.getHeight() + 6); }
        @Override public Dimension getMaximumSize() { return getPreferredSize(); }
        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create(); quality(g);
            g.setColor(chipBg(kind)); g.fillRoundRect(0, 0, getWidth(), getHeight(), getHeight(), getHeight());
            g.setColor(chipFg(kind)); g.setFont(font); FontMetrics fm = g.getFontMetrics();
            g.drawString(text, 9, (getHeight() - fm.getHeight()) / 2 + fm.getAscent()); g.dispose();
        }
    }
    public static Chip chip(String t, int kind) { return new Chip(t, kind); }

    public static final int PRIMARY = 0, SECONDARY = 1, GHOST = 2;
    public static final class Btn extends JButton {
        private final int kind; private boolean hover, down, compact; private String icon;
        public Btn compact() { compact = true; revalidate(); return this; }
        public Btn icon(String name) { icon = name; revalidate(); repaint(); return this; }
        public Btn(String t, int kind, Runnable action) {
            super(t); this.kind = kind; setFocusPainted(false); setBorderPainted(false); setContentAreaFilled(false); setOpaque(false);
            setFont(sans(Font.BOLD, 12.5f)); setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)); setMargin(new Insets(6, 14, 6, 14)); setAlignmentX(Component.LEFT_ALIGNMENT);
            if (action != null) addActionListener(e -> action.run());
            addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) { hover = true; repaint(); }
                @Override public void mouseExited(MouseEvent e) { hover = false; down = false; repaint(); }
                @Override public void mousePressed(MouseEvent e) { down = true; repaint(); }
                @Override public void mouseReleased(MouseEvent e) { down = false; repaint(); }
            });
        }
        @Override public Dimension getPreferredSize() { FontMetrics fm = getFontMetrics(getFont()); boolean t = !getText().isEmpty(); return new Dimension(fm.stringWidth(getText()) + (t ? (compact ? 20 : 30) : 22) + (icon != null ? (t ? 22 : 14) : 0), fm.getHeight() + (compact ? 12 : 14)); }
        @Override public Dimension getMaximumSize() { return getPreferredSize(); }
        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create(); quality(g);
            int w = getWidth(), h = getHeight(), r = 10; boolean on = isEnabled();
            Color fill, fg, line = null;
            if (kind == PRIMARY) { fill = down ? blend(accent, Color.BLACK, .15) : hover ? blend(accent, Color.WHITE, .12) : accent; fg = dark ? c(0x10131A) : Color.WHITE; }
            else if (kind == SECONDARY) { fill = hover ? panel2 : panel; fg = text; line = border; }
            else { fill = hover ? panel2 : alpha(panel2, 0); fg = text; }
            if (!on) { fill = blend(fill, bg, .5); fg = muted; }
            g.setColor(fill); g.fillRoundRect(0, 0, w, h, r, r);
            if (line != null) { g.setColor(line); g.drawRoundRect(0, 0, w - 1, h - 1, r, r); }
            if (kind == PRIMARY && on) { g.setColor(alpha(Color.WHITE, down ? 0 : 38)); g.fillRoundRect(0, 0, w, h / 2, r, r); }
            g.setColor(fg); g.setFont(getFont()); FontMetrics fm = g.getFontMetrics();
            int tw = fm.stringWidth(getText()), iw = icon != null ? (tw > 0 ? 22 : 14) : 0, x0 = (w - tw - iw) / 2;
            if (icon != null) drawIcon(g, icon, x0, (h - 14) / 2, 14, fg);
            g.drawString(getText(), x0 + iw, (h - fm.getHeight()) / 2 + fm.getAscent()); g.dispose();
        }
    }
    public static Btn button(String t, int kind, Runnable a) { return new Btn(t, kind, a); }
    public static Btn compactButton(String t, int kind, Runnable a) { return new Btn(t, kind, a).compact(); }

    /** rounded text field that matches the rest of the application */
    public static void styleField(JTextField f) {
        f.setOpaque(false); f.setForeground(text); f.setCaretColor(accent); f.setBorder(new EmptyBorder(6, 10, 6, 10));
        f.setUI(new javax.swing.plaf.basic.BasicTextFieldUI() {
            @Override protected void paintBackground(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create(); quality(g); int w = f.getWidth(), h = f.getHeight();
                g.setColor(panel); g.fillRoundRect(0, 0, w - 1, h - 1, 10, 10); g.setColor(f.isFocusOwner() ? accent : border); g.drawRoundRect(0, 0, w - 1, h - 1, 10, 10); g.dispose();
            }
        });
        f.addFocusListener(new FocusAdapter() { @Override public void focusGained(FocusEvent e) { f.repaint(); } @Override public void focusLost(FocusEvent e) { f.repaint(); } });
    }

    /** a drop-down that matches the rest of the application */
    public static void styleCombo(JComboBox<?> c) {
        c.setOpaque(false); c.setFont(sans(Font.PLAIN, 12.5f)); c.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)); c.setBorder(new EmptyBorder(0, 0, 0, 0));
        c.setRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> l, Object v, int i, boolean sel, boolean f) {
                JLabel x = (JLabel) super.getListCellRendererComponent(l, v, i, sel, false);
                x.setFont(sans(Font.PLAIN, 12.5f)); x.setBorder(new EmptyBorder(5, 10, 5, 10)); x.setForeground(text);
                x.setOpaque(i >= 0); x.setBackground(sel ? accentSoft : panel); return x;
            }
        });
        c.setUI(new javax.swing.plaf.basic.BasicComboBoxUI() {
            @Override protected JButton createArrowButton() { JButton b = new JButton(); b.setBorder(null); b.setContentAreaFilled(false); b.setFocusPainted(false); b.setOpaque(false); b.setPreferredSize(new Dimension(26, 10)); return b; }
            @Override public void paintCurrentValueBackground(Graphics g, Rectangle r, boolean hasFocus) { }
            @Override public void paint(Graphics g0, JComponent comp) {
                Graphics2D g = (Graphics2D) g0.create(); quality(g); int w = comp.getWidth(), h = comp.getHeight();
                g.setColor(panel); g.fillRoundRect(0, 0, w - 1, h - 1, 10, 10); g.setColor(comboBox.isPopupVisible() || comboBox.hasFocus() ? accent : border); g.drawRoundRect(0, 0, w - 1, h - 1, 10, 10);
                g.setColor(muted); g.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)); int cx = w - 14, cy = h / 2; g.drawLine(cx - 4, cy - 2, cx, cy + 2); g.drawLine(cx, cy + 2, cx + 4, cy - 2);
                g.dispose();
                Rectangle r = rectangleForCurrentValue(); paintCurrentValue(g0, r, false);
            }
            @Override public Dimension getMinimumSize(JComponent comp) { Dimension d = super.getMinimumSize(comp); return new Dimension(d.width, 30); }
            @Override public Dimension getPreferredSize(JComponent comp) { Dimension d = super.getPreferredSize(comp); return new Dimension(d.width + 6, 30); }
            @Override protected javax.swing.plaf.basic.ComboPopup createPopup() {
                javax.swing.plaf.basic.BasicComboPopup p = new javax.swing.plaf.basic.BasicComboPopup(comboBox) {
                    { setBorder(BorderFactory.createLineBorder(border)); }
                    @Override protected JScrollPane createScroller() { JScrollPane s = new JScrollPane(list, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED, ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER); s.setBorder(null); s.getVerticalScrollBar().setUI(new ThinBar()); s.getVerticalScrollBar().setPreferredSize(new Dimension(10, 0)); return s; }
                };
                p.getList().setBackground(panel); return p;
            }
        });
    }
    public static Btn button(String t, int kind, String icon, Runnable a) { return new Btn(t, kind, a).icon(icon); }

    /** small line icons, drawn with shapes (no image files); s is the size in pixels */
    public static void drawIcon(Graphics2D g0, String k, int x, int y, int s, Color c) {
        Graphics2D g = (Graphics2D) g0.create(); quality(g); g.translate(x, y); g.scale(s / 14.0, s / 14.0);
        g.setColor(c); g.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        switch (k) {
            case "play": { java.awt.geom.Path2D p = new java.awt.geom.Path2D.Double(); p.moveTo(3.5, 2); p.lineTo(12, 7); p.lineTo(3.5, 12); p.closePath(); g.fill(p); break; }
            case "new": g.draw(new java.awt.geom.RoundRectangle2D.Double(2.5, 1.5, 9, 11, 2, 2)); g.drawLine(7, 5, 7, 9); g.drawLine(5, 7, 9, 7); break;
            case "open": { java.awt.geom.Path2D p = new java.awt.geom.Path2D.Double(); p.moveTo(1.5, 11.5); p.lineTo(1.5, 3); p.lineTo(5.5, 3); p.lineTo(7, 4.8); p.lineTo(11.5, 4.8); p.lineTo(11.5, 6); g.draw(p);
                java.awt.geom.Path2D q = new java.awt.geom.Path2D.Double(); q.moveTo(1.5, 11.5); q.lineTo(3.2, 6.3); q.lineTo(13, 6.3); q.lineTo(11.3, 11.5); q.closePath(); g.draw(q); break; }
            case "save": g.draw(new java.awt.geom.RoundRectangle2D.Double(2, 2, 10, 10, 2.5, 2.5)); g.drawLine(5, 2, 5, 5); g.drawLine(5, 5, 9, 5); g.draw(new java.awt.geom.RoundRectangle2D.Double(4.5, 8, 5, 4, 1, 1)); break;
            case "list": g.drawLine(5, 3, 12, 3); g.drawLine(5, 7, 12, 7); g.drawLine(5, 11, 12, 11); g.fill(new java.awt.geom.Ellipse2D.Double(1.5, 2, 2, 2)); g.fill(new java.awt.geom.Ellipse2D.Double(1.5, 6, 2, 2)); g.fill(new java.awt.geom.Ellipse2D.Double(1.5, 10, 2, 2)); break;
            case "bolt": { java.awt.geom.Path2D p = new java.awt.geom.Path2D.Double(); p.moveTo(8, 1); p.lineTo(3, 8); p.lineTo(7, 8); p.lineTo(6, 13); p.lineTo(11, 6); p.lineTo(7, 6); p.closePath(); g.draw(p); break; }
            case "sun": g.draw(new java.awt.geom.Ellipse2D.Double(4, 4, 6, 6)); for (int i = 0; i < 8; i++) { double a = i * Math.PI / 4; g.draw(new java.awt.geom.Line2D.Double(7 + Math.cos(a) * 4.6, 7 + Math.sin(a) * 4.6, 7 + Math.cos(a) * 6.3, 7 + Math.sin(a) * 6.3)); } break;
            case "moon": { java.awt.geom.Area a = new java.awt.geom.Area(new java.awt.geom.Ellipse2D.Double(2, 1.5, 10, 10)); a.subtract(new java.awt.geom.Area(new java.awt.geom.Ellipse2D.Double(5.2, -0.2, 9, 9))); g.draw(a); break; }
            case "check": { g.setStroke(new BasicStroke(2.1f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)); java.awt.geom.Path2D p = new java.awt.geom.Path2D.Double(); p.moveTo(2.5, 7.6); p.lineTo(5.8, 10.8); p.lineTo(11.6, 3.6); g.draw(p); break; }
            case "cross": g.setStroke(new BasicStroke(2.1f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)); g.drawLine(3, 3, 11, 11); g.drawLine(11, 3, 3, 11); break;
            case "warn": { java.awt.geom.Path2D p = new java.awt.geom.Path2D.Double(); p.moveTo(7, 1.6); p.lineTo(13, 12); p.lineTo(1, 12); p.closePath(); g.draw(p); g.draw(new java.awt.geom.Line2D.Double(7, 5.4, 7, 8.6)); g.fill(new java.awt.geom.Ellipse2D.Double(6.2, 9.6, 1.6, 1.6)); break; }
            case "chev": { g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)); java.awt.geom.Path2D p = new java.awt.geom.Path2D.Double(); p.moveTo(5, 2.5); p.lineTo(10, 7); p.lineTo(5, 11.5); g.draw(p); break; }
            default: break;
        }
        g.dispose();
    }

    /* ---------------- scrolling ---------------- */
    public static final class Page extends JPanel implements Scrollable {
        public Page() { setLayout(new BoxLayout(this, BoxLayout.Y_AXIS)); setBackground(bg); setBorder(new EmptyBorder(16, 20, 20, 20)); }
        public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 18; }
        public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return Math.max(60, (int) (r.height * 0.9)); }
        public boolean getScrollableTracksViewportWidth() { return true; }
        public boolean getScrollableTracksViewportHeight() { return false; }
    }
    public static Page page() { return new Page(); }

    public static JScrollPane scroll(Component c) {
        JScrollPane sp = new JScrollPane(c, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED, ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED);
        sp.setBorder(null); sp.getViewport().setBackground(bg); sp.setBackground(bg);
        sp.getVerticalScrollBar().setUI(new ThinBar()); sp.getHorizontalScrollBar().setUI(new ThinBar());
        sp.getVerticalScrollBar().setPreferredSize(new Dimension(11, 0)); sp.getHorizontalScrollBar().setPreferredSize(new Dimension(0, 11));
        sp.getVerticalScrollBar().setUnitIncrement(18); sp.getHorizontalScrollBar().setUnitIncrement(18);
        sp.getVerticalScrollBar().setOpaque(false); sp.getHorizontalScrollBar().setOpaque(false);
        return sp;
    }
    public static JScrollPane scrollPage(Page p) { JScrollPane sp = scroll(p); sp.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER); return sp; }

    static final class ThinBar extends BasicScrollBarUI {
        @Override protected JButton createDecreaseButton(int o) { return zero(); }
        @Override protected JButton createIncreaseButton(int o) { return zero(); }
        private JButton zero() { JButton b = new JButton(); b.setPreferredSize(new Dimension(0, 0)); b.setBorder(null); return b; }
        @Override protected void paintTrack(Graphics g, JComponent c, Rectangle r) { }
        @Override protected void paintThumb(Graphics g0, JComponent c, Rectangle r) {
            if (r.isEmpty() || !scrollbar.isEnabled()) return;
            Graphics2D g = (Graphics2D) g0.create(); quality(g);
            g.setColor(isThumbRollover() || isDragging ? alpha(muted, 190) : alpha(muted, 110));
            if (scrollbar.getOrientation() == Adjustable.VERTICAL) g.fillRoundRect(r.x + 2, r.y + 2, r.width - 5, r.height - 4, 7, 7); else g.fillRoundRect(r.x + 2, r.y + 2, r.width - 4, r.height - 5, 7, 7);
            g.dispose();
        }
    }

    /* ---------------- tables ---------------- */
    public static JTable table(String[] cols, Object[][] rows) {
        DefaultTableModel m = new DefaultTableModel(rows, cols) { @Override public boolean isCellEditable(int r, int c) { return false; } };
        JTable t = new JTable(m); styleTable(t); return t;
    }
    public static void styleTable(JTable t) {
        t.setRowHeight(27); t.setShowGrid(false); t.setIntercellSpacing(new Dimension(0, 0)); t.setFont(sans(Font.PLAIN, 13f)); t.setForeground(text);
        t.setBackground(panel); t.setSelectionBackground(accentSoft); t.setSelectionForeground(text); t.setFillsViewportHeight(false); t.setFocusable(true);
        JTableHeader h = t.getTableHeader(); h.setReorderingAllowed(false); h.setPreferredSize(new Dimension(100, 30));
        h.setDefaultRenderer(new DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable tb, Object v, boolean s, boolean f, int r, int c) {
                JLabel l = (JLabel) super.getTableCellRendererComponent(tb, v, false, false, r, c);
                l.setFont(sans(Font.BOLD, 11.5f)); l.setForeground(muted); l.setBackground(panel2); l.setBorder(new EmptyBorder(0, 10, 0, 10)); l.setOpaque(true); return l;
            }
        });
        t.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable tb, Object v, boolean s, boolean f, int r, int c) {
                JLabel l = (JLabel) super.getTableCellRendererComponent(tb, v, s, false, r, c);
                l.setBorder(new EmptyBorder(0, 10, 0, 10)); l.setFont(sans(Font.PLAIN, 13f));
                l.setBackground(s ? accentSoft : (r % 2 == 0 ? panel : blend(panel, panel2, .45))); l.setForeground(text); l.setOpaque(true);
                return l;
            }
        });
    }
    public static void widths(JTable t, int... w) { for (int i = 0; i < w.length && i < t.getColumnCount(); i++) { t.getColumnModel().getColumn(i).setPreferredWidth(w[i]); } }
    /** a table inside a rounded frame that grows with its rows (for use inside a Page) */
    public static JComponent tableBox(JTable t) {
        JPanel box = new JPanel(new BorderLayout()) {
            @Override public Dimension getMaximumSize() { return new Dimension(Integer.MAX_VALUE, getPreferredSize().height); }
            @Override protected void paintBorder(Graphics g0) { Graphics2D g = (Graphics2D) g0.create(); quality(g); g.setColor(border); g.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10); g.dispose(); }
        };
        box.setOpaque(false); box.setAlignmentX(Component.LEFT_ALIGNMENT);
        t.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);
        box.add(t.getTableHeader(), BorderLayout.NORTH); box.add(t, BorderLayout.CENTER);
        box.setBorder(new EmptyBorder(1, 1, 1, 1));
        return box;
    }
    public static JComponent tableBox(String[] cols, Object[][] rows, int... widths) { JTable t = table(cols, rows); widths(t, widths); return tableBox(t); }

    /** a block of monospaced text (read only) */
    public static JComponent codeBox(String s) {
        JTextArea ta = new JTextArea(s) { @Override public Dimension getMaximumSize() { return new Dimension(Integer.MAX_VALUE, getPreferredSize().height); } };
        ta.setEditable(false); ta.setFont(mono(12.5f)); ta.setForeground(text); ta.setBackground(panel2); ta.setBorder(new EmptyBorder(10, 12, 10, 12)); ta.setAlignmentX(Component.LEFT_ALIGNMENT);
        return ta;
    }

    /** a stable pastel colour for a name (used by the timetable) */
    public static Color nameColor(String name) {
        float hue = (Math.abs(name.toLowerCase(Locale.ROOT).hashCode() * 2654435761L % 360)) / 360f;
        return dark ? Color.getHSBColor(hue, 0.45f, 0.42f) : Color.getHSBColor(hue, 0.28f, 0.99f);
    }
    public static Color nameColorEdge(String name) {
        float hue = (Math.abs(name.toLowerCase(Locale.ROOT).hashCode() * 2654435761L % 360)) / 360f;
        return dark ? Color.getHSBColor(hue, 0.55f, 0.75f) : Color.getHSBColor(hue, 0.55f, 0.78f);
    }

    public static String esc(String s) { return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;"); }

    /* ---------------- more helpers ---------------- */
    public static String hex(Color c) { return String.format("#%02x%02x%02x", c.getRed(), c.getGreen(), c.getBlue()); }

    /** flow layout that wraps to the next line when the row is full */
    public static class WrapLayout extends FlowLayout {
        public WrapLayout(int align, int hgap, int vgap) { super(align, hgap, vgap); }
        @Override public Dimension preferredLayoutSize(Container t) { return size(t, true); }
        @Override public Dimension minimumLayoutSize(Container t) { Dimension d = size(t, false); d.width -= getHgap() + 1; return d; }
        private Dimension size(Container target, boolean pref) {
            synchronized (target.getTreeLock()) {
                Container c = target; while (c.getSize().width == 0 && c.getParent() != null) c = c.getParent();
                int tw = c.getSize().width; if (tw == 0) tw = Integer.MAX_VALUE;
                int hg = getHgap(), vg = getVgap(); Insets in = target.getInsets(); int hs = in.left + in.right + hg * 2, maxW = tw - hs;
                Dimension dim = new Dimension(0, 0); int rowW = 0, rowH = 0;
                for (int i = 0; i < target.getComponentCount(); i++) {
                    Component m = target.getComponent(i); if (!m.isVisible()) continue;
                    Dimension d = pref ? m.getPreferredSize() : m.getMinimumSize();
                    if (rowW + d.width > maxW && rowW > 0) { dim.width = Math.max(dim.width, rowW); if (dim.height > 0) dim.height += vg; dim.height += rowH; rowW = 0; rowH = 0; }
                    if (rowW != 0) rowW += hg; rowW += d.width; rowH = Math.max(rowH, d.height);
                }
                dim.width = Math.max(dim.width, rowW); if (dim.height > 0) dim.height += vg; dim.height += rowH;
                dim.width += hs; dim.height += in.top + in.bottom + vg * 2;
                return dim;
            }
        }
    }
    /** panel with a wrapping flow layout; re-measures itself when its width changes */
    public static class WrapPanel extends JPanel {
        private int lastW = -1;
        public WrapPanel(int hgap, int vgap) { super(new WrapLayout(FlowLayout.LEFT, hgap, vgap)); setOpaque(false); setAlignmentX(Component.LEFT_ALIGNMENT); }
        @Override public Dimension getMaximumSize() { return new Dimension(Integer.MAX_VALUE, getPreferredSize().height); }
        @Override public void setBounds(int x, int y, int w, int h) { super.setBounds(x, y, w, h); if (w != lastW && w > 0) { lastW = w; revalidate(); } }
    }
    /** a row of components that wraps (chips, statistic tiles, buttons) */
    public static JPanel wrap(Component... cs) {
        WrapPanel p = new WrapPanel(8, 6);
        for (Component c : cs) p.add(c);
        return p;
    }

    /** big number with a small caption */
    public static JComponent stat(String big, String caption) {
        JComponent c = new JComponent() {
            final Font f1 = sans(Font.BOLD, 20f), f2 = sans(Font.PLAIN, 11.5f);
            @Override public Dimension getPreferredSize() { return new Dimension(Math.max(getFontMetrics(f1).stringWidth(big), getFontMetrics(f2).stringWidth(caption)) + 28, 58); }
            @Override protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create(); quality(g);
                g.setColor(panel); g.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12); g.setColor(border); g.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
                g.setColor(text); g.setFont(f1); g.drawString(big, 14, 26); g.setColor(muted); g.setFont(f2); g.drawString(caption, 14, 46); g.dispose();
            }
        };
        return c;
    }

    /** text field with a hint, rounded border; onText is called on every change */
    public static JTextField filterField(String hint, java.util.function.Consumer<String> onText) {
        JTextField f = new JTextField() {
            @Override protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create(); quality(g); g.setColor(panel); g.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10);
                g.setColor(isFocusOwner() ? accent : border); g.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10); g.dispose();
                super.paintComponent(g0);
                if (getText().isEmpty()) { Graphics2D h = (Graphics2D) g0.create(); quality(h); h.setColor(muted); h.setFont(getFont()); FontMetrics fm = h.getFontMetrics(); h.drawString(hint, getInsets().left, (getHeight() - fm.getHeight()) / 2 + fm.getAscent()); h.dispose(); }
            }
        };
        f.setOpaque(false); f.setFont(sans(Font.PLAIN, 13f)); f.setForeground(text); f.setCaretColor(accent); f.setBorder(new EmptyBorder(6, 11, 6, 11));
        f.setPreferredSize(new Dimension(280, 32)); f.setMaximumSize(new Dimension(320, 32)); f.setAlignmentX(Component.LEFT_ALIGNMENT);
        f.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void insertUpdate(javax.swing.event.DocumentEvent e) { onText.accept(f.getText()); }
            public void removeUpdate(javax.swing.event.DocumentEvent e) { onText.accept(f.getText()); }
            public void changedUpdate(javax.swing.event.DocumentEvent e) { }
        });
        return f;
    }

    /** HTML for grammar symbols: non-terminals in the accent colour, terminals in orange, ε muted */
    public static String symHtml(String s, Grammar.Model m) {
        if (s.equals(Grammar.EPS)) return "<span style='color:" + hex(muted) + "'>ε</span>";
        boolean nt = m != null && m.isNT.contains(s);
        return nt ? "<b style='color:" + hex(accent) + "'>" + esc(s) + "</b>" : "<span style='color:" + hex(timeC) + "'>" + esc(s) + "</span>";
    }
    public static String rhsHtml(Grammar.Prod p, Grammar.Model m) {
        if (p.rhs.isEmpty()) return symHtml(Grammar.EPS, m);
        StringBuilder sb = new StringBuilder(); for (String s : p.rhs) { if (sb.length() > 0) sb.append(" &nbsp;"); sb.append(symHtml(s, m)); } return sb.toString();
    }
    public static String prodHtml(Grammar.Prod p, Grammar.Model m) { return "<html>" + symHtml(p.lhs, m) + " <span style='color:" + hex(muted) + "'>&nbsp;→&nbsp;</span> " + rhsHtml(p, m) + "</html>"; }
    public static JLabel html(String body, float size) {
        JLabel l = new JLabel("<html>" + body + "</html>"); l.setFont(sans(Font.PLAIN, size)); l.setForeground(text); l.setAlignmentX(Component.LEFT_ALIGNMENT); return l;
    }
    /** coloured pill for a grammar terminal or non-terminal */
    public static JComponent symChip(String s, Grammar.Model m) {
        boolean nt = m != null && m.isNT.contains(s);
        return chip(s, nt ? ACCENT : s.equals("$") ? NEUTRAL : WARN);
    }

    /** make rows of a table clickable */
    public static void onRowClick(JTable t, java.util.function.IntConsumer action) {
        t.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        t.addMouseListener(new MouseAdapter() { @Override public void mouseClicked(MouseEvent e) { int r = t.rowAtPoint(e.getPoint()); if (r >= 0) action.accept(t.convertRowIndexToModel(r)); } });
    }
}
