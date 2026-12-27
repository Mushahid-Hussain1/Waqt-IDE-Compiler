package waqt;

import java.util.*;

/** The whole pipeline: lexer -> parser -> AST -> semantic -> TAC -> optimizer -> stack code -> VM. */
public final class WaqtCompiler {
    private WaqtCompiler() {}

    public static final class Result {
        public String source; public Grammar.Model model;
        public List<Problem> problems = new ArrayList<>(); public List<Semantic.Warning> warnings = new ArrayList<>();
        public Map<String, String> phases = new LinkedHashMap<>(); public Map<String, Double> timings = new LinkedHashMap<>();
        public Lexer.Result lex; public LL1.Result parse; public Ast.Program ast; public Ast.TNode astTree; public Semantic.Result sem;
        public List<Tac.Instr> tac; public Optimizer.Result opt; public List<StackCode.Ins> stack; public VM.RunResult run;
        public boolean ok; public String failedAt;
        /** first problem of the given phase, or the first problem */
        public Problem firstProblem(String phase) { for (Problem p : problems) if (p.phase.equals(phase)) return p; return problems.isEmpty() ? null : problems.get(0); }
    }

    private static Grammar.Model MODEL;
    public static synchronized Grammar.Model model() {
        if (MODEL == null) MODEL = Grammar.build(GrammarData.GRAMMAR_TEXT, "Program");
        return MODEL;
    }

    /** a lexical error hides the syntax errors it causes inside the same statement */
    private static List<Problem> dropCascade(String source, Lexer.Result lexr, List<Problem> syntaxErrors) {
        if (lexr.errors.isEmpty()) return syntaxErrors;
        List<Integer> ls = new ArrayList<>(); ls.add(0);
        for (int i = 0; i < source.length(); i++) if (source.charAt(i) == '\n') ls.add(i + 1);
        List<Tok> semis = new ArrayList<>(); for (Tok t : lexr.tokens) if (t.kind.equals(";")) semis.add(t);
        List<int[]> spans = new ArrayList<>();
        for (Problem le : lexr.errors) {
            Tok b = null; for (Tok t : semis) if (t.end <= le.start) b = t;
            Tok a = null; for (Tok t : semis) if (t.start >= le.start) { a = t; break; }
            spans.add(new int[]{b != null ? b.end : 0, a != null ? a.end : source.length()});
        }
        List<Problem> keep = new ArrayList<>();
        for (Problem e : syntaxErrors) {
            int base = (e.line - 1 >= 0 && e.line - 1 < ls.size()) ? ls.get(e.line - 1) : 0;
            int o = base + e.col - 1; boolean in = false;
            for (int[] sp : spans) if (o >= sp[0] && o <= sp[1]) { in = true; break; }
            if (!in) keep.add(e);
        }
        return keep;
    }

    /** switches the web IDE can change; the defaults reproduce the original behaviour exactly */
    public static final class Options {
        public boolean recover = true;                     // parser error recovery (panic mode)
        public Optimizer.Opts opt = new Optimizer.Opts();  // which optimizer passes run
        public int winStart = VM.WIN_START, winEnd = VM.WIN_END;   // the working day used by "free"
    }

    public static Result compile(String source) { return compile(source, true); }

    public static Result compile(String source, boolean run) { return compile(source, run, new Options()); }

    public static Result compile(String source, boolean run, Options options) {
        if (options == null) options = new Options();
        if (source == null) source = "";
        Result res = new Result(); res.source = source; res.model = model();
        long[] t = {System.nanoTime()};
        java.util.function.Consumer<String> tick = name -> { long n = System.nanoTime(); res.timings.put(name, (n - t[0]) / 1e6); t[0] = n; };
        Lexer.Result lexr = Lexer.lex(source); res.lex = lexr; tick.accept("lexer");
        for (Problem e : lexr.errors) res.problems.add(e.copyWithPhase("lexical"));
        LL1.Opts o = new LL1.Opts();
        o.sync = new HashSet<>(Lang.SYNC); o.describe = Lang::describeTok; o.expected = Lang::friendlyExpected; o.recover = options.recover;
        o.dropAt = new HashSet<>(List.of("StmtList", "Program")); o.quietEnd = new HashSet<>(List.of(";", "free", "clash"));
        LL1.Result pr = LL1.parse(res.model, lexr.tokens, o); res.parse = pr; tick.accept("parser");
        List<Problem> syn = dropCascade(source, lexr, pr.errors);
        for (Problem e : syn) res.problems.add(e.copyWithPhase("syntax"));
        res.phases.put("lexer", lexr.errors.isEmpty() ? "ok" : "error");
        res.phases.put("parser", syn.isEmpty() ? "ok" : "error");
        res.problems.sort(Comparator.<Problem>comparingInt(p -> p.line).thenComparingInt(p -> p.col));
        if (!res.problems.isEmpty()) { res.failedAt = lexr.errors.isEmpty() ? "syntax" : "lexical"; res.ok = false; return res; }
        res.ast = Ast.build(pr.root); res.astTree = Ast.toTree(res.ast); tick.accept("ast");
        Semantic.Result sem = Semantic.analyze(res.ast); res.sem = sem; tick.accept("semantic");
        res.warnings = sem.warnings; res.problems.addAll(sem.errors);
        res.phases.put("semantic", sem.errors.isEmpty() ? "ok" : "error");
        if (!sem.errors.isEmpty()) { res.failedAt = "semantic"; res.ok = false; return res; }
        res.tac = Tac.generate(res.ast, sem); res.phases.put("tac", "ok"); tick.accept("tac");
        res.opt = Optimizer.optimize(res.tac, options.opt); res.phases.put("opt", "ok"); tick.accept("optimizer");
        res.stack = StackCode.generate(res.opt.code); res.phases.put("codegen", "ok"); tick.accept("codegen");
        if (run) {
            res.run = VM.runStack(res.stack, 0, options.winStart, options.winEnd); tick.accept("run");
            res.phases.put("run", res.run.error != null ? "error" : "ok");
            if (res.run.error != null) res.problems.add(new Problem("runtime", res.run.errorLine, 1, 1, res.run.error));
        }
        res.ok = res.problems.isEmpty();
        return res;
    }
}
