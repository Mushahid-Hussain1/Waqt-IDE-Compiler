import { forwardRef, useEffect, useImperativeHandle, useRef } from 'react';
import { monaco, LANG, live, notifyHints, setupMonaco } from '../monaco/setup';
import type { CompileResult, Focus } from '../types';

export interface EditorHandle {
  reveal(start: number, end: number): void;
  revealLine(line: number): void;
  focus(): void;
  getText(): string;
  getVersion(): number;
  insert(text: string): void;
  trigger(action: string): void;
  tokenize(text: string): { line: number; tokens: { offset: number; type: string }[] }[];
}

interface Props {
  fileId: string; initial: string; theme: 'light' | 'dark' | 'projector'; fontSize: number; hints: boolean; minimap: boolean; wordWrap: boolean;
  result: CompileResult | null; resultVersion: number; focus: Focus | null;
  onText(id: string, text: string, version: number, reason: 'edit' | 'open'): void;
  clearMarksOnEdit?: boolean;   // Auto-run off: the squiggles of the last run no longer describe the text, so remove them when it changes
  onCursor(line: number, col: number, selLen: number): void;
  onFocusLine(line: number): void;
  onReady?(): void;
}

const models = new Map<string, monaco.editor.ITextModel>();
function modelFor(id: string, text: string) {
  let m = models.get(id);
  if (!m || m.isDisposed()) { m = monaco.editor.createModel(text, LANG, monaco.Uri.parse('inmemory://waqt/' + id)); models.set(id, m); }
  return m;
}
export function disposeModel(id: string) { const m = models.get(id); if (m) { m.dispose(); models.delete(id); } }
export function modelText(id: string) { return models.get(id)?.getValue(); }
export function setModelText(id: string, text: string) {
  const m = models.get(id); if (!m) return;
  m.pushEditOperations([], [{ range: m.getFullModelRange(), text }], () => null);
}

export const CodeEditor = forwardRef<EditorHandle, Props>(function CodeEditor(p, ref) {
  const host = useRef<HTMLDivElement>(null);
  const ed = useRef<monaco.editor.IStandaloneCodeEditor | null>(null);
  const cb = useRef(p); cb.current = p;
  const focusDeco = useRef<monaco.editor.IEditorDecorationsCollection | null>(null);
  const gutterDeco = useRef<monaco.editor.IEditorDecorationsCollection | null>(null);

  useImperativeHandle(ref, () => ({
    reveal(start, end) {
      const e = ed.current; const m = e?.getModel(); if (!e || !m) return;
      const a = m.getPositionAt(start), b = m.getPositionAt(Math.max(start, end));
      const r = new monaco.Range(a.lineNumber, a.column, b.lineNumber, b.column);
      e.setSelection(r); e.revealRangeInCenterIfOutsideViewport(r, monaco.editor.ScrollType.Smooth); e.focus();
    },
    revealLine(line) { const e = ed.current; if (!e) return; e.revealLineInCenterIfOutsideViewport(line, monaco.editor.ScrollType.Smooth); e.setPosition({ lineNumber: line, column: 1 }); e.focus(); },
    focus() { ed.current?.focus(); },
    getText() { return ed.current?.getModel()?.getValue() ?? ''; },
    getVersion() { return ed.current?.getModel()?.getVersionId() ?? 0; },
    insert(text) { const e = ed.current; if (!e) return; const s = e.getSelection(); if (s) e.executeEdits('insert', [{ range: s, text, forceMoveMarkers: true }]); e.focus(); },
    trigger(action) { ed.current?.trigger('app', action, null); ed.current?.focus(); },
    tokenize(text) { return monaco.editor.tokenize(text, LANG).map((toks, i) => ({ line: i + 1, tokens: toks.map(t => ({ offset: t.offset, type: t.type })) })); },
  }));

  // create the editor once
  useEffect(() => {
    setupMonaco();
    const e = monaco.editor.create(host.current!, {
      model: modelFor(p.fileId, p.initial), theme: 'waqt-' + p.theme, automaticLayout: true,
      fontFamily: "'JetBrains Mono', Consolas, 'Cascadia Code', monospace", fontSize: p.fontSize, fontLigatures: false, lineHeight: Math.round(p.fontSize * 1.65),
      minimap: { enabled: p.minimap, renderCharacters: false, maxColumn: 80 }, scrollBeyondLastLine: false, smoothScrolling: true, cursorBlinking: 'smooth', cursorSmoothCaretAnimation: 'on',
      renderLineHighlight: 'all', glyphMargin: true, lineNumbersMinChars: 3, padding: { top: 14, bottom: 14 }, folding: false, wordWrap: p.wordWrap ? 'on' : 'off',
      // the compiler is the thing being demonstrated: type exactly what you see, nothing is inserted behind your back
      autoClosingBrackets: 'never', autoClosingQuotes: 'never', autoSurround: 'never', autoIndent: 'none', formatOnType: false, formatOnPaste: false,
      quickSuggestions: false, suggestOnTriggerCharacters: false, acceptSuggestionOnEnter: 'off', acceptSuggestionOnCommitCharacter: false, wordBasedSuggestions: 'off', tabCompletion: 'on', snippetSuggestions: 'top',
      detectIndentation: false, insertSpaces: true, tabSize: 2, renderWhitespace: 'selection', unicodeHighlight: { ambiguousCharacters: false, invisibleCharacters: false, nonBasicASCII: false },
      inlayHints: { enabled: 'on' }, hover: { delay: 250 }, bracketPairColorization: { enabled: false }, guides: { indentation: false }, occurrencesHighlight: 'off', selectionHighlight: false,
      overviewRulerBorder: false, hideCursorInOverviewRuler: true, scrollbar: { verticalScrollbarSize: 11, horizontalScrollbarSize: 11, useShadows: false }, contextmenu: true, mouseWheelZoom: true,
      ariaLabel: 'Waqt source code', accessibilitySupport: 'off',
    });
    ed.current = e;
    focusDeco.current = e.createDecorationsCollection();
    gutterDeco.current = e.createDecorationsCollection();
    const sub1 = e.onDidChangeModelContent(() => { const m = e.getModel(); if (m && cb.current.clearMarksOnEdit) { monaco.editor.setModelMarkers(m, 'waqt', []); gutterDeco.current?.set([]); } if (m) cb.current.onText(cb.current.fileId, m.getValue(), m.getVersionId(), 'edit'); });
    const sub2 = e.onDidChangeCursorPosition(ev => { const sel = e.getSelection(); const m = e.getModel(); cb.current.onCursor(ev.position.lineNumber, ev.position.column, sel && m ? m.getValueInRange(sel).length : 0); cb.current.onFocusLine(ev.position.lineNumber); });
    const sub3 = e.onDidChangeCursorSelection(() => { const sel = e.getSelection(); const m = e.getModel(); const pos = e.getPosition(); if (pos) cb.current.onCursor(pos.lineNumber, pos.column, sel && m ? m.getValueInRange(sel).length : 0); });
    // first compile
    const m0 = e.getModel(); if (m0) cb.current.onText(cb.current.fileId, m0.getValue(), m0.getVersionId(), 'open');
    cb.current.onReady?.();
    return () => { sub1.dispose(); sub2.dispose(); sub3.dispose(); e.dispose(); };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  // switch file
  useEffect(() => {
    const e = ed.current; if (!e) return;
    const m = modelFor(p.fileId, p.initial);
    if (e.getModel() !== m) { e.setModel(m); cb.current.onText(p.fileId, m.getValue(), m.getVersionId(), 'open'); }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [p.fileId]);

  useEffect(() => { monaco.editor.setTheme('waqt-' + p.theme); }, [p.theme]);
  useEffect(() => { ed.current?.updateOptions({ fontSize: p.fontSize, lineHeight: Math.round(p.fontSize * 1.65) }); }, [p.fontSize]);
  useEffect(() => { ed.current?.updateOptions({ minimap: { enabled: p.minimap, renderCharacters: false, maxColumn: 80 } }); }, [p.minimap]);
  useEffect(() => { ed.current?.updateOptions({ wordWrap: p.wordWrap ? 'on' : 'off' }); }, [p.wordWrap]);
  useEffect(() => { live.hints = p.hints; notifyHints(); }, [p.hints]);

  // new compile result: markers (squiggles), gutter marks, hover/hints data
  useEffect(() => {
    const e = ed.current, m = e?.getModel(); if (!e || !m) return;
    live.result = p.result; live.version = p.resultVersion;
    notifyHints();
    const r = p.result;
    if (!r || p.resultVersion !== m.getVersionId()) { return; }
    const markers: monaco.editor.IMarkerData[] = [];
    const lines = new Map<number, 'err' | 'warn'>();
    const lineMax = m.getLineCount();
    for (const pr of r.problems) {
      const line = Math.min(Math.max(1, pr.line), lineMax);
      const off = Math.min(m.getOffsetAt({ lineNumber: line, column: Math.max(1, pr.col) }), m.getValueLength());
      const a = m.getPositionAt(off), b = m.getPositionAt(Math.min(m.getValueLength(), off + Math.max(1, pr.len)));
      markers.push({ severity: monaco.MarkerSeverity.Error, message: `${pr.phase} error: ${pr.msg}`, startLineNumber: a.lineNumber, startColumn: a.column, endLineNumber: b.lineNumber, endColumn: Math.max(b.column, a.column + (b.lineNumber === a.lineNumber ? 1 : 0)), source: 'waqt ' + pr.phase });
      lines.set(line, 'err');
    }
    for (const w of r.warnings) {
      const line = Math.min(Math.max(1, w.line), lineMax);
      const text = m.getLineContent(line); const first = Math.max(1, text.search(/\S/) + 1); const ci = text.indexOf('//');
      const endCol = Math.max(first + 1, (ci >= 0 ? ci : text.length) + 1);
      markers.push({ severity: monaco.MarkerSeverity.Warning, message: w.msg, startLineNumber: line, startColumn: first, endLineNumber: line, endColumn: endCol, source: 'waqt semantic' });
      if (!lines.has(line)) lines.set(line, 'warn');
    }
    monaco.editor.setModelMarkers(m, 'waqt', markers);
    gutterDeco.current?.set([...lines.entries()].map(([line, k]) => ({
      range: new monaco.Range(line, 1, line, 1),
      options: { glyphMarginClassName: k === 'err' ? 'gl-err' : 'gl-warn', glyphMarginHoverMessage: { value: k === 'err' ? 'error on this line' : 'warning on this line' }, overviewRuler: { color: k === 'err' ? '#dc2626' : '#d97706', position: monaco.editor.OverviewRulerLane.Right } },
    })));
  }, [p.result, p.resultVersion]);

  // cross-phase focus: the selected line / token range lights up in the editor
  useEffect(() => {
    const e = ed.current, m = e?.getModel(); if (!e || !m || !focusDeco.current) return;
    const f = p.focus;
    if (!f) { focusDeco.current.set([]); return; }
    const line = Math.min(Math.max(1, f.line), m.getLineCount());
    const decos: monaco.editor.IModelDeltaDecoration[] = [{ range: new monaco.Range(line, 1, line, 1), options: { isWholeLine: true, className: 'focus-line' } }];
    if (f.start !== undefined && f.end !== undefined && f.end > f.start) {
      const a = m.getPositionAt(f.start), b = m.getPositionAt(f.end);
      decos.push({ range: new monaco.Range(a.lineNumber, a.column, b.lineNumber, b.column), options: { inlineClassName: 'focus-range' } });
    }
    focusDeco.current.set(decos);
  }, [p.focus]);

  return <div className="editor-host" ref={host} data-testid="monaco" />;
});
