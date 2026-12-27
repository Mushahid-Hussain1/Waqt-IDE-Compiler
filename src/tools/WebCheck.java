package tools;

import waqt.*;
import waqt.web.*;
import java.nio.file.*;
import java.util.*;

/**
 * Property tests for everything the web IDE adds on top of the compiler.
 *   java -cp Waqt.jar tools.WebCheck corpus.jsonl [maxPrograms] [hard_tests_folder]
 * For every program it checks:
 *   1. the JSON API answers, and agrees with the compiler result (tokens, problems, output);
 *   2. VmTrace (the step recorder behind the VM tab) gives exactly the same output / timetable / error as VM.runStack;
 *   3. all 16 optimizer switch combinations produce the same program behaviour, on TAC and on stack code;
 *   4. five different working-day windows: stack VM == TAC interpreter;
 *   5. parser recovery off: no program is accepted that recovery-on rejects, the first syntax error is identical.
 */
public class WebCheck {
    static int fails = 0, checks = 0; static final List<String> samples = new ArrayList<>();
    static void fail(String what, String src) { fails++; if (samples.size() < 15) samples.add(what + "\n   program: " + src.replace("\n", "\\n")); }
    static void check(boolean ok, String what, String src) { checks++; if (!ok) fail(what, src); }

    static String probs(List<Problem> ps) { StringBuilder sb = new StringBuilder(); for (Problem p : ps) sb.append(p.phase).append(':').append(p.line).append(':').append(p.col).append(':').append(p.len).append(':').append(p.msg).append('\n'); return sb.toString(); }
    static String outSig(VM.RunResult r) { return r == null ? "null" : VM.sig(r.output, true) + "#" + VM.sig(r.timetable) + "#" + r.error; }

    static void one(String src) {
        WaqtCompiler.Options def = new WaqtCompiler.Options();
        WaqtCompiler.Result base = WaqtCompiler.compile(src, true, def);

        // 1. API
        Map<String, Object> api = Api.compile(src, def);
        String json = Json.of(api);
        check(json.length() > 20 && json.startsWith("{") && json.endsWith("}"), "API returned something that is not a JSON object", src);
        if (api.get("limit") == null) {
            check(Boolean.valueOf(base.ok).equals(api.get("ok")), "API ok flag differs from compiler", src);
            @SuppressWarnings("unchecked") List<Object> toks = (List<Object>) api.get("tokens");
            check(toks != null && toks.size() == base.lex.tokens.size(), "API token count differs", src);
            @SuppressWarnings("unchecked") List<Object> pr = (List<Object>) api.get("problems");
            check(pr != null && pr.size() == base.problems.size(), "API problem count differs", src);
        }

        // 2. VmTrace == VM.runStack
        if (base.stack != null && base.run != null) {
            VmTrace.Result vt = VmTrace.run(base.stack, VM.WIN_START, VM.WIN_END, 3000);
            StringBuilder a = new StringBuilder(); for (String[] o : vt.output) a.append(o[0]).append('|').append(o[1]).append('|').append(o[2]).append('\n');
            StringBuilder b = new StringBuilder(); for (VM.Out o : base.run.output) b.append(o.kind).append('|').append(o.text).append('|').append(o.line).append('\n');
            check(a.toString().equals(b.toString()), "VmTrace output differs from VM.runStack", src);
            check(VM.sig(vt.timetable).equals(VM.sig(base.run.timetable)), "VmTrace timetable differs from VM.runStack", src);
            check(Objects.equals(vt.error, base.run.error), "VmTrace error differs from VM.runStack", src);
            check(vt.stepCount == base.run.steps, "VmTrace step count differs from VM.runStack", src);
        }

        // 3. optimizer combinations
        String baseBehaviour = base.run == null ? "norun" : outSig(base.run);
        for (int m = 0; m < 16; m++) {
            WaqtCompiler.Options o = new WaqtCompiler.Options();
            o.opt.fold = (m & 1) != 0; o.opt.propagate = (m & 2) != 0; o.opt.dead = (m & 4) != 0; o.opt.duplicate = (m & 8) != 0;
            WaqtCompiler.Result r = WaqtCompiler.compile(src, true, o);
            check(r.ok == base.ok, "optimizer combo " + m + " changed ok/failed", src);
            check(probs(r.problems).equals(probs(base.problems)), "optimizer combo " + m + " changed the problems", src);
            if (r.ok) {
                check(outSig(r.run).equals(baseBehaviour), "optimizer combo " + m + " changed the program output", src);
                check(outSig(VM.runTAC(r.opt.code)).equals(baseBehaviour.replace("#null", "#null")) || base.run.error != null, "optimizer combo " + m + ": TAC interpreter disagrees", src);
                check(r.opt.after <= r.opt.before, "optimizer combo " + m + " made the code longer", src);
                if (m == 0) check(r.opt.after == r.opt.before && r.opt.log.isEmpty(), "all passes off must change nothing", src);
            }
        }

        // 4. working-day windows: stack VM and TAC interpreter must agree
        int[][] wins = {{0, 1440}, {540, 960}, {600, 601}, {480, 1080}, {1380, 1440}};
        if (base.ok) for (int[] w : wins) {
            WaqtCompiler.Options o = new WaqtCompiler.Options(); o.winStart = w[0]; o.winEnd = w[1];
            WaqtCompiler.Result r = WaqtCompiler.compile(src, true, o);
            VM.RunResult viaTac = VM.runTAC(r.tac, w[0], w[1]);
            check(VM.sig(r.run.output, true).equals(VM.sig(viaTac.output, true)) && VM.sig(r.run.timetable).equals(VM.sig(viaTac.timetable)), "window " + w[0] + "-" + w[1] + ": stack VM and TAC disagree", src);
            if (w[0] == 480 && w[1] == 1080) check(outSig(r.run).equals(baseBehaviour), "default window differs from default compile", src);
        }

        // 5. recovery off
        WaqtCompiler.Options off = new WaqtCompiler.Options(); off.recover = false;
        WaqtCompiler.Result nr = WaqtCompiler.compile(src, true, off);
        Problem firstOn = null, firstOff = null; int synOn = 0, synOff = 0;
        for (Problem p : base.problems) if (p.phase.equals("syntax")) { if (firstOn == null) firstOn = p; synOn++; }
        for (Problem p : nr.problems) if (p.phase.equals("syntax")) { if (firstOff == null) firstOff = p; synOff++; }
        boolean lexBad = !base.lex.errors.isEmpty();
        // with lexical errors the first parser error is usually a cascade of the lexical error and is dropped on purpose (dropCascade),
        // so exact counts are only demanded for programs that lex cleanly
        check(lexBad ? synOff <= 1 : (synOn == 0 ? synOff == 0 : synOff == 1), "recovery off must stop at the first syntax error (on=" + synOn + " off=" + synOff + ")", src);
        if (!lexBad && firstOn != null && firstOff != null) check(firstOn.line == firstOff.line && firstOn.col == firstOff.col && firstOn.msg.equals(firstOff.msg), "first syntax error differs with recovery off", src);
        check(nr.lex.errors.size() == base.lex.errors.size(), "recovery switch changed the lexical errors", src);
        check(synOn > 0 || probs(nr.problems).equals(probs(base.problems)), "recovery switch changed a program without syntax errors", src);
        check(synOff <= synOn, "recovery off reported more syntax errors than recovery on", src);
        if (synOn == 0 && base.ok) check(nr.ok, "recovery off rejected a valid program", src);
    }

    public static void main(String[] a) throws Exception {
        int max = a.length > 1 ? Integer.parseInt(a[1]) : 2000; long t0 = System.currentTimeMillis(); int n = 0;
        // directed cases: near-duplicates must survive every optimizer combination (regression: duplicate pass with fold/propagate off)
        String[] directed = {
            "Math Mon 9-10;\nMath Mon 11-12;\nfree Mon;\n", "Math Mon 9-10 room A1 by Ali;\nMath Mon 11-12 room A1 by Ali;\nMath Mon 9-10 room A1 by Ali;\nfree Mon;\nclash;\n",
            "Math Mon 9-10;\nmath mon 9-10;\nMath Mon 9-10;\nfree Mon;\n", "Math Mon 9am-10am;\nMath Mon 9-11;\nMath Mon 10-11;\nfree Mon;\nclash;\n",
            "Math Mon 9-10;\nMath Tue 9-10;\nMath Mon 9-10 room X;\nMath Mon 9-10 by Y;\nfree Mon;\nfree Tue;\nclash;\n" };
        for (String d : directed) { one(d); n++; }
        if (a.length > 2) try (var ds = Files.newDirectoryStream(Paths.get(a[2]), "*.waqt")) { List<Path> ps = new ArrayList<>(); ds.forEach(ps::add); Collections.sort(ps); for (Path p : ps) { one(new String(Files.readAllBytes(p), "UTF-8")); n++; } }
        List<String> lines = Files.readAllLines(Paths.get(a[0]));
        int step = Math.max(1, lines.size() / max);
        for (int i = 0; i < lines.size() && n < max + (a.length > 2 ? 100 : 0); i += step) { one(Dump.unjson(lines.get(i))); n++; }
        for (Example e : Tests.examples()) { one(e.code); n++; }
        System.out.println(n + " programs, " + checks + " checks, " + fails + " failures, " + (System.currentTimeMillis() - t0) + " ms");
        for (String s : samples) System.out.println("FAIL: " + s);
        System.exit(fails == 0 ? 0 : 1);
    }
}
