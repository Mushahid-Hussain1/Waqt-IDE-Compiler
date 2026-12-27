package waqt.ui;

import waqt.WaqtCompiler;

/** What a view may ask of the application. */
public interface Session {
    String source();
    WaqtCompiler.Result result();            // result of the last compile (never null after start-up)
    String fileName();
    void gotoLine(int line, int col);        // move the editor cursor (and select that spot)
    void setSource(String code, String name);// replace the program in the editor and compile it
    void compileNow();
    void showView(String id);
    void toast(String message);
    int traceStep();                         // step of the parser trace the user is looking at (-1 = none)
    void setTraceStep(int i);
    boolean isDark();
}
