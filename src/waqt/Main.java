package waqt;

import java.util.*;

/** Command line: java -jar Waqt.jar --test   |   --web (browser IDE)   |   file.waqt   |   --swing or no arguments: Swing IDE */
public final class Main {
    public static void main(String[] args) throws Exception {
        System.setOut(new java.io.PrintStream(new java.io.FileOutputStream(java.io.FileDescriptor.out), true, "UTF-8"));
        System.setErr(new java.io.PrintStream(new java.io.FileOutputStream(java.io.FileDescriptor.err), true, "UTF-8"));
        if (args.length > 0 && args[0].equals("--test")) { System.exit(runTests() ? 0 : 1); return; }
        if (args.length > 0 && args[0].equals("--web")) { waqt.web.WebServer.main(java.util.Arrays.copyOfRange(args, 1, args.length)); return; }
        if (args.length > 0 && (args[0].equals("--help") || args[0].equals("-h"))) { usage(); return; }
        if (args.length > 0 && !args[0].startsWith("-")) { runFile(args[0]); return; }
        if (args.length > 0 && !args[0].equals("--swing")) { System.err.println("Unknown option: " + args[0]); usage(); System.exit(2); return; }
        try {
            Class.forName("waqt.ui.App").getMethod("main", String[].class).invoke(null, (Object) args);
        } catch (ClassNotFoundException e) { System.err.println("The GUI is not part of this build."); }
    }

    static void usage() {
        System.out.println("Waqt timetable compiler\n"
            + "  java -jar Waqt.jar --web [--port N] [--no-browser]   browser IDE (React)\n"
            + "  java -jar Waqt.jar file.waqt                         compile and run a file\n"
            + "  java -jar Waqt.jar --test                            built-in tests\n"
            + "  java -jar Waqt.jar --swing                           classic Swing IDE");
    }

    static boolean runTests() {
        List<Tests.Check> checks = Tests.grammarChecks();
        int bad = 0;
        for (Tests.Check c : checks) { System.out.println((c.status.equals("pass") ? "PASS  " : "FAIL  ") + c.name + "  (" + c.detail + ")"); if (!c.status.equals("pass")) bad++; }
        List<Tests.Row> rows = Tests.runAll(); int pass = 0;
        for (Tests.Row r : rows) { if (r.status.equals("pass")) pass++; else { bad++; System.out.println("FAIL  [" + r.group + "] " + r.name + "\n      " + r.detail); } }
        System.out.println(pass + " / " + rows.size() + " program tests passed, " + (checks.size() - (int) checks.stream().filter(c -> !c.status.equals("pass")).count()) + " / " + checks.size() + " grammar checks passed");
        return bad == 0;
    }

    static void runFile(String path) throws Exception {
        String src;
        try { src = new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(path)), java.nio.charset.StandardCharsets.UTF_8); }
        catch (java.io.IOException | RuntimeException e) { System.err.println("Cannot read the file " + path + " (" + e.getClass().getSimpleName() + ")"); System.exit(2); return; }
        WaqtCompiler.Result r = WaqtCompiler.compile(src);
        for (Problem p : r.problems) System.out.println(p.phase + " error at line " + p.line + ", column " + p.col + ": " + p.msg);
        for (Semantic.Warning w : r.warnings) System.out.println("warning at line " + w.line + ": " + w.msg);
        if (r.ok) {
            for (VM.Out o : r.run.output) System.out.println(o.text);
            System.out.println("-- timetable --");
            for (VM.Row row : r.run.timetable) System.out.println(VM.rowText(row));
        }
        System.exit(r.ok ? 0 : 1);
    }
}
