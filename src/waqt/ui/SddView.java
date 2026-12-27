package waqt.ui;

import waqt.*;
import javax.swing.*;
import javax.swing.table.*;
import java.awt.*;
import java.util.*;
import java.util.List;

/** Syntax Directed Definition: a semantic rule for every production. */
public final class SddView extends View {
    @Override public String id() { return "sdd"; }
    @Override public String title() { return "SDD"; }

    @Override public void refresh() {
        Grammar.Model m = WaqtCompiler.model(); Vx.Usage us = Vx.usage(res());
        Ui.Page p = Ui.page();
        p.add(Ui.h1("Syntax Directed Definition (SDD)"));
        p.add(Ui.lead("Each production carries a semantic rule. After the parser has built the parse tree, one walk over the tree applies these rules (children first, left to right); the result is the abstract syntax tree (AST) that semantic analysis and code generation use. Because every attribute is synthesized, the same rules could also run during parsing."));
        p.add(Ui.gap(8));
        Ui.Card a = Ui.card(Ui.label("Attributes", Font.BOLD, 13.5f, Ui.accent), Ui.gap(4),
            Ui.para(".text the characters of a name · .value what the lexer computed for a token (day number 0 = Mon … 6 = Sun) · .minutes minutes after midnight (9am → 540) · .start / .end the two minutes of a time range · .sep the separator (- or to) · .list the details of a statement · .node an AST node (one detail, one statement). All are synthesized (computed from the children): the SDD is S-attributed."));
        a.tint(Ui.accentSoft, Ui.accent); p.add(a); p.add(Ui.gap(8));
        p.add(Ui.card(Ui.label("Why no inherited attributes?", Font.BOLD, 13.5f, Ui.text), Ui.gap(4), Ui.para(Lang.SDD_NOTE))); p.add(Ui.gap(8));

        String[][] ex = {
            {"P10  Attr → day", "Attr.node = Day(day.value)", "Day(0)"},
            {"P16  TimeRange → time RangeSep time   (P18 RangeSep → to)", "TimeRange.start = time₁.minutes ; TimeRange.end = time₂.minutes", "start 540, end 600"},
            {"P11  Attr → TimeRange", "Attr.node = Time(TimeRange.start, TimeRange.end)", "Time(540, 600)"},
            {"P14  Name → id,   P9  Attr → Name", "Name.text = id.lexeme ; Attr.node = Subject(Name.text)", "Subject(\"Math\")"},
            {"P8  AttrList → ε", "AttrList.list = [ ]", "[ ]"},
            {"P7  AttrList → Attr AttrList   (used twice)", "AttrList.list = [Attr.node] + AttrList₁.list", "[Subject], then [Time, Subject]"},
            {"P4  Stmt → Attr AttrList ;", "Stmt.node = Slot([Attr.node] + AttrList.list)", "Slot(Day, Time, Subject)"}};
        StringBuilder eh = new StringBuilder("<table width='100%' cellpadding='5' cellspacing='0'><tr bgcolor='" + Ui.hex(Ui.panel2) + "'><td><b style='color:" + Ui.hex(Ui.muted) + "'>Production used</b></td><td><b style='color:" + Ui.hex(Ui.muted) + "'>Semantic rule fired</b></td><td><b style='color:" + Ui.hex(Ui.muted) + "'>Value</b></td></tr>");
        int ei = 0; for (String[] row : ex) eh.append("<tr bgcolor='").append(ei++ % 2 == 0 ? Ui.hex(Ui.panel) : Ui.hex(Ui.blend(Ui.panel, Ui.panel2, .45))).append("'><td>").append(Ui.esc(row[0])).append("</td><td><code>").append(Ui.esc(row[1])).append("</code></td><td><b>").append(Ui.esc(row[2])).append("</b></td></tr>");
        eh.append("</table>");
        Ui.Card wk = Ui.card(Ui.label("Worked example:  Mon 9am to 10am Math;", Font.BOLD, 13.5f, Ui.text), Ui.gap(8), new Rich(eh.toString(), 12.5f), Ui.gap(8),
            Ui.lead("The order of the details does not matter to the grammar (AttrList accepts them in any order) nor to the result: every order of a valid class builds the same timetable entry. The semantic phase checks that each detail appears the right number of times; only the wording of an error and the 'Written order' column depend on the order."));
        p.add(wk);

        p.add(Ui.h2("All " + m.prods.size() + " rules"));
        p.add(Ui.small("Rules used by the current program are shaded green."));
        p.add(Ui.gap(6));
        StringBuilder h = new StringBuilder("<table width='100%' cellpadding='6' cellspacing='0'><tr bgcolor='" + Ui.hex(Ui.panel2) + "'><td width='50'><b style='color:" + Ui.hex(Ui.muted) + "'>P#</b></td><td width='240'><b style='color:" + Ui.hex(Ui.muted) + "'>Production</b></td><td><b style='color:" + Ui.hex(Ui.muted) + "'>Semantic rule</b></td></tr>");
        String fam = null;
        for (Grammar.Prod pr : m.prods) {
            if (!pr.family.equals(fam)) { fam = pr.family; h.append("<tr bgcolor='").append(Ui.hex(Ui.panel2)).append("'><td colspan='3'><b style='color:").append(Ui.hex(Ui.muted)).append("'>").append(Ui.esc(fam)).append("</b></td></tr>"); }
            h.append("<tr bgcolor='").append(us.prods.containsKey(pr.id) ? Ui.hex(Ui.okSoft) : Ui.hex(Ui.panel)).append("'><td><b style='color:").append(Ui.hex(Ui.accent)).append("'>P").append(pr.id).append("</b></td><td>")
                .append(Ui.prodHtml(pr, m).replace("<html>", "").replace("</html>", "")).append("</td><td><code>").append(Ui.esc(Lang.SDD.getOrDefault(pr.id, ""))).append("</code></td></tr>");
        }
        h.append("</table>");
        Ui.Card rc = Ui.card(new Rich(h.toString(), 12.5f)); rc.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6)); p.add(rc);
        setContent(Ui.scrollPage(p));
    }
}
