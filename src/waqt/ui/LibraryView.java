package waqt.ui;

import waqt.*;
import javax.swing.*;
import java.awt.*;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.List;
import java.util.stream.Stream;

/** Built-in programs and "My programs" (saved as files in ~/.waqt/programs). */
public final class LibraryView extends View {
    @Override public String id() { return "library"; }
    @Override public String title() { return "Library"; }
    @Override public String group() { return "tool"; }

    static Path dir() { Path d = Paths.get(System.getProperty("user.home"), ".waqt", "programs"); try { Files.createDirectories(d); } catch (IOException e) { /* ignore */ } return d; }
    private String saveName = "";

    @Override public void refresh() {
        Ui.Page p = Ui.page();
        p.add(Ui.h1("Built-in programs"));
        p.add(Ui.lead("Pick a program: it is loaded into the editor and compiled at once. Programs marked with an error are wrong on purpose, to show what each compiler phase reports."));
        List<String> groups = new ArrayList<>(); for (Example e : Tests.examples()) if (!groups.contains(e.group)) groups.add(e.group);
        for (String g : groups) {
            p.add(Ui.h2(g));
            JPanel grid = new JPanel(new GridLayout(0, 2, 12, 12)) { @Override public Dimension getMaximumSize() { return new Dimension(Integer.MAX_VALUE, getPreferredSize().height); } };
            grid.setOpaque(false); grid.setAlignmentX(Component.LEFT_ALIGNMENT);
            int n = 0;
            for (Example e : Tests.examples()) if (e.group.equals(g)) { grid.add(card(e)); n++; }
            if (n % 2 == 1) { JPanel filler = new JPanel(); filler.setOpaque(false); grid.add(filler); }
            p.add(grid);
        }
        p.add(Ui.h2("My programs"));
        Ui.Card mine = Ui.card();
        JTextField name = Ui.filterField("Name for the current program", s -> saveName = s); name.setText(saveName);
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0)) { @Override public Dimension getMaximumSize() { return new Dimension(Integer.MAX_VALUE, getPreferredSize().height); } };
        row.setOpaque(false); row.setAlignmentX(Component.LEFT_ALIGNMENT);
        row.add(name); row.add(Ui.button("Save current program", Ui.SECONDARY, () -> save(name.getText())));
        row.add(Ui.small("saved as files in  " + dir()));
        mine.add(row); mine.add(Ui.gap(8));
        List<Path> files = new ArrayList<>();
        try (Stream<Path> st = Files.list(dir())) { st.filter(f -> f.toString().endsWith(".waqt")).sorted().forEach(files::add); } catch (IOException e) { /* ignore */ }
        if (files.isEmpty()) mine.add(Ui.lead("No saved programs yet."));
        for (Path f : files) {
            String nm = f.getFileName().toString().replaceFirst("\\.waqt$", "");
            JPanel r = new JPanel(new BorderLayout(8, 0)) { @Override public Dimension getMaximumSize() { return new Dimension(Integer.MAX_VALUE, getPreferredSize().height); } };
            r.setOpaque(false); r.setAlignmentX(Component.LEFT_ALIGNMENT); r.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, Ui.border), BorderFactory.createEmptyBorder(6, 0, 6, 0)));
            r.add(Ui.label(nm, Font.BOLD, 13.5f, Ui.text), BorderLayout.CENTER);
            JPanel b = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0)); b.setOpaque(false);
            b.add(Ui.button("Load", Ui.SECONDARY, () -> { try { ses.setSource(Files.readString(f, StandardCharsets.UTF_8), nm + ".waqt"); } catch (IOException e) { ses.toast("Could not read the file"); } }));
            b.add(Ui.button("Delete", Ui.GHOST, () -> { try { Files.deleteIfExists(f); } catch (IOException e) { ses.toast("Could not delete"); } keepScroll = true; refresh(); }));
            r.add(b, BorderLayout.EAST); mine.add(r);
        }
        p.add(mine);
        setContent(Ui.scrollPage(p));
    }

    private void save(String n) {
        String nm = n.trim().replaceAll("[\\\\/:*?\"<>|]", "_"); if (nm.isEmpty()) nm = "program " + (1 + countFiles());
        try { Files.writeString(dir().resolve(nm + ".waqt"), ses.source(), StandardCharsets.UTF_8); ses.toast("Saved \"" + nm + "\""); saveName = ""; keepScroll = true; refresh(); } catch (IOException e) { ses.toast("Could not save: " + e.getMessage()); }
    }
    private int countFiles() { try (Stream<Path> st = Files.list(dir())) { return (int) st.filter(f -> f.toString().endsWith(".waqt")).count(); } catch (IOException e) { return 0; } }

    private JComponent card(Example e) {
        Ui.Card c = Ui.card(); if (e.isError()) c.tint(Ui.errSoft, Ui.err);
        JPanel head = new JPanel(new BorderLayout(8, 0)); head.setOpaque(false); head.setAlignmentX(Component.LEFT_ALIGNMENT);
        head.add(Ui.label(e.title, Font.BOLD, 14f, Ui.text), BorderLayout.CENTER);
        if (e.isError()) { JPanel w = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0)); w.setOpaque(false); w.add(Ui.chip(e.err + " error", Ui.ERR)); head.add(w, BorderLayout.EAST); }
        head.setMaximumSize(new Dimension(Integer.MAX_VALUE, head.getPreferredSize().height)); c.add(head); c.add(Ui.gap(4));
        c.add(Ui.lead(e.desc)); c.add(Ui.gap(4));
        c.add(Ui.lead("#" + String.join("   #", e.tags))); c.add(Ui.gap(6));
        JTextArea ta = (JTextArea) Ui.codeBox(e.code.trim()); ta.setFont(Ui.mono(11.5f)); c.add(ta); c.add(Ui.gap(8));
        c.add(Ui.button("Load into editor", Ui.PRIMARY, () -> { ses.setSource(e.code, e.id + ".waqt"); ses.toast("Loaded: " + e.title); }));
        return c;
    }
}
