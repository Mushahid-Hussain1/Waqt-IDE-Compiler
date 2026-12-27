package waqt.ui;

import javax.swing.*;
import javax.swing.text.html.*;
import java.awt.*;

/** read-only wrapping HTML text (a JLabel does not wrap) */
final class Rich extends JEditorPane {
    Rich(String body, float size) {
        setContentType("text/html"); setEditable(false); setOpaque(false); setBorder(null); setAlignmentX(Component.LEFT_ALIGNMENT); setFocusable(false);
        HTMLEditorKit kit = (HTMLEditorKit) getEditorKit(); StyleSheet ss = new StyleSheet(); ss.addStyleSheet(kit.getStyleSheet()); kit.setStyleSheet(ss);
        putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES, Boolean.TRUE); setFont(Ui.sans(Font.PLAIN, size)); setForeground(Ui.text);
        set(body, size);
    }
    void set(String body, float size) {
        StyleSheet ss = ((HTMLEditorKit) getEditorKit()).getStyleSheet();
        ss.addRule("body { font-family: '" + Ui.sans(Font.PLAIN, size).getFamily() + "'; font-size: " + Math.round(size) + "pt; color: " + Ui.hex(Ui.text) + "; margin: 0; }");
        ss.addRule("code { font-family: monospaced; color: " + Ui.hex(Ui.accent) + "; }");
        ss.addRule("b { color: " + Ui.hex(Ui.text) + "; }");
        setText("<html><body>" + body + "</body></html>");
    }
    @Override public Dimension getMaximumSize() { return new Dimension(Integer.MAX_VALUE, getPreferredSize().height); }
}
