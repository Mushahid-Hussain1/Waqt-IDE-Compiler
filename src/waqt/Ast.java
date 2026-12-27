package waqt;

import java.util.*;

/** The abstract syntax tree: what the semantic rules of the SDD build from the parse tree. */
public final class Ast {
    private Ast() {}

    public static final class Attr {
        public String kind;                       // subject | day | time | room | teacher
        public Tok tok, kwTok, startTok, sepTok, endTok;
        public String text, name; public int idx;
    }
    public static final class Stmt {
        public String k;                          // Slot | Free | Clash
        public Tok tok, dayTok; public List<Attr> attrs; public int idx; public String name; public int line;
    }
    public static final class Program { public List<Stmt> items = new ArrayList<>(); }
    /** simple labelled tree, used to draw the AST */
    public static final class TNode {
        public String label, sub; public List<TNode> children = new ArrayList<>();
        public TNode(String label, String sub) { this.label = label; this.sub = sub; }
    }

    private static Attr nameAttr(LL1.Node nameNode, String kind, Tok kw) {
        Tok t = nameNode.children.get(0).tok;
        Attr a = new Attr(); a.kind = kind; a.tok = t; a.text = t.kind.equals("str") ? t.strValue : t.lexeme; a.kwTok = kw; return a;
    }
    private static Attr attr(LL1.Node n) {
        LL1.Node c = n.children.get(0);
        if (c.sym.equals("Name")) return nameAttr(c, "subject", null);
        if (c.sym.equals("day")) { Attr a = new Attr(); a.kind = "day"; a.tok = c.tok; a.idx = c.tok.day.idx; a.name = c.tok.day.name; return a; }
        if (c.sym.equals("TimeRange")) {
            Attr a = new Attr(); a.kind = "time";
            a.startTok = c.children.get(0).tok; a.sepTok = c.children.get(1).children.get(0).tok; a.endTok = c.children.get(2).tok; a.tok = a.startTok;
            return a;
        }
        return nameAttr(n.children.get(1), c.sym.equals("room") ? "room" : "teacher", c.tok);
    }
    private static Stmt stmt(LL1.Node n) {
        LL1.Node f = n.children.get(0);
        Stmt s = new Stmt();
        if (f.sym.equals("free")) {
            s.k = "Free"; s.tok = f.tok; s.dayTok = n.children.get(1).tok; s.idx = s.dayTok.day.idx; s.name = s.dayTok.day.name; s.line = f.tok.line; return s;
        }
        if (f.sym.equals("clash")) { s.k = "Clash"; s.tok = f.tok; s.line = f.tok.line; return s; }
        s.k = "Slot"; s.attrs = new ArrayList<>(); s.attrs.add(attr(f));
        LL1.Node l = n.children.get(1);
        while (!l.children.isEmpty() && !l.children.get(0).isEps) { s.attrs.add(attr(l.children.get(0))); l = l.children.get(1); }
        Attr a0 = s.attrs.get(0);
        s.tok = a0.kwTok != null ? a0.kwTok : a0.tok; s.line = s.tok.line;
        return s;
    }
    public static Program build(LL1.Node root) {
        Program p = new Program();
        LL1.Node l = root.children.get(0);
        while (!l.children.isEmpty() && !l.children.get(0).isEps) { p.items.add(stmt(l.children.get(0))); l = l.children.get(1); }
        return p;
    }
    public static TNode toTree(Program p) {
        TNode root = new TNode("Program", "");
        for (Stmt s : p.items) {
            if (s.k.equals("Slot")) {
                TNode n = new TNode("Slot", "");
                for (Attr a : s.attrs) {
                    switch (a.kind) {
                        case "subject": n.children.add(new TNode("Subject", a.text)); break;
                        case "day": n.children.add(new TNode("Day", a.name)); break;
                        case "time": n.children.add(new TNode("Time", a.startTok.lexeme + " " + a.sepTok.lexeme + " " + a.endTok.lexeme)); break;
                        case "room": n.children.add(new TNode("Room", a.text)); break;
                        default: n.children.add(new TNode("Teacher", a.text));
                    }
                }
                root.children.add(n);
            } else if (s.k.equals("Free")) root.children.add(new TNode("Free", s.name));
            else root.children.add(new TNode("Clash", ""));
        }
        return root;
    }
}
