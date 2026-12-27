import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { api } from './api';
import { AppCtx, type AppState, type InspectorTab } from './ctx';
import { CodeEditor, disposeModel, modelText, type EditorHandle } from './components/CodeEditor';
import { Split } from './components/Split';
import { ActivityBar, CommandPalette, StatusBar, TitleBar, Toasts, type Command, type MenuItem } from './components/chrome';
import { BottomTabs, OutputList, PipelineBar, ProblemsList } from './components/Panels';
import { ExplorerPanel, LanguagePanel, SettingsPanel, type FileItem } from './components/Sidebar';
import { Icon } from './icons';
import { Boundary } from './components/Boundary';
import { DEFAULT_KNOBS, type CompileResult, type Example, type Focus, type Knobs, type Meta } from './types';
import { clsx, download, hhmm, phaseStatus } from './util';
import { TokensView } from './views/TokensView';
import { ParserView } from './views/ParserView';
import { TreeView } from './views/TreeView';
import { SemanticView } from './views/SemanticView';
import { CodeView } from './views/CodeView';
import { RunView } from './views/RunView';
import { TimetableView } from './views/TimetableView';
import { AnalyzerView, GrammarView, SddView } from './views/GrammarView';
import { LabView } from './views/LabView';
import { TestsView } from './views/TestsView';

const DEFAULT_PROGRAM = `// Waqt: describe a timetable, then ask questions about it.
// A class needs a subject, a day and a time. room and by are optional, in any order.

Math Mon 9-10:30 room A1 by Ali;
Physics Mon 10-11 room B2 by "Dr Sara";   // overlaps Math: a clash
"Data Structures" Tue 14:00 to 15:30 by Hina room Lab3;
Urdu Wed 9am-10am;

free Mon;      // which hours are free on Monday?
clash;         // which classes overlap?
`;

type Theme = 'light' | 'dark' | 'projector';
const store = {
  /** reads a saved value; anything that is missing, corrupt or of the wrong shape gives the default (a bad value must never blank the page) */
  get<T>(k: string, d: T, ok?: (v: unknown) => boolean): T { try { const raw = localStorage.getItem('waqt.' + k); if (raw === null) return d; const v = JSON.parse(raw); return ok && !ok(v) ? d : v as T; } catch { return d; } },
  set(k: string, v: unknown) { try { localStorage.setItem('waqt.' + k, JSON.stringify(v)); } catch { /* storage may be unavailable */ } },
};
let nextId = 1;
const newId = () => 'f' + Date.now().toString(36) + (nextId++);

const TABS: { id: InspectorTab; label: string; icon: string; phase?: string }[] = [
  { id: 'tokens', label: 'Tokens', icon: 'tokens', phase: 'lexer' }, { id: 'parser', label: 'Parser', icon: 'list', phase: 'parser' }, { id: 'tree', label: 'Tree', icon: 'tree', phase: 'ast' },
  { id: 'semantic', label: 'Semantic', icon: 'check', phase: 'semantic' }, { id: 'code', label: 'Code', icon: 'code', phase: 'codegen' }, { id: 'run', label: 'VM', icon: 'cpu', phase: 'run' },
  { id: 'timetable', label: 'Timetable', icon: 'cal' },
  { id: 'grammar', label: 'Grammar', icon: 'book' }, { id: 'sdd', label: 'SDD', icon: 'sigma' }, { id: 'lab', label: 'Lab', icon: 'flask' }, { id: 'analyzer', label: 'Analyzer', icon: 'gauge' }, { id: 'tests', label: 'Tests', icon: 'bug' },
];

export function App() {
  // ---------- persisted preferences ----------
  const [theme, setTheme] = useState<Theme>(() => store.get<Theme>('theme', 'light', v => v === 'light' || v === 'dark' || v === 'projector'));
  const [fontSize, setFontSize] = useState(() => store.get('font', 15, v => typeof v === 'number' && v >= 11 && v <= 26));
  const [minimap, setMinimap] = useState(() => store.get('minimap', false, v => typeof v === 'boolean'));
  const [wrap, setWrap] = useState(() => store.get('wrap', false, v => typeof v === 'boolean'));
  const [hints, setHints] = useState(() => store.get('hints', true, v => typeof v === 'boolean'));
  const [autoRun, setAutoRun] = useState(() => store.get('autoRun', false, v => typeof v === 'boolean'));        // off: nothing compiles until Run is pressed
  const autoRef = useRef(autoRun); autoRef.current = autoRun;
  const [phaseBar, setPhaseBar] = useState(() => store.get('phaseBar', false, v => typeof v === 'boolean'));     // the 8-phase strip is hidden until asked for (Alt+P)
  const [knobs, setKnobs] = useState<Knobs>(() => {
    const saved = store.get<Record<string, unknown>>('knobs', {}, v => typeof v === 'object' && v !== null && !Array.isArray(v)); const k: Record<string, unknown> = { ...DEFAULT_KNOBS };
    for (const key of Object.keys(DEFAULT_KNOBS)) if (typeof saved[key] === typeof (DEFAULT_KNOBS as unknown as Record<string, unknown>)[key]) k[key] = saved[key];
    return k as unknown as Knobs;
  });
  const [demo, setDemo] = useState(false);
  const [editorOnly, setEditorOnly] = useState(false);   // hide the inspector, give the whole width to the editor
  const toggleEditorOnly = useCallback(() => setEditorOnly(v => !v), []);
  useEffect(() => { document.documentElement.dataset.theme = theme; store.set('theme', theme); }, [theme]);
  useEffect(() => store.set('font', fontSize), [fontSize]);
  useEffect(() => store.set('minimap', minimap), [minimap]);
  useEffect(() => store.set('wrap', wrap), [wrap]);
  useEffect(() => store.set('hints', hints), [hints]);
  useEffect(() => store.set('autoRun', autoRun), [autoRun]);
  useEffect(() => store.set('phaseBar', phaseBar), [phaseBar]);
  useEffect(() => store.set('knobs', knobs), [knobs]);

  // ---------- files ----------
  const initialFiles = useMemo<FileItem[]>(() => {
    const saved = store.get<FileItem[] | null>('files', null, v => Array.isArray(v) && v.every(f => f && typeof f.id === 'string' && typeof f.name === 'string' && typeof f.text === 'string'));
    return saved && saved.length ? saved : [{ id: newId(), name: 'timetable.waqt', text: DEFAULT_PROGRAM }];
  }, []);
  const [files, setFiles] = useState<FileItem[]>(initialFiles);
  const [activeId, setActiveId] = useState(() => { const a = store.get<string>('active', '', v => typeof v === 'string'); return initialFiles.some(f => f.id === a) ? a : initialFiles[0].id; });
  const filesRef = useRef(files); filesRef.current = files;
  const active = files.find(f => f.id === activeId) ?? files[0];
  useEffect(() => store.set('active', activeId), [activeId]);

  // ---------- compile state ----------
  const [meta, setMeta] = useState<Meta | null>(null);
  const [examples, setExamples] = useState<Example[]>([]);
  const [result, setResult] = useState<CompileResult | null>(null);
  const [resultVersion, setResultVersion] = useState(-1);
  const [resultKey, setResultKey] = useState('');          // which file + editor version the shown result belongs to
  const [editKey, setEditKey] = useState('');              // the file + editor version that is on screen now
  const [compiledKnobs, setCompiledKnobs] = useState(''); // the switches the shown result was compiled with
  const [compiling, setCompiling] = useState(true);
  const [offline, setOffline] = useState(false);
  const [pstep, setPstep] = useState(0); const [vstep, setVstep] = useState(0);
  const [focus, setFocus] = useState<Focus | null>(null); const focusRef = useRef<Focus | null>(null); focusRef.current = focus;
  const [tab, setTab] = useState<InspectorTab>('tokens');
  useEffect(() => { setEditorOnly(false); }, [tab]);   // choosing any inspector view (palette, Alt+n, tests...) brings the inspector back
  const [treeAst, setTreeAst] = useState(false);
  const [animKey, setAnimKey] = useState(0);
  const [cursor, setCursor] = useState({ line: 1, col: 1, sel: 0 });
  const editor = useRef<EditorHandle>(null);

  const seq = useRef(0); const abort = useRef<AbortController | null>(null); const timer = useRef<number>(0);
  const knobsRef = useRef(knobs); knobsRef.current = knobs;
  const doCompile = useCallback(async (text: string, version: number, fid: string) => {
    const my = ++seq.current; abort.current?.abort(); const ac = new AbortController(); abort.current = ac; setCompiling(true);
    let timedOut = false; const watchdog = window.setTimeout(() => { timedOut = true; ac.abort(); }, 30000);   // the Java side gives up after 20 s; never wait forever
    try {
      const r = await api.compile(text, knobsRef.current, ac.signal);
      if (my !== seq.current) return;
      setResult(r); setResultVersion(version); setResultKey(fid + ':' + version); setCompiledKnobs(JSON.stringify(knobsRef.current)); setOffline(false);
      setPstep(r.parse?.steps.length ?? 0); setVstep(r.vm?.steps.length ?? 0);
      setAnimKey(k => k + 1);
    } catch (e) {
      if (timedOut && my === seq.current) { toast('The compile did not answer in time. Press Run to try again.'); return; }
      if (my !== seq.current || (e as Error).name === 'AbortError') return;
      setOffline(true);
    } finally { window.clearTimeout(watchdog); if (my === seq.current) setCompiling(false); }
  }, []);
  const schedule = useCallback((text: string, version: number, fid: string, delay = 220) => {
    window.clearTimeout(timer.current); timer.current = window.setTimeout(() => doCompile(text, version, fid), delay);
  }, [doCompile]);
  const activeIdRef = useRef(activeId); activeIdRef.current = activeId;
  const runNow = useCallback(() => { window.clearTimeout(timer.current); doCompile(editor.current?.getText() ?? active.text, editor.current?.getVersion() ?? 0, activeIdRef.current); }, [doCompile, active.text]);

  // typing compiles only when Auto-run is on; opening a file / example / new file always compiles once so its views are filled in
  const onText = useCallback((id: string, text: string, version: number, reason: 'edit' | 'open') => {
    setFiles(fs => fs.map(f => f.id === id ? { ...f, text } : f));
    setEditKey(id + ':' + version);
    if (reason === 'open') schedule(text, version, id, 0);
    else if (autoRef.current) schedule(text, version, id);
  }, [schedule]);
  useEffect(() => { const t = window.setTimeout(() => store.set('files', files), 400); return () => window.clearTimeout(t); }, [files]);
  const filesNow = useRef(files); filesNow.current = files;
  useEffect(() => { const flush = () => store.set('files', filesNow.current); window.addEventListener('pagehide', flush); return () => window.removeEventListener('pagehide', flush); }, []);
  // recompile when a switch changes
  const firstKnobs = useRef(true);
  useEffect(() => { if (firstKnobs.current) { firstKnobs.current = false; return; } if (autoRef.current) runNow(); /* eslint-disable-next-line */ }, [knobs]);
  const resultRef = useRef(result); resultRef.current = result;
  const toggleAutoRun = useCallback(() => {
    const next = !autoRef.current; setAutoRun(next);
    if (next) { runNow(); toast('Auto-run is on: the views update as you type'); } else toast('Auto-run is off: press Run (Ctrl+Enter) to compile');
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [runNow]);
  const togglePhaseBar = useCallback(() => setPhaseBar(v => !v), []);

  // ---------- backend metadata ----------
  const loadMeta = useCallback(() => {
    api.meta().then(m => { setMeta(m); setOffline(false); }).catch(() => setOffline(true));
    api.examples().then(r => setExamples(r.examples)).catch(() => { /* explorer shows the error */ });
  }, []);
  useEffect(() => { loadMeta(); }, [loadMeta]);
  useEffect(() => {
    const id = setInterval(() => { api.ping().then(() => { if (offline) { setOffline(false); if (!meta) loadMeta(); if (autoRef.current || !resultRef.current) runNow(); } }).catch(() => setOffline(true)); }, 4000);
    return () => clearInterval(id);
  }, [offline, meta, loadMeta, runNow]);

  // ---------- toasts ----------
  const [toasts, setToasts] = useState<{ id: number; msg: string }[]>([]);
  const toast = useCallback((msg: string) => { const id = Date.now() + Math.random(); setToasts(t => [...t, { id, msg }]); setTimeout(() => setToasts(t => t.filter(x => x.id !== id)), 2600); }, []);

  // ---------- layout ----------
  const [side, setSide] = useState<'explorer' | 'language' | 'settings' | null>(() => store.get<'explorer' | 'language' | 'settings' | null>('side', window.innerWidth < 1280 ? null : 'explorer', v => v === null || v === 'explorer' || v === 'language' || v === 'settings'));
  useEffect(() => store.set('side', side), [side]);
  const [bottomOpen, setBottomOpen] = useState(true); const [bottomTab, setBottomTab] = useState<'problems' | 'output'>('problems');
  const [rMain, setRMain] = useState(() => store.get('rMain', 0.4, v => typeof v === 'number' && v >= 0.1 && v <= 0.9)); const [rBottom, setRBottom] = useState(() => store.get('rBottom', 0.72, v => typeof v === 'number' && v >= 0.1 && v <= 0.95));
  useEffect(() => store.set('rMain', rMain), [rMain]); useEffect(() => store.set('rBottom', rBottom), [rBottom]);
  const [palette, setPalette] = useState(false); const [help, setHelp] = useState(false);

  // ---------- file operations ----------
  const openText = useCallback((name: string, text: string, id?: string) => {
    const ex = id ? filesRef.current.find(f => f.id === id) : undefined;
    if (ex) { setActiveId(ex.id); return; }
    const f: FileItem = { id: id ?? newId(), name, text }; setFiles(fs => [...fs, f]); setActiveId(f.id); setFocus(null);
  }, []);
  const closeFile = useCallback((id: string) => {
    const fs = filesRef.current; if (fs.length <= 1) return; const i = fs.findIndex(f => f.id === id);
    disposeModel(id); setFiles(fs.filter(f => f.id !== id)); if (id === activeId) setActiveId(fs[Math.max(0, i - 1 === -1 ? 1 : i - 1)].id === id ? fs[1].id : fs[Math.max(0, i - 1)].id);
  }, [activeId]);
  const newFile = useCallback(() => { let n = 1; const names = new Set(filesRef.current.map(f => f.name)); while (names.has(`untitled-${n}.waqt`)) n++; openText(`untitled-${n}.waqt`, '// new Waqt program\n'); }, [openText]);
  const openExample = useCallback((e: Example) => { openText(e.title + '.waqt', e.code, 'ex-' + e.id); setTimeout(() => editor.current?.focus(), 50); }, [openText]);
  const fileInput = useRef<HTMLInputElement>(null);
  const fileTabs = useRef<HTMLDivElement>(null);
  useEffect(() => {   // the active file tab must never be scrolled out of sight
    const box = fileTabs.current; const el = box?.querySelector<HTMLElement>('[aria-selected=true]'); if (!box || !el) return;
    const endW = box.querySelector<HTMLElement>('.tabs-end')?.offsetWidth ?? 0;
    if (el.offsetLeft < box.scrollLeft) box.scrollLeft = el.offsetLeft; else if (el.offsetLeft + el.offsetWidth > box.scrollLeft + box.clientWidth - endW) box.scrollLeft = el.offsetLeft + el.offsetWidth - box.clientWidth + endW;
  }, [activeId, files.length]);
  const onPickFile = async (ev: React.ChangeEvent<HTMLInputElement>) => {
    const f = ev.target.files?.[0]; ev.target.value = ''; if (!f) return;
    if (f.size > 1_000_000) { toast('That file is larger than 1 MB.'); return; }
    openText(f.name, await f.text()); toast(`Opened ${f.name}`);
  };
  const saveFile = () => { download(active.name.endsWith('.waqt') ? active.name : active.name + '.waqt', editor.current?.getText() ?? modelText(active.id) ?? active.text); toast('Saved ' + active.name); };
  const exportJson = () => { if (!result) return; download(active.name.replace(/\.waqt$/, '') + '.compile.json', JSON.stringify(result, null, 2), 'application/json'); toast('Exported the compile result as JSON'); };

  // ---------- cross-phase linking ----------
  const gotoLine = useCallback((line: number, from: string, start?: number, end?: number) => {
    setFocus({ line, start, end, from });
    if (start !== undefined && end !== undefined && end >= start) editor.current?.reveal(start, end); else editor.current?.revealLine(line);
  }, []);
  const gotoRange = useCallback((start: number, end: number, line: number, from: string) => gotoLine(line, from, start, end), [gotoLine]);
  const onFocusLine = useCallback((line: number) => { const f = focusRef.current; if (f && f.line === line && f.from !== 'editor') return; setFocus({ line, from: 'editor' }); }, []);

  // ---------- commands ----------
  const setTabAndShow = useCallback((t: InspectorTab) => setTab(t), []);
  const cycleTheme = () => setTheme(t => t === 'light' ? 'dark' : t === 'dark' ? 'projector' : 'light');
  const edTrigger = (a: string) => editor.current?.trigger(a);
  const insert = useCallback((t: string) => editor.current?.insert(t), []);
  const menus: { label: string; items: MenuItem[] }[] = [
    { label: 'File', items: [{ label: 'New file', run: newFile }, { label: 'Open file…', run: () => fileInput.current?.click() }, { label: 'Save as .waqt', kbd: 'Ctrl+S', run: saveFile }, { label: 'Export compile result (JSON)', run: exportJson, disabled: !result }, '-',
      { label: 'Close this file', run: () => closeFile(activeId), disabled: files.length < 2 }] },
    { label: 'Edit', items: [{ label: 'Undo', kbd: 'Ctrl+Z', run: () => edTrigger('undo') }, { label: 'Redo', kbd: 'Ctrl+Y', run: () => edTrigger('redo') }, '-', { label: 'Find', kbd: 'Ctrl+F', run: () => edTrigger('actions.find') }, { label: 'Replace', kbd: 'Ctrl+H', run: () => edTrigger('editor.action.startFindReplace') }, { label: 'Go to line…', kbd: 'Ctrl+G', run: () => edTrigger('editor.action.gotoLine') }, '-', { label: 'Select all', kbd: 'Ctrl+A', run: () => edTrigger('editor.action.selectAll') }] },
    { label: 'View', items: [{ label: 'Explorer and examples', kbd: 'Ctrl+Shift+E', run: () => setSide('explorer') }, { label: 'Language reference', run: () => setSide('language') }, { label: 'Settings', run: () => setSide('settings') }, { label: 'Hide / show side panel', kbd: 'Ctrl+B', run: () => setSide(s => s ? null : 'explorer') }, { label: 'Hide / show Problems panel', kbd: 'Ctrl+J', run: () => setBottomOpen(o => !o) }, '-',
      { label: 'Editor only (hide the inspector)', kbd: 'Alt+E', run: toggleEditorOnly, checked: editorOnly },
      { label: 'Phase bar (the 8 compiler phases)', kbd: 'Alt+P', run: togglePhaseBar, checked: phaseBar },
      { label: 'Presentation mode', kbd: 'Alt+D', run: () => setDemo(d => !d), checked: demo }, { label: 'Minimap', run: () => setMinimap(m => !m), checked: minimap }, { label: 'Word wrap', run: () => setWrap(w => !w), checked: wrap }, { label: 'Inline time hints', run: () => setHints(h => !h), checked: hints }, '-',
      { label: 'Light theme', run: () => setTheme('light'), checked: theme === 'light' }, { label: 'Dark theme', run: () => setTheme('dark'), checked: theme === 'dark' }, { label: 'Projector theme', run: () => setTheme('projector'), checked: theme === 'projector' }, '-',
      { label: 'Bigger text', kbd: 'Ctrl+=', run: () => setFontSize(s => Math.min(26, s + 1)) }, { label: 'Smaller text', kbd: 'Ctrl+-', run: () => setFontSize(s => Math.max(11, s - 1)) }] },
    { label: 'Run', items: [{ label: 'Compile and run', kbd: 'Ctrl+Enter', run: runNow }, { label: 'Auto-run while typing', run: toggleAutoRun, checked: autoRun }, { label: 'Reset compiler switches', run: () => { setKnobs(DEFAULT_KNOBS); toast('Compiler switches reset'); } }, '-', { label: 'Run the built-in tests', run: () => setTab('tests') }] },
    { label: 'Help', items: [{ label: 'About and shortcuts', kbd: 'F1', run: () => setHelp(true) }, { label: 'Language reference', run: () => setSide('language') }] },
  ];
  const commands: Command[] = useMemo(() => {
    const c: Command[] = [];
    menus.forEach(m => m.items.forEach(it => { if (it !== '-' && it.run && !it.disabled) c.push({ id: m.label + it.label, group: m.label, title: it.label, kbd: it.kbd, run: it.run }); }));
    TABS.forEach((t, i) => c.push({ id: 'tab' + t.id, group: 'Go to', title: `${t.label} view`, kbd: i < 9 ? `Alt+${i + 1}` : undefined, run: () => setTab(t.id) }));
    examples.forEach(e => c.push({ id: 'ex' + e.id, group: 'Example', title: `${e.title}${e.err ? ` (${e.err} error)` : ''}`, hint: e.desc, run: () => openExample(e) }));
    return c; // eslint-disable-next-line
  }, [examples, result, files.length, activeId, demo, editorOnly, toggleEditorOnly, minimap, wrap, hints, theme, openExample, newFile]);

  useEffect(() => {
    const h = (e: KeyboardEvent) => {
      const mod = e.ctrlKey || e.metaKey; const k = e.key.toLowerCase(); const alt = e.altKey && !e.ctrlKey && !e.metaKey;   // Ctrl+Alt is AltGr on many keyboards: never a shortcut
      const stop = () => { e.preventDefault(); e.stopPropagation(); };
      if (mod && e.key === 'Enter') { stop(); runNow(); }
      else if ((mod && e.shiftKey && k === 'p') || e.key === 'F1') { stop(); setPalette(true); }
      else if (mod && !e.shiftKey && k === 'b') { stop(); setSide(s => s ? null : 'explorer'); }
      else if (mod && !e.shiftKey && k === 'j') { stop(); setBottomOpen(o => !o); }
      else if (mod && e.shiftKey && k === 'e') { stop(); setSide('explorer'); }
      else if (mod && !e.shiftKey && k === 's') { stop(); saveFile(); }
      else if (alt && k === 'd') { stop(); setDemo(d => !d); }
      else if (alt && k === 'e') { stop(); setEditorOnly(v => !v); }
      else if (alt && k === 'p') { stop(); setPhaseBar(v => !v); }
      else if (alt && /^[1-9]$/.test(e.key)) { stop(); const t = TABS[+e.key - 1]; if (t) { setTab(t.id); setEditorOnly(false); } }
      else if (mod && (e.key === '=' || e.key === '+')) { stop(); setFontSize(s => Math.min(26, s + 1)); }
      else if (mod && e.key === '-') { stop(); setFontSize(s => Math.max(11, s - 1)); }
    };
    window.addEventListener('keydown', h, true); return () => window.removeEventListener('keydown', h, true);
  });

  // small read-only hook used by the automated browser tests (tools/qa); it changes nothing in the app
  useEffect(() => {
    (window as unknown as Record<string, unknown>).__waqt = {
      text: () => editor.current?.getText(), version: () => editor.current?.getVersion(), tokenize: (t: string) => editor.current?.tokenize(t),
      setText: (t: string) => { const e = editor.current; if (e) { e.focus(); e.trigger('editor.action.selectAll'); e.insert(t); } },
    };
  });

  // ---------- context ----------
  const ctx: AppState = {
    result, resultVersion, meta, knobs, focus, pstep, setPstep, vstep, setVstep, setFocus, gotoLine, gotoRange, editor: editor as React.RefObject<EditorHandle>, setTab: setTabAndShow, tab, openText: (n, t) => openText(n, t), toast,
    grammarOverride: null, treeAst, setTreeAst, theme,
  };
  const showStale = (!autoRun || offline) && !!result && (editKey !== resultKey || JSON.stringify(knobs) !== compiledKnobs);
  const dimResults = showStale && ['tokens', 'parser', 'tree', 'semantic', 'code', 'run', 'timetable', 'analyzer'].includes(tab);
  const st = phaseStatus(result);
  const tabDot = (t: typeof TABS[number]) => t.phase ? st[t.phase] : undefined;
  const view = ({ tokens: <TokensView />, parser: <ParserView />, tree: <TreeView />, semantic: <SemanticView />, code: <CodeView />, run: <RunView />, timetable: <TimetableView />, grammar: <GrammarView />, sdd: <SddView />, lab: <LabView />, analyzer: <AnalyzerView />, tests: <TestsView /> } as Record<InspectorTab, JSX.Element>)[tab];
  const bad = (result?.problems.length ?? 0) > 0;
  const opts = [knobs.fold, knobs.propagate, knobs.dead, knobs.duplicate].filter(Boolean).length;
  const knobsText = `recovery ${knobs.recover ? 'on' : 'off'} · optimizer ${opts}/4 · free ${hhmm(knobs.ws)}–${hhmm(knobs.we)}`;
  const showSide = side && !demo;
  const edFont = demo ? fontSize + 4 : fontSize;
  const actItems = [{ id: 'explorer', icon: 'files', title: 'Explorer and examples' }, { id: 'language', icon: 'book', title: 'Language reference' }, { id: 'settings', icon: 'sliders', title: 'Settings and compiler switches' }];

  return (
    <AppCtx.Provider value={ctx}>
      <div className={clsx('app', demo && 'demo')}>
        <TitleBar menus={menus} onPalette={() => setPalette(true)} theme={theme} onTheme={cycleTheme} demo={demo} onDemo={() => setDemo(d => !d)} onRun={runNow} compiling={compiling} autoRun={autoRun} onAutoRun={toggleAutoRun} stale={showStale} />
        <div className="body">
          {!demo && <ActivityBar active={side} onPick={id => setSide(s => s === id ? null : id as typeof side)} items={actItems} />}
          {showSide && (
            <aside className="sidebar" style={{ width: 280 }} aria-label="Side panel">
              {side === 'explorer' && <ExplorerPanel files={files} activeId={activeId} onSelect={setActiveId} onClose={closeFile} onNew={newFile} onRename={(id, n) => setFiles(fs => fs.map(f => f.id === id ? { ...f, name: n } : f))} onOpenExample={openExample} onOpenFile={() => fileInput.current?.click()} />}
              {side === 'language' && <LanguagePanel meta={meta} onInsert={insert} />}
              {side === 'settings' && <SettingsPanel knobs={knobs} setKnobs={setKnobs} theme={theme} setTheme={setTheme} fontSize={fontSize} setFontSize={setFontSize} minimap={minimap} setMinimap={setMinimap} wrap={wrap} setWrap={setWrap} hints={hints} setHints={setHints} />}
            </aside>
          )}
          <main className="main" style={{ flexDirection: 'column', position: 'relative' }}>
            {phaseBar && <PipelineBar stale={showStale} result={result} onPick={k => { setTab(k as InspectorTab); setEditorOnly(false); }} animKey={animKey} active={tab} />}
            {offline && <div className="banner bad" style={{ position: 'absolute', zIndex: 50, left: 0, right: 0, top: 0 }} role="alert">The Java backend is not reachable. Start it with <b className="mono">run.bat</b> (Windows) or <b className="mono">./run.sh</b>. This page reconnects by itself.</div>}
            <Split dir="h" ratio={rMain} onRatio={r => { setRMain(r); }} defaultRatio={0.4} min={320} collapsedSecond={editorOnly}
              first={
                <div className="bottom" style={{ flex: 1, minHeight: 0 }}>
                  <div className="tabs" role="tablist" aria-label="Open files" ref={fileTabs}>
                    {files.map(f => (
                      <button key={f.id} role="tab" aria-selected={f.id === activeId} className={clsx('tab', f.id === activeId && 'active')} onClick={() => setActiveId(f.id)} data-testid="file-tab">
                        <Icon n="file" size={13} /><span className="tabname">{f.name}</span>
                        {files.length > 1 && <span className="x" role="button" aria-label={`Close ${f.name}`} onClick={e => { e.stopPropagation(); closeFile(f.id); }}><Icon n="x" size={11} /></span>}
                      </button>
                    ))}
                    <div className="tabs-end">
                      <button className="tab" onClick={newFile} aria-label="New file" title="New file"><Icon n="plus" size={14} /></button>
                      <button className="tab" onClick={toggleEditorOnly} aria-pressed={editorOnly} data-testid="editor-only" title="Alt+E">
                        <Icon n="layout" size={13} />{editorOnly ? 'Show inspector' : 'Editor only'}
                      </button>
                    </div>
                  </div>
                  <Split dir="v" ratio={rBottom} onRatio={setRBottom} defaultRatio={0.72} min={90} collapsedSecond={!bottomOpen}
                    first={<CodeEditor ref={editor} clearMarksOnEdit={!autoRun} fileId={active.id} initial={active.text} theme={theme} fontSize={edFont} hints={hints} minimap={minimap} wordWrap={wrap}
                      result={result} resultVersion={resultVersion} focus={focus} onText={onText} onCursor={(line, col, sel) => setCursor({ line, col, sel })} onFocusLine={onFocusLine} />}
                    second={
                      <div className={clsx('bottom', 'problems', showStale && 'stale')}>
                        <BottomTabs tab={bottomTab} setTab={setBottomTab} result={result} onClose={() => setBottomOpen(false)} />
                        {bottomTab === 'problems' ? <ProblemsList result={result} src={editor.current?.getText() ?? active.text} focus={focus} onGoto={(l, s, e) => gotoLine(l, 'problems', s, e)} /> : <OutputList result={result} knobs={knobs} focus={focus} onGoto={l => gotoLine(l, 'output')} />}
                      </div>} />
                </div>
              }
              second={
                <div className={clsx('bottom', 'inspector', dimResults && 'stale')} style={{ flex: 1, minHeight: 0 }} data-stale={String(dimResults)}>
                  <div className="tabs" role="tablist" aria-label="Inspector views">
                    {TABS.map((t, i) => (
                      <span key={t.id} style={{ display: 'contents' }}>
                        {i === 7 && <div className="tabs-sep" />}
                        <button role="tab" aria-selected={tab === t.id} className={clsx('tab', tab === t.id && 'active', i >= 7 && tab !== t.id && 'icononly')} onClick={() => setTab(t.id)} data-testid={'tab-' + t.id} title={t.label + (i < 9 ? ` (Alt+${i + 1})` : '')}
                          ref={el => { if (el && tab === t.id) { const box = el.parentElement?.parentElement; if (box) { const b = box.getBoundingClientRect(), r = el.getBoundingClientRect(); if (r.right > b.right) box.scrollLeft += r.right - b.right + 8; if (r.left < b.left) box.scrollLeft -= b.left - r.left + 8; } } }}>
                          {tabDot(t) ? <span className={clsx('dot', tabDot(t))} /> : <Icon n={t.icon} size={13} />}{(i < 7 || tab === t.id) && t.label}
                        </button>
                      </span>
                    ))}
                  </div>
                  <Boundary name={tab} resetKey={tab + ':' + resultVersion}>{view}</Boundary>
                </div>
              } />
          </main>
        </div>
        <StatusBar stale={showStale} result={result} compiling={compiling} offline={offline} line={cursor.line} col={cursor.col} sel={cursor.sel} knobsText={knobsText} fileName={active.name} onProblems={() => { setBottomOpen(true); setBottomTab('problems'); }} theme={theme} />
        {palette && <CommandPalette commands={commands} onClose={() => { setPalette(false); editor.current?.focus(); }} />}
        {help && <HelpDialog onClose={() => setHelp(false)} meta={meta} />}
        <Toasts items={toasts} />
        <input ref={fileInput} type="file" accept=".waqt,.txt,text/plain" style={{ display: 'none' }} onChange={onPickFile} aria-hidden="true" tabIndex={-1} />
        <span data-testid="app-ready" data-ok={String(!!result?.ok)} data-bad={String(bad)} data-version={resultVersion} style={{ display: 'none' }} />
      </div>
    </AppCtx.Provider>
  );
}

function HelpDialog({ onClose, meta }: { onClose(): void; meta: Meta | null }) {
  useEffect(() => { const k = (e: KeyboardEvent) => { if (e.key === 'Escape') onClose(); }; window.addEventListener('keydown', k); return () => window.removeEventListener('keydown', k); }, [onClose]);
  const rows: [string, string][] = [['Ctrl+Enter', 'Compile and run now'], ['Ctrl+Shift+P  or  F1', 'Command palette: commands, views and examples'], ['Alt+1 … Alt+9', 'Switch inspector view'], ['Alt+E', 'Editor only: hide or show the inspector'], ['Alt+P', 'Show or hide the phase bar'], ['Ctrl+Enter', 'Run (Auto-run is off by default)'], ['Alt+D', 'Presentation mode'], ['Ctrl+B', 'Hide or show the side panel'], ['Ctrl+J', 'Hide or show the Problems panel'],
    ['Ctrl+Space', 'Suggestions in the editor'], ['Ctrl + / −', 'Bigger or smaller text'], ['← → Space', 'In Parser, Tree and VM: step back, forward, play or pause']];
  return (
    <div className="scrim" onMouseDown={onClose}>
      <div className="palette" style={{ padding: 22, width: 'min(640px, 94vw)' }} onMouseDown={e => e.stopPropagation()} role="dialog" aria-label="About Waqt">
        <h2 className="v-title" style={{ fontSize: 18 }}>Waqt IDE <span className="muted" style={{ fontWeight: 500, fontSize: 12 }}>{meta?.version}</span></h2>
        <p className="v-lead">A Java compiler for a small timetable language, with a browser IDE that makes each compilation stage visible. When you run a program, its source is sent to this instance's Java compiler; the hosted demo processes it on its server.</p>
        <div className="tablebox"><table className="t"><tbody>{rows.map(([a, b]) => <tr key={a}><td style={{ width: 190 }}><span className="kbd">{a}</span></td><td>{b}</td></tr>)}</tbody></table></div>
        <div style={{ textAlign: 'right', marginTop: 14 }}><button className="btn primary" onClick={onClose}>Close</button></div>
      </div>
    </div>
  );
}
