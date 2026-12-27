package waqt.ui;

import waqt.*;
import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.*;
import java.util.List;

/** The parse tree (with ε hidden / chains compacted / follow the trace step) and the AST; zoom, pan, export. */
public final class TreeView extends View {
    private static boolean astMode = false, follow = false, hideEps = true, compact = false;

    /** node of the tree that is drawn */
    static final class D {
        String label, sub = ""; boolean isTerm, isEps, err, ast; int created, step = -1; LL1.Node ref; List<LL1.Node> chain; Ast.TNode aref;
        List<D> kids = new ArrayList<>();
        double x, y, bw, bh, sw, kidsW; int depth;
    }
    private Canvas canvas; private Ui.Card info; private JLabel infoLbl;

    @Override public String id() { return "tree"; }
    @Override public String title() { return "Parse tree"; }
    @Override public String phase() { return "parser"; }

    private D fromParse(LL1.Node n, int parentStep) {
        D d = new D(); d.label = n.isEps ? "ε" : n.sym; d.sub = n.tok != null && n.tok.lexeme != null && !n.tok.lexeme.isEmpty() && !n.tok.lexeme.equals(n.sym) ? n.tok.lexeme : "";
        d.isTerm = n.isTerm; d.isEps = n.isEps; d.err = n.err; d.created = parentStep; d.step = n.step == 0 && n.prod == null && !n.isTerm ? -1 : n.step; d.ref = n;
        if (n.prod == null && !n.isTerm) d.step = -1; if (n.isTerm && n.tok == null) d.step = -1;
        LL1.Node cur = n;
        if (compact) {
            List<LL1.Node> chain = new ArrayList<>(); chain.add(n);
            while (cur.children.size() == 1 && !cur.children.get(0).isTerm && cur.prod != null) { cur = cur.children.get(0); chain.add(cur); }
            if (chain.size() >= 3) { d.label = chain.get(0).sym + " ⋯ " + cur.sym; d.sub = "(" + chain.size() + " rules)"; d.step = cur.prod == null ? -1 : cur.step; d.ref = cur; d.chain = chain; d.isTerm = false; }
            else cur = n;
        }
        int created = cur.prod == null ? Integer.MAX_VALUE : cur.step;
        for (LL1.Node c : cur.children) { if (hideEps && c.isEps) continue; d.kids.add(fromParse(c, created)); }
        if (cur.skipped != null && !cur.skipped.isEmpty()) {
            D s = new D(); s.label = "skipped"; StringBuilder sb = new StringBuilder(); for (Tok t : cur.skipped) { if (sb.length() > 0) sb.append(' '); sb.append(t.lexeme != null && !t.lexeme.isEmpty() ? t.lexeme : t.kind); }
            s.sub = sb.toString(); s.isTerm = true; s.err = true; s.created = created; s.step = -1; d.kids.add(s);
        }
        return d;
    }
    private D fromAst(Ast.TNode n) { D d = new D(); d.label = n.label; d.sub = n.sub == null ? "" : n.sub; d.ast = true; d.aref = n; d.isTerm = n.children.isEmpty(); for (Ast.TNode c : n.children) d.kids.add(fromAst(c)); return d; }

    /* ---- layout (same maths as the JS version) ---- */
    private static final double CHARW = 7.6, PADX = 12, GAPX = 12, LEVELH = 64, NODEH = 28, TERMH = 44, MINW = 34;
    private void measure(D n, int depth) {
        double lw = Math.max(n.label.length(), n.sub.length() * 0.9) * CHARW + PADX * 2; n.bw = Math.max(MINW, lw); n.bh = n.sub.isEmpty() ? NODEH : TERMH; n.depth = depth;
        double tot = 0; for (D c : n.kids) { measure(c, depth + 1); tot += c.sw; } if (!n.kids.isEmpty()) tot += GAPX * (n.kids.size() - 1);
        n.sw = Math.max(n.bw, tot); n.kidsW = tot;
    }
    private void place(D n, double left, List<D> out) {
        n.x = left + n.sw / 2; n.y = n.depth * LEVELH; double cx = left + (n.sw - n.kidsW) / 2;
        for (D c : n.kids) { place(c, cx, out); cx += c.sw + GAPX; } out.add(n);
    }

    @Override public void refresh() {
        WaqtCompiler.Result r = res(); if (r == null) return;
        JPanel root = new JPanel(new BorderLayout()); root.setBackground(Ui.bg);
        // toolbar
        JPanel bar = new JPanel(new Ui.WrapLayout(FlowLayout.LEFT, 8, 4)); bar.setOpaque(false);
        JToggleButton b1 = seg("Parse tree", !astMode), b2 = seg("AST", astMode); ButtonGroup g = new ButtonGroup(); g.add(b1); g.add(b2);
        b1.addActionListener(e -> { astMode = false; refresh(); }); b2.addActionListener(e -> { astMode = true; refresh(); });
        bar.add(b1); bar.add(b2);
        if (!r.parse.errors.isEmpty()) bar.add(Ui.chip("partial tree: syntax errors", Ui.ERR));
        bar.add(check("follow trace", follow, v -> { follow = v; refresh(); }));
        bar.add(check("hide ε", hideEps, v -> { hideEps = v; refresh(); }));
        bar.add(check("compact", compact, v -> { compact = v; refresh(); }));
        bar.add(Ui.compactButton("−", Ui.SECONDARY, () -> canvas.zoom(1 / 1.25))); bar.add(Ui.compactButton("+", Ui.SECONDARY, () -> canvas.zoom(1.25)));
        bar.add(Ui.compactButton("Fit", Ui.SECONDARY, () -> canvas.fit(true))); bar.add(Ui.compactButton("1:1", Ui.SECONDARY, () -> canvas.reset()));
        bar.add(Ui.compactButton("PNG", Ui.SECONDARY, this::exportPng)); bar.add(Ui.compactButton("SVG", Ui.SECONDARY, this::exportSvg));
        JPanel top = new JPanel(new BorderLayout()); top.setOpaque(false); top.add(bar, BorderLayout.CENTER);
        top.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, Ui.border));
        root.add(top, BorderLayout.NORTH);

        D tree = null; String msg = "";
        if (astMode) { if (r.astTree != null) tree = fromAst(r.astTree); else msg = "The AST is built only after the program parses without syntax errors."; }
        else tree = fromParse(r.parse.root, 0);
        LL1.Step cs = Vx.curStep(ses); int stepNo = cs != null ? cs.n : 0;
        canvas = new Canvas(tree, msg, follow && !astMode, stepNo, r);
        root.add(canvas, BorderLayout.CENTER);

        infoLbl = new JLabel(" "); infoLbl.setFont(Ui.sans(Font.PLAIN, 13f)); infoLbl.setForeground(Ui.text);
        JPanel south = new JPanel(new BorderLayout()); south.setOpaque(false); south.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, Ui.border), BorderFactory.createEmptyBorder(7, 14, 7, 14)));
        JPanel leg = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0)); leg.setOpaque(false);
        leg.add(Ui.chip("non-terminal", Ui.ACCENT)); leg.add(Ui.chip("token", Ui.WARN)); leg.add(Ui.chip("error", Ui.ERR));
        south.add(infoLbl, BorderLayout.CENTER); south.add(leg, BorderLayout.EAST);
        root.add(south, BorderLayout.SOUTH);
        setContent(root);
        SwingUtilities.invokeLater(() -> canvas.fit(false));
    }

    private JToggleButton seg(String t, boolean on) {
        JToggleButton b = new JToggleButton(t, on) {
            @Override protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create(); Ui.quality(g); g.setColor(isSelected() ? Ui.accentSoft : Ui.panel); g.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10);
                g.setColor(isSelected() ? Ui.accent : Ui.border); g.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10);
                g.setFont(getFont()); g.setColor(isSelected() ? Ui.accent : Ui.text); FontMetrics fm = g.getFontMetrics(); g.drawString(getText(), (getWidth() - fm.stringWidth(getText())) / 2, (getHeight() - fm.getHeight()) / 2 + fm.getAscent()); g.dispose();
            }
        };
        b.setFont(Ui.sans(Font.BOLD, 12.5f)); b.setContentAreaFilled(false); b.setBorderPainted(false); b.setFocusPainted(false); b.setOpaque(false);
        b.setPreferredSize(new Dimension(b.getFontMetrics(b.getFont()).stringWidth(t) + 28, 30)); b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)); return b;
    }
    private JCheckBox check(String t, boolean on, java.util.function.Consumer<Boolean> f) {
        JCheckBox c = new JCheckBox(t, on); c.setOpaque(false); c.setFont(Ui.sans(Font.PLAIN, 12.5f)); c.setForeground(Ui.text); c.setFocusPainted(false); c.addActionListener(e -> f.accept(c.isSelected())); return c;
    }

    /* ---- drawing ---- */
    private Color fill(D d) { return d.ast ? (d.kids.isEmpty() ? Ui.blend(Ui.panel, Ui.timeC, .16) : Ui.accentSoft) : d.isEps ? Ui.panel : d.err ? Ui.errSoft : d.isTerm ? Ui.blend(Ui.panel, Ui.timeC, .16) : Ui.accentSoft; }
    private Color edge(D d) { return d.ast ? (d.kids.isEmpty() ? Ui.timeC : Ui.accent) : d.isEps ? Ui.border : d.err ? Ui.err : d.isTerm ? Ui.timeC : Ui.accent; }

    final class Canvas extends JComponent {
        final D root; final String msg; final boolean follow; final int stepNo; final List<D> nodes = new ArrayList<>(); double W, H; final double pad = 24;
        double k = 1, ox = 20, oy = 20; Point drag; boolean moved; D selected; final WaqtCompiler.Result r;
        Canvas(D root, String msg, boolean follow, int stepNo, WaqtCompiler.Result r) {
            this.root = root; this.msg = msg; this.follow = follow; this.stepNo = stepNo; this.r = r;
            if (root != null) { measure(root, 0); place(root, 0, nodes); int md = 0; for (D n : nodes) md = Math.max(md, n.depth); W = root.sw + pad * 2; H = md * LEVELH + TERMH + pad * 2; }
            setOpaque(true); setBackground(Ui.panel); setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));
            MouseAdapter ma = new MouseAdapter() {
                @Override public void mousePressed(MouseEvent e) { drag = new Point(e.getX(), e.getY()); moved = false; }
                @Override public void mouseDragged(MouseEvent e) { if (drag == null) return; ox += e.getX() - drag.x; oy += e.getY() - drag.y; drag = new Point(e.getX(), e.getY()); moved = true; repaint(); }
                @Override public void mouseReleased(MouseEvent e) { if (!moved) click(e.getX(), e.getY()); drag = null; }
                @Override public void mouseWheelMoved(MouseWheelEvent e) { zoomAt(e.getX(), e.getY(), e.getWheelRotation() < 0 ? 1.12 : 1 / 1.12); }
                @Override public void mouseClicked(MouseEvent e) { if (e.getClickCount() == 2) fit(true); }
            };
            addMouseListener(ma); addMouseMotionListener(ma); addMouseWheelListener(ma);
            addComponentListener(new ComponentAdapter() { boolean done; @Override public void componentResized(ComponentEvent e) { if (!done && getWidth() > 50) { done = true; fit(false); } } });
        }
        void zoomAt(double mx, double my, double f) { double nk = Math.min(4, Math.max(0.04, k * f)); ox = mx - (mx - ox) * nk / k; oy = my - (my - oy) * nk / k; k = nk; repaint(); }
        void zoom(double f) { zoomAt(getWidth() / 2.0, getHeight() / 2.0, f); }
        void reset() { k = 1; ox = 20; oy = 20; repaint(); }
        void fit(boolean full) {
            if (root == null) return; double w = getWidth(), h = getHeight(); if (w < 50) return;
            double kk = Math.min(1.1, Math.min((w - 20) / W, (h - 20) / H)); k = Math.max(0.05, full ? kk : Math.max(kk, 0.5));
            ox = W * k <= w ? (w - W * k) / 2 : (full ? Math.max(10, w / 2 - W / 2 * k) : w / 2 - (root.x + pad) * k); oy = Math.max(8, Math.min(20, (h - H * k) / 2)); repaint();
        }
        private int state(D d) { if (!follow || d.ast) return 0; if (d.created > stepNo) return 2; if (d.step < 0 || d.step > stepNo) return 1; return 0; }
        private D hit(int sx, int sy) {
            double x = (sx - ox) / k - pad, y = (sy - oy) / k - pad;
            for (int i = nodes.size() - 1; i >= 0; i--) { D d = nodes.get(i); if (Math.abs(x - d.x) <= d.bw / 2 && y >= d.y && y <= d.y + d.bh) return d; } return null;
        }
        private void click(int sx, int sy) {
            D d = hit(sx, sy); selected = d; repaint(); if (d == null) { infoLbl.setText(" "); return; }
            Grammar.Model m = r.model; String t;
            if (d.ast) t = "<html><b>" + Ui.esc(d.label) + "</b> " + (d.sub.isEmpty() ? "" : "<code>" + Ui.esc(d.sub) + "</code> ") + "<span style='color:" + Ui.hex(Ui.muted) + "'>AST node, built by the SDD from the parse tree</span></html>";
            else if (d.chain != null) { StringBuilder sb = new StringBuilder(); for (LL1.Node x : d.chain) { if (sb.length() > 0) sb.append(" → "); sb.append(Ui.esc(x.sym)); } t = "<html><b>" + Ui.esc(d.label) + "</b> a chain of " + d.chain.size() + " rules with one child each: " + sb + "</html>"; }
            else if (d.ref == null) t = "<html><b>skipped</b> tokens the parser threw away during error recovery</html>";
            else if (d.ref.isEps) t = "<html><b>ε</b> (empty string: the rule vanished)</html>";
            else if (d.ref.prod != null) { Grammar.Prod p = m.prods.get(d.ref.prod - 1); t = "<html><b>" + Ui.esc(d.ref.sym) + "</b> expanded at step " + d.ref.step + " by <b>P" + p.id + "</b>: " + Ui.prodHtml(p, m).replace("<html>", "").replace("</html>", "") + "</html>"; }
            else if (d.ref.tok != null) t = "<html><b>" + Ui.esc(d.ref.sym) + "</b> token <code>" + Ui.esc(d.ref.tok.lexeme) + "</code> at " + d.ref.tok.line + ":" + d.ref.tok.col + ", matched at step " + d.ref.step + "</html>";
            else t = "<html><b>" + Ui.esc(d.ref.sym) + "</b> " + (d.err ? "could not be completed (syntax error)" : "not expanded") + "</html>";
            infoLbl.setText(t);
            if (d.ref != null && d.ref.tok != null) ses.gotoLine(d.ref.tok.line, d.ref.tok.col);
        }
        void paintTree(Graphics2D g, boolean interactive) {
            Font f1 = Ui.mono(Font.BOLD, 12.5f), f2 = Ui.mono(11f); g.setStroke(new BasicStroke(1.4f));
            for (D d : nodes) for (D c : d.kids) {
                int s = state(c); double x1 = d.x + pad, y1 = d.y + d.bh + pad, x2 = c.x + pad, y2 = c.y + pad, my = (y1 + y2) / 2;
                g.setColor(Ui.alpha(Ui.border.darker(), s == 2 ? 20 : s == 1 ? 120 : 255)); g.draw(new CubicCurve2D.Double(x1, y1, x1, my, x2, my, x2, y2));
            }
            for (D d : nodes) {
                int s = state(d); double x = d.x + pad - d.bw / 2, y = d.y + pad; int al = s == 2 ? 20 : s == 1 ? 130 : 255;
                RoundRectangle2D rr = new RoundRectangle2D.Double(x, y, d.bw, d.bh, 9, 9);
                boolean now = follow && d.step == stepNo && stepNo > 0 && !d.ast;
                g.setColor(Ui.alpha(fill(d), al)); g.fill(rr);
                g.setColor(Ui.alpha(now ? Ui.warn : d == selected && interactive ? Ui.text : edge(d), al)); g.setStroke(s == 1 ? new BasicStroke(1.3f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10, new float[]{5, 4}, 0) : new BasicStroke(now || d == selected && interactive ? 3f : 1.3f)); g.draw(rr);
                g.setFont(f1); g.setColor(Ui.alpha(d.isEps ? Ui.muted : Ui.text, al)); FontMetrics fm = g.getFontMetrics();
                g.drawString(d.label, (float) (d.x + pad - fm.stringWidth(d.label) / 2.0), (float) (y + (d.sub.isEmpty() ? 18 : 17)));
                if (!d.sub.isEmpty()) { String sub = d.sub.length() > 22 ? d.sub.substring(0, 21) + "…" : d.sub; g.setFont(f2); g.setColor(Ui.alpha(Ui.accent, al)); fm = g.getFontMetrics(); g.drawString(sub, (float) (d.x + pad - fm.stringWidth(sub) / 2.0), (float) (y + 34)); }
            }
        }
        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create(); Ui.quality(g); g.setColor(Ui.panel); g.fillRect(0, 0, getWidth(), getHeight());
            if (root == null) { g.setFont(Ui.sans(Font.PLAIN, 14f)); g.setColor(Ui.muted); g.drawString(msg, 30, 40); g.dispose(); return; }
            g.translate(ox, oy); g.scale(k, k); paintTree(g, true); g.dispose();
        }
        BufferedImage image(double scale) {
            BufferedImage im = new BufferedImage((int) Math.ceil(W * scale), (int) Math.ceil(H * scale), BufferedImage.TYPE_INT_ARGB); Graphics2D g = im.createGraphics(); Ui.quality(g);
            g.setColor(Ui.panel); g.fillRect(0, 0, im.getWidth(), im.getHeight()); g.scale(scale, scale); paintTree(g, false); g.dispose(); return im;
        }
        String svg() {
            StringBuilder sb = new StringBuilder(); sb.append(String.format("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"%d\" height=\"%d\" viewBox=\"0 0 %d %d\"><rect width=\"100%%\" height=\"100%%\" fill=\"%s\"/>", (int) W, (int) H, (int) W, (int) H, Ui.hex(Ui.panel)));
            for (D d : nodes) for (D c : d.kids) { double x1 = d.x + pad, y1 = d.y + d.bh + pad, x2 = c.x + pad, y2 = c.y + pad, my = (y1 + y2) / 2; sb.append(String.format(Locale.ROOT, "<path d=\"M%.1f %.1fC%.1f %.1f %.1f %.1f %.1f %.1f\" fill=\"none\" stroke=\"%s\" stroke-width=\"1.4\"/>", x1, y1, x1, my, x2, my, x2, y2, Ui.hex(Ui.border.darker()))); }
            for (D d : nodes) {
                double x = d.x + pad - d.bw / 2, y = d.y + pad;
                sb.append(String.format(Locale.ROOT, "<rect x=\"%.1f\" y=\"%.1f\" width=\"%.1f\" height=\"%.1f\" rx=\"9\" fill=\"%s\" stroke=\"%s\" stroke-width=\"1.3\"/>", x, y, d.bw, d.bh, Ui.hex(fill(d)), Ui.hex(edge(d))));
                sb.append(String.format(Locale.ROOT, "<text x=\"%.1f\" y=\"%.1f\" text-anchor=\"middle\" font-family=\"monospace\" font-size=\"12.5\" font-weight=\"700\" fill=\"%s\">%s</text>", d.x + pad, y + (d.sub.isEmpty() ? 18 : 17), Ui.hex(Ui.text), Ui.esc(d.label)));
                if (!d.sub.isEmpty()) sb.append(String.format(Locale.ROOT, "<text x=\"%.1f\" y=\"%.1f\" text-anchor=\"middle\" font-family=\"monospace\" font-size=\"11\" fill=\"%s\">%s</text>", d.x + pad, y + 34, Ui.hex(Ui.accent), Ui.esc(d.sub.length() > 22 ? d.sub.substring(0, 21) + "…" : d.sub)));
            }
            return sb.append("</svg>").toString();
        }
    }

    private void exportPng() {
        if (canvas == null || canvas.root == null) { ses.toast("There is no tree to save"); return; }
        JFileChooser fc = new JFileChooser(); fc.setSelectedFile(new File("tree.png"));
        if (fc.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        try { double sc = Math.min(2, 8000 / Math.max(canvas.W, canvas.H)); ImageIO.write(canvas.image(sc), "png", fc.getSelectedFile()); ses.toast("Saved " + fc.getSelectedFile().getName()); } catch (Exception e) { ses.toast("Could not save: " + e.getMessage()); }
    }
    private void exportSvg() {
        if (canvas == null || canvas.root == null) { ses.toast("There is no tree to save"); return; }
        JFileChooser fc = new JFileChooser(); fc.setSelectedFile(new File("tree.svg"));
        if (fc.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        try { java.nio.file.Files.writeString(fc.getSelectedFile().toPath(), canvas.svg()); ses.toast("Saved " + fc.getSelectedFile().getName()); } catch (Exception e) { ses.toast("Could not save: " + e.getMessage()); }
    }
}
