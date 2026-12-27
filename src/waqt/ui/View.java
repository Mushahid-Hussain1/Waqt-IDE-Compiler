package waqt.ui;

import waqt.*;
import javax.swing.*;
import java.awt.*;

/** One screen of the right-hand side (Tokens, Grammar, Tree, ...). refresh() is called when the program changes while the view is visible, and when the view is opened after a change. */
public abstract class View extends JPanel {
    protected Session ses;
    private JComponent content;

    protected View() { super(new BorderLayout()); setBackground(Ui.bg); }

    public void attach(Session s) { this.ses = s; }
    public abstract String id();
    public abstract String title();
    /** "phase" views follow the compiler pipeline; "tool" views are extras */
    public String group() { return "phase"; }
    /** lexer | parser | semantic | code | run | null : which pipeline phase shows a status dot beside this view */
    public String phase() { return null; }
    /** rebuild the content from ses.result() */
    public abstract void refresh();

    /** set by a view before it refreshes itself after a user action, to stay at the same scroll position */
    protected boolean keepScroll;
    protected void setContent(JComponent c) {
        int old = 0;
        if (content instanceof JScrollPane) old = ((JScrollPane) content).getVerticalScrollBar().getValue();
        final int restore = keepScroll ? old : 0; keepScroll = false;
        if (content != null) remove(content);
        content = c; add(c, BorderLayout.CENTER); revalidate(); repaint();
        if (c instanceof JScrollPane) {
            JScrollPane sp = (JScrollPane) c;
            // text fields move the viewport to their caret when they are filled; put the page where we want it
            SwingUtilities.invokeLater(() -> SwingUtilities.invokeLater(() -> sp.getVerticalScrollBar().setValue(restore)));
        }
    }
    protected WaqtCompiler.Result res() { return ses.result(); }

    /** a friendly page for "this phase did not run because of an earlier error" */
    protected JComponent notReached(String phaseName) {
        Ui.Page p = Ui.page();
        p.add(Ui.h1(title()));
        WaqtCompiler.Result r = res();
        String why = r == null ? "Nothing has been compiled yet." : "The " + phaseName + " phase did not run, because the program has " + (r.failedAt == null ? "an error" : "a " + r.failedAt + " error") + ".";
        Ui.Card c = Ui.card(Ui.label("Fix the errors first", Font.BOLD, 15f, Ui.err), Ui.gap(4), Ui.para(why + " Open the problems list under the editor and click a message to jump to the place."));
        c.tint(Ui.errSoft, Ui.err);
        p.add(c);
        return Ui.scrollPage(p);
    }
}
