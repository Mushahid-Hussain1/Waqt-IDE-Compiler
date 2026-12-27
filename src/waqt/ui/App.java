package waqt.ui;

import waqt.*;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.plaf.basic.BasicSplitPaneDivider;
import javax.swing.plaf.basic.BasicSplitPaneUI;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.List;

/** The Waqt IDE window. */
public final class App implements Session {
    private JFrame frame;
    private CodeEditor editor;
    private OutputPanel output;
    private JPanel viewHost;
    private CardLayout cards;
    private Sidebar sidebar;
    private JLabel posLabel, infoLabel, toastLabel, fileLabel;
    private Ui.Chip problemChip;
    private Ui.Btn autoBtn;
    private PipelineBar pipeline;
    private java.awt.image.BufferedImage fadeImg; private float fadeA; private javax.swing.Timer fadeTimer;
    private javax.swing.Timer compileTimer, toastTimer;

    private final List<View> views = new ArrayList<>();
    private final Map<String, View> byId = new LinkedHashMap<>();
    private final Set<View> stale = new HashSet<>();
    private View current;
    private String currentId = "tokens";

    private WaqtCompiler.Result result;
    private String source = "";
    private String fileName = "untitled.waqt";
    private Path filePath;
    private boolean autoRun = true, dirty;
    private int traceStep = -1;

    /* ---------------- start ---------------- */
    public static void main(String[] args) {
        System.setProperty("awt.useSystemAAFontSettings", "on");
        System.setProperty("swing.aatext", "true");
        SwingUtilities.invokeLater(() -> { App a = new App(); a.start(); });
    }

    public App() {
        Ui.setDark(loadDark());
        views.addAll(Arrays.asList(new TokensView(), new GrammarView(), new TableView(), new TraceView(), new TreeView(), new SddView(), new SemanticView(), new CodeView(), new TimetableView(),
            new LibraryView(), new AnalyzerView(), new LabView(), new TestsView()));
        for (View v : views) { v.attach(this); byId.put(v.id(), v); }
    }

    public void start() {
        installLaf();
        frame = new JFrame("Waqt  -  Timetable Language Compiler");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setIconImage(icon());
        Example first = null;
        for (Example e : Tests.examples()) if (e.id.equals("week")) first = e;
        source = first != null ? first.code : "";
        frame.setContentPane(build());
        frame.setSize(1380, 880); frame.setMinimumSize(new Dimension(1020, 640)); frame.setLocationRelativeTo(null);
        installKeys();
        frame.setVisible(true);
        editor.setText(source);
        dirty = false; updateTitle();   // the sample text is not a change made by the user
        editor.requestEditorFocus();
    }

    public JFrame frame() { return frame; }

    private static Image icon() {
        BufferedImage im = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB); Graphics2D g = im.createGraphics(); Ui.quality(g);
        g.setColor(new Color(0x3B5BDB)); g.fillRoundRect(2, 2, 60, 60, 16, 16);
        g.setColor(Color.WHITE); g.setStroke(new BasicStroke(5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)); g.drawOval(14, 14, 36, 36); g.drawLine(32, 32, 32, 20); g.drawLine(32, 32, 41, 37);
        g.dispose(); return im;
    }

    private void installLaf() {
        try { UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName()); } catch (Exception ignored) { }
        UIManager.put("PopupMenu.background", Ui.panel); UIManager.put("PopupMenu.border", BorderFactory.createLineBorder(Ui.border));
        UIManager.put("MenuItem.background", Ui.panel); UIManager.put("MenuItem.foreground", Ui.text); UIManager.put("MenuItem.font", Ui.sans(Font.PLAIN, 13f));
        UIManager.put("MenuItem.selectionBackground", Ui.accentSoft); UIManager.put("MenuItem.selectionForeground", Ui.text); UIManager.put("MenuItem.acceleratorForeground", Ui.muted);
        UIManager.put("ToolTip.background", Ui.panel); UIManager.put("ToolTip.foreground", Ui.text); UIManager.put("ToolTip.font", Ui.sans(Font.PLAIN, 12f));
        UIManager.put("ToolTip.border", BorderFactory.createLineBorder(Ui.border));
        UIManager.put("Panel.background", Ui.bg); UIManager.put("OptionPane.background", Ui.panel); UIManager.put("OptionPane.messageForeground", Ui.text);
        UIManager.put("ComboBox.font", Ui.sans(Font.PLAIN, 13f)); UIManager.put("TextField.font", Ui.sans(Font.PLAIN, 13f));
    }

    /* ---------------- building the window ---------------- */
    JComponent build() {
        installLaf();
        JPanel root = new JPanel(new BorderLayout()); root.setBackground(Ui.bg);
        pipeline = new PipelineBar(id -> showView(id));
        JPanel north = new JPanel(new BorderLayout()); north.setOpaque(false); north.add(toolbar(), BorderLayout.NORTH); north.add(pipeline, BorderLayout.SOUTH);
        root.add(north, BorderLayout.NORTH);

        editor = new CodeEditor();
        editor.onChange(s -> { source = s; dirty = true; updateTitle(); scheduleCompile(); });
        editor.onCaret(a -> posLabel.setText("Ln " + a[0] + ", Col " + a[1]));
        output = new OutputPanel(this);

        JPanel editorBox = new JPanel(new BorderLayout()); editorBox.setBackground(Ui.bg);
        editorBox.add(editorHeader(), BorderLayout.NORTH); editorBox.add(card(editor), BorderLayout.CENTER);
        editorBox.setBorder(new EmptyBorder(0, 12, 0, 0));
        JPanel outBox = new JPanel(new BorderLayout()); outBox.setBackground(Ui.bg); outBox.add(output); outBox.setBorder(new EmptyBorder(0, 12, 0, 0));
        JSplitPane left = split(JSplitPane.VERTICAL_SPLIT, editorBox, outBox, 0.52);

        cards = new CardLayout();
        viewHost = new JPanel(cards) {
            @Override protected void paintChildren(Graphics g) {
                super.paintChildren(g);
                if (fadeImg != null) { Graphics2D g2 = (Graphics2D) g.create(); g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, Math.max(0f, Math.min(1f, fadeA)))); g2.drawImage(fadeImg, 0, 0, null); g2.dispose(); }
            }
        };
        viewHost.setBackground(Ui.bg);
        for (View v : views) viewHost.add(v, v.id());
        sidebar = new Sidebar();
        JPanel right = new JPanel(new BorderLayout()); right.setBackground(Ui.bg); right.add(sidebar, BorderLayout.WEST); right.add(viewHost, BorderLayout.CENTER);
        JSplitPane main = split(JSplitPane.HORIZONTAL_SPLIT, left, right, 0.34);
        root.add(main, BorderLayout.CENTER);
        root.add(statusBar(), BorderLayout.SOUTH);
        stale.addAll(views);
        return root;
    }

    private JComponent card(JComponent c) {
        JPanel p = new JPanel(new BorderLayout()) {
            @Override protected void paintBorder(Graphics g0) { Graphics2D g = (Graphics2D) g0.create(); Ui.quality(g); g.setColor(Ui.border); g.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12); g.dispose(); }
        };
        p.setOpaque(false); p.setBorder(new EmptyBorder(1, 1, 1, 1)); p.add(c);
        return p;
    }

    private JSplitPane split(int orient, Component a, Component b, double ratio) {
        JSplitPane sp = new JSplitPane(orient, a, b);
        sp.setBorder(null); sp.setDividerSize(8); sp.setContinuousLayout(true); sp.setResizeWeight(ratio); sp.setBackground(Ui.bg); sp.setOneTouchExpandable(false);
        sp.setUI(new BasicSplitPaneUI() {
            @Override public BasicSplitPaneDivider createDefaultDivider() {
                return new BasicSplitPaneDivider(this) {
                    @Override public void paint(Graphics g0) {
                        Graphics2D g = (Graphics2D) g0.create(); Ui.quality(g); g.setColor(Ui.bg); g.fillRect(0, 0, getWidth(), getHeight());
                        g.setColor(Ui.alpha(Ui.muted, 90));
                        if (orient == JSplitPane.HORIZONTAL_SPLIT) g.fillRoundRect(getWidth() / 2 - 1, getHeight() / 2 - 16, 3, 32, 3, 3); else g.fillRoundRect(getWidth() / 2 - 16, getHeight() / 2 - 1, 32, 3, 3, 3);
                        g.dispose();
                    }
                    @Override public void setBorder(javax.swing.border.Border b) { }
                };
            }
        });
        sp.setBorder(null);
        SwingUtilities.invokeLater(() -> sp.setDividerLocation(ratio));
        return sp;
    }

    private JComponent toolbar() {
        JPanel bar = new JPanel(new BorderLayout()) {
            @Override protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create(); g.setColor(Ui.panel); g.fillRect(0, 0, getWidth(), getHeight());
                g.setColor(Ui.border); g.drawLine(0, getHeight() - 1, getWidth(), getHeight() - 1); g.dispose();
            }
        };
        bar.setBorder(new EmptyBorder(8, 16, 8, 16));
        JComponent logo = new JComponent() {
            { setPreferredSize(new Dimension(250, 40)); }
            @Override protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create(); Ui.quality(g);
                g.setColor(Ui.accent); g.fillRoundRect(0, 5, 30, 30, 10, 10);
                g.setColor(Ui.dark ? new Color(0x10131A) : Color.WHITE); g.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)); g.drawOval(7, 12, 16, 16); g.drawLine(15, 20, 15, 15); g.drawLine(15, 20, 19, 22);
                g.setColor(Ui.text); g.setFont(Ui.sans(Font.BOLD, 19f)); g.drawString("Waqt", 40, 22);
                g.setColor(Ui.muted); g.setFont(Ui.sans(Font.PLAIN, 11.5f)); g.drawString("timetable language compiler", 40, 36);
                g.dispose();
            }
        };
        bar.add(logo, BorderLayout.WEST);
        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0)); btns.setOpaque(false);
        btns.add(Ui.button("New", Ui.GHOST, "new", this::newFile)); btns.add(Ui.button("Open", Ui.GHOST, "open", this::openFile)); btns.add(Ui.button("Save", Ui.GHOST, "save", this::saveFile));
        Ui.Btn ex = Ui.button("Examples", Ui.SECONDARY, "list", null);
        ex.addActionListener(e -> examplesMenu().show(ex, 0, ex.getHeight() + 4));
        btns.add(ex);
        autoBtn = Ui.button(autoRun ? "Auto-run: on" : "Auto-run: off", Ui.SECONDARY, "bolt", () -> { autoRun = !autoRun; autoBtn.setText(autoRun ? "Auto-run: on" : "Auto-run: off"); if (autoRun) compileNow(); autoBtn.repaint(); });
        btns.add(autoBtn);
        Ui.Btn run = Ui.button("Run", Ui.PRIMARY, "play", this::compileNow); run.setToolTipText("Run  (Ctrl+Enter or F5)"); btns.add(run);
        btns.add(Ui.button(Ui.dark ? "Light" : "Dark", Ui.GHOST, Ui.dark ? "sun" : "moon", this::toggleTheme));
        bar.add(btns, BorderLayout.EAST);
        return bar;
    }

    private JComponent editorHeader() {
        JPanel h = new JPanel(new BorderLayout()); h.setOpaque(false); h.setBorder(new EmptyBorder(10, 2, 8, 2));
        fileLabel = Ui.label(fileName, Font.BOLD, 13f, Ui.text);
        problemChip = Ui.chip("no problems", Ui.OK);
        JPanel r = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0)); r.setOpaque(false); r.add(problemChip);
        h.add(fileLabel, BorderLayout.WEST); h.add(r, BorderLayout.EAST);
        return h;
    }

    private JComponent statusBar() {
        JPanel s = new JPanel(new BorderLayout()) {
            @Override protected void paintComponent(Graphics g0) { Graphics2D g = (Graphics2D) g0.create(); g.setColor(Ui.panel); g.fillRect(0, 0, getWidth(), getHeight()); g.setColor(Ui.border); g.drawLine(0, 0, getWidth(), 0); g.dispose(); }
        };
        s.setBorder(new EmptyBorder(5, 16, 5, 16));
        posLabel = Ui.label("Ln 1, Col 1", Font.PLAIN, 12f, Ui.muted);
        infoLabel = Ui.label(" ", Font.PLAIN, 12f, Ui.muted);
        toastLabel = Ui.label(" ", Font.BOLD, 12f, Ui.accent);
        JPanel mid = new JPanel(new FlowLayout(FlowLayout.LEFT, 24, 0)); mid.setOpaque(false); mid.add(posLabel); mid.add(infoLabel);
        s.add(mid, BorderLayout.WEST); s.add(toastLabel, BorderLayout.EAST);
        return s;
    }

    private JPopupMenu examplesMenu() {
        JPopupMenu m = new JPopupMenu(); String grp = null;
        for (Example e : Tests.examples()) {
            if (!e.group.equals(grp)) { grp = e.group; if (m.getComponentCount() > 0) m.addSeparator(); JMenuItem h = new JMenuItem(grp.toUpperCase()); h.setEnabled(false); h.setFont(Ui.sans(Font.BOLD, 10.5f)); m.add(h); }
            JMenuItem it = new JMenuItem(e.title + (e.isError() ? "   (" + e.err + " error)" : "")); it.addActionListener(a -> { setSource(e.code, e.id + ".waqt"); toast("Loaded: " + e.title); });
            m.add(it);
        }
        return m;
    }

    private void installKeys() {
        JRootPane rp = frame.getRootPane(); int mask = Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();
        bind(rp, KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, mask), "run", this::compileNow);
        bind(rp, KeyStroke.getKeyStroke(KeyEvent.VK_F5, 0), "run2", this::compileNow);
        bind(rp, KeyStroke.getKeyStroke(KeyEvent.VK_S, mask), "save", this::saveFile);
        bind(rp, KeyStroke.getKeyStroke(KeyEvent.VK_O, mask), "open", this::openFile);
    }
    private void bind(JRootPane rp, KeyStroke ks, String name, Runnable r) {
        rp.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(ks, name);
        rp.getActionMap().put(name, new AbstractAction() { public void actionPerformed(ActionEvent e) { r.run(); } });
    }

    /* ---------------- compiling ---------------- */
    private void scheduleCompile() {
        if (!autoRun) return;
        if (compileTimer == null) { compileTimer = new javax.swing.Timer(250, e -> compile(false)); compileTimer.setRepeats(false); }
        compileTimer.restart();
    }

    /** an explicit run (button, shortcut, loading an example): the pipeline strip animates */
    @Override public void compileNow() { compile(true); }

    private void compile(boolean animate) {
        if (editor == null) return;
        source = editor.getText();
        long t0 = System.nanoTime();
        result = WaqtCompiler.compile(source);
        double ms = (System.nanoTime() - t0) / 1e6;
        output.update(result);
        pipeline.update(result, animate);
        editor.setProblems(result.problems, result.warnings);
        int n = result.problems.size();
        problemChip.set(n == 0 ? (result.warnings.isEmpty() ? "no problems" : result.warnings.size() + " warning" + (result.warnings.size() == 1 ? "" : "s")) : n + (n == 1 ? " error" : " errors"), n == 0 ? (result.warnings.isEmpty() ? Ui.OK : Ui.WARN) : Ui.ERR);
        infoLabel.setText(result.ok ? "Compiled in " + String.format("%.1f", ms) + " ms · " + (result.run == null ? 0 : result.run.timetable.size()) + " classes" : "Stopped at the " + result.failedAt + " phase");
        stale.addAll(views);
        if (traceStep >= 0) traceStep = -1;
        sidebar.repaint();
        showView(currentId);
    }

    /* ---------------- views ---------------- */
    @Override public void showView(String id) {
        View v = byId.get(id); if (v == null) return;
        boolean change = current != null && !id.equals(currentId);
        if (change) snapshotForFade();
        currentId = id; current = v;
        if (result != null && stale.remove(v)) { try { v.refresh(); } catch (RuntimeException ex) { ex.printStackTrace(); } }
        cards.show(viewHost, id); sidebar.repaint(); if (pipeline != null) pipeline.setActiveView(id);
        if (change) startFade();
    }
    public String currentViewId() { return currentId; }

    /** a short cross-fade when the user opens another view */
    private void snapshotForFade() {
        int w = viewHost.getWidth(), h = viewHost.getHeight();
        if (w <= 0 || h <= 0 || !viewHost.isShowing()) { fadeImg = null; return; }
        java.awt.image.BufferedImage im = new java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_RGB);
        Graphics2D g = im.createGraphics(); viewHost.paint(g); g.dispose(); fadeImg = im;
    }
    private void startFade() {
        if (fadeImg == null) return;
        fadeA = 1f; if (fadeTimer != null) fadeTimer.stop();
        final long t0 = System.nanoTime();
        fadeTimer = new javax.swing.Timer(16, e -> { fadeA = 1f - (System.nanoTime() - t0) / 170e6f; if (fadeA <= 0f) { fadeImg = null; ((javax.swing.Timer) e.getSource()).stop(); } viewHost.repaint(); });
        fadeTimer.start();
    }

    /* ---- remember light / dark between runs ---- */
    private static Path prefFile() { return Paths.get(System.getProperty("user.home"), ".waqt", "theme.txt"); }
    private static boolean loadDark() {
        try { return Files.exists(prefFile()) && new String(Files.readAllBytes(prefFile()), StandardCharsets.UTF_8).trim().equals("dark"); } catch (Exception e) { return false; }
    }
    private static void saveDark(boolean d) {
        try { Files.createDirectories(prefFile().getParent()); Files.write(prefFile(), (d ? "dark" : "light").getBytes(StandardCharsets.UTF_8)); } catch (Exception ignored) { }
    }

    @Override public String source() { return editor != null ? editor.getText() : source; }
    @Override public WaqtCompiler.Result result() { return result; }
    @Override public String fileName() { return fileName; }
    @Override public void gotoLine(int line, int col) { editor.goTo(line, col); }
    @Override public void setSource(String code, String name) {
        fileName = name == null ? "untitled.waqt" : name; filePath = null; editor.setText(code); dirty = false; updateTitle(); compileNow();
    }
    @Override public int traceStep() { return traceStep; }
    @Override public void setTraceStep(int i) { traceStep = i; for (View v : views) if (v != current && (v.id().equals("grammar") || v.id().equals("table") || v.id().equals("tree"))) stale.add(v); }
    @Override public boolean isDark() { return Ui.dark; }
    @Override public void toast(String m) {
        toastLabel.setText(m);
        if (toastTimer != null) toastTimer.stop();
        toastTimer = new javax.swing.Timer(2600, e -> toastLabel.setText(" ")); toastTimer.setRepeats(false); toastTimer.start();
    }

    private void updateTitle() {
        if (frame != null) frame.setTitle("Waqt  -  " + fileName + (dirty ? " *" : ""));
        if (fileLabel != null) fileLabel.setText(fileName + (dirty ? "  •" : ""));
    }

    /* ---------------- files and theme ---------------- */
    private void newFile() { setSource("", "untitled.waqt"); }
    private void openFile() {
        JFileChooser fc = new JFileChooser(filePath != null ? filePath.getParent().toFile() : new File(System.getProperty("user.home")));
        fc.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("Waqt programs (*.waqt, *.txt)", "waqt", "txt"));
        if (fc.showOpenDialog(frame) != JFileChooser.APPROVE_OPTION) return;
        try {
            String s = new String(Files.readAllBytes(fc.getSelectedFile().toPath()), StandardCharsets.UTF_8);
            setSource(s, fc.getSelectedFile().getName()); filePath = fc.getSelectedFile().toPath(); toast("Opened " + fileName);
        } catch (Exception e) { JOptionPane.showMessageDialog(frame, "Could not open the file: " + e.getMessage()); }
    }
    private void saveFile() {
        try {
            if (filePath == null) {
                JFileChooser fc = new JFileChooser(new File(System.getProperty("user.home"))); fc.setSelectedFile(new File(fileName));
                if (fc.showSaveDialog(frame) != JFileChooser.APPROVE_OPTION) return;
                File f = fc.getSelectedFile(); if (!f.getName().contains(".")) f = new File(f.getPath() + ".waqt");
                filePath = f.toPath(); fileName = f.getName();
            }
            Files.write(filePath, editor.getText().getBytes(StandardCharsets.UTF_8)); dirty = false; updateTitle(); toast("Saved " + fileName);
        } catch (Exception e) { JOptionPane.showMessageDialog(frame, "Could not save the file: " + e.getMessage()); }
    }

    private void toggleTheme() {
        String code = editor.getText(); String id = currentId;
        Ui.setDark(!Ui.dark); saveDark(Ui.dark);
        views.clear(); byId.clear();
        views.addAll(Arrays.asList(new TokensView(), new GrammarView(), new TableView(), new TraceView(), new TreeView(), new SddView(), new SemanticView(), new CodeView(), new TimetableView(),
            new LibraryView(), new AnalyzerView(), new LabView(), new TestsView()));
        for (View v : views) { v.attach(this); byId.put(v.id(), v); }
        stale.clear(); current = null;
        frame.setContentPane(build()); frame.revalidate();
        currentId = id; fadeImg = null; editor.setText(code); dirty = false; updateTitle();
        frame.repaint();
    }

    /** for screenshots and tests */
    public void setDarkForTest(boolean d) { if (d != Ui.dark) toggleTheme(); }

    /* ---------------- sidebar ---------------- */
    private final class Sidebar extends JPanel {
        private final Map<String, Item> items = new LinkedHashMap<>();
        Sidebar() {
            setLayout(new BoxLayout(this, BoxLayout.Y_AXIS)); setOpaque(false); setBorder(new EmptyBorder(6, 8, 8, 6)); setPreferredSize(new Dimension(156, 10));
            add(head("COMPILER PHASES"));
            for (View v : views) if (v.group().equals("phase")) add(item(v));
            add(Box.createVerticalStrut(10)); add(head("TOOLS"));
            for (View v : views) if (!v.group().equals("phase")) add(item(v));
            add(Box.createVerticalGlue());
        }
        private JComponent head(String s) { JLabel l = Ui.label(s, Font.BOLD, 10.5f, Ui.muted); l.setBorder(new EmptyBorder(8, 10, 5, 0)); return l; }
        private Item item(View v) { Item i = new Item(v); items.put(v.id(), i); return i; }
        @Override protected void paintComponent(Graphics g) { }
    }
    private final class Item extends JComponent {
        private final View v; private boolean hover;
        Item(View v) {
            this.v = v; setAlignmentX(Component.LEFT_ALIGNMENT); setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                public void mouseEntered(MouseEvent e) { hover = true; repaint(); }
                public void mouseExited(MouseEvent e) { hover = false; repaint(); }
                public void mouseClicked(MouseEvent e) { showView(v.id()); }
            });
            setToolTipText(v.title());
        }
        @Override public Dimension getPreferredSize() { return new Dimension(150, 32); }
        @Override public Dimension getMaximumSize() { return new Dimension(Integer.MAX_VALUE, 32); }
        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create(); Ui.quality(g);
            boolean sel = v.id().equals(currentId);
            if (sel) { g.setColor(Ui.accentSoft); g.fillRoundRect(0, 1, getWidth(), getHeight() - 2, 10, 10); }
            else if (hover) { g.setColor(Ui.panel2); g.fillRoundRect(0, 1, getWidth(), getHeight() - 2, 10, 10); }
            g.setFont(Ui.sans(sel ? Font.BOLD : Font.PLAIN, 13f)); g.setColor(sel ? Ui.accent : Ui.text);
            FontMetrics fm = g.getFontMetrics(); g.drawString(v.title(), 12, (getHeight() - fm.getHeight()) / 2 + fm.getAscent());
            String ph = v.phase();
            if (ph != null && result != null) {
                String st = result.phases.get(ph);
                Color c = st == null ? Ui.alpha(Ui.muted, 120) : st.equals("ok") ? Ui.ok : Ui.err;
                g.setColor(c); g.fillOval(getWidth() - 16, getHeight() / 2 - 3, 7, 7);
            }
            g.dispose();
        }
    }
}
