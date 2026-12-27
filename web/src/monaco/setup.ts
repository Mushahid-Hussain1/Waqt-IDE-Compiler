import * as monaco from 'monaco-editor/esm/vs/editor/editor.api';
import 'monaco-editor/esm/vs/editor/edcore.main';
import EditorWorker from 'monaco-editor/esm/vs/editor/editor.worker?worker';
import type { CompileResult, Tok } from '../types';
import { hhmm } from '../util';

// Only the core editor worker is needed (Waqt has its own tiny language). Everything is bundled: no CDN, no internet.
(self as any).MonacoEnvironment = { getWorker: () => new EditorWorker() };

export { monaco };
export const LANG = 'waqt';

export const KEYWORDS = ['free', 'clash', 'room', 'by', 'to'];
export const DAY_WORDS = ['mon', 'monday', 'tue', 'tues', 'tuesday', 'wed', 'weds', 'wednesday', 'thu', 'thur', 'thurs', 'thursday', 'fri', 'friday', 'sat', 'saturday', 'sun', 'sunday'];

/** the last compile result: hover / inlay hints read from it, so they always show what the real Java lexer saw */
export const live: { result: CompileResult | null; version: number; hints: boolean } = { result: null, version: -1, hints: true };
const hintsChanged = new monaco.Emitter<void>();
export function notifyHints() { hintsChanged.fire(); }

let done = false;
export function setupMonaco() {
  if (done) return; done = true;
  monaco.languages.register({ id: LANG, extensions: ['.waqt'], aliases: ['Waqt'] });
  monaco.languages.setLanguageConfiguration(LANG, {
    comments: { lineComment: '//' },
    autoClosingPairs: [], surroundingPairs: [],
    wordPattern: /[A-Za-z_][A-Za-z0-9_]*|\d+/,
  });

  // A small Monarch tokenizer: it colours the text instantly while you type. The exact tokens (from the Java lexer) arrive a moment later
  // and drive hover, hints and errors. The browser test-suite checks that both agree.
  monaco.languages.setMonarchTokensProvider(LANG, {
    ignoreCase: true,
    keywords: KEYWORDS,
    days: DAY_WORDS,
    tokenizer: {
      root: [
        { include: '@trivia' },
        [/room(?![A-Za-z0-9_])/, { token: 'keyword', next: '@afterRoom' }],
        [/by(?![A-Za-z0-9_])/, { token: 'keyword', next: '@afterBy' }],
        { include: '@common' },
      ],
      afterRoom: [{ include: '@trivia' }, { include: '@roleRoom' }],
      afterBy: [{ include: '@trivia' }, { include: '@roleTeacher' }],
      roleRoom: [
        [/"[^"\n]*"/, { token: 'string.room', next: '@pop' }],
        [/[A-Za-z_][A-Za-z0-9_]*/, { cases: { '@keywords': { token: '@rematch', next: '@pop' }, '@days': { token: '@rematch', next: '@pop' }, '@default': { token: 'identifier.room', next: '@pop' } } }],
        [/./, { token: '@rematch', next: '@pop' }],
      ],
      roleTeacher: [
        [/"[^"\n]*"/, { token: 'string.teacher', next: '@pop' }],
        [/[A-Za-z_][A-Za-z0-9_]*/, { cases: { '@keywords': { token: '@rematch', next: '@pop' }, '@days': { token: '@rematch', next: '@pop' }, '@default': { token: 'identifier.teacher', next: '@pop' } } }],
        [/./, { token: '@rematch', next: '@pop' }],
      ],
      trivia: [
        [/[ \t\r\n ﻿​]+/, 'white'],
        [/\/\/\s*(?:todo|fixme)\b.*$/, 'comment.todo'],
        [/\/\/\s*(?:!|warn|warning|important|note)\b.*$/, 'comment.warn'],
        [/\/\/\s*(?:\?|question|why)\b.*$/, 'comment.question'],
        [/\/\/.*$/, 'comment'],
        [/\/\*/, { token: 'invalid', next: '@blockComment' }],
      ],
      blockComment: [[/\*\//, { token: 'invalid', next: '@pop' }], [/[^*]+/, 'invalid'], [/\*/, 'invalid']],
      common: [
        [/"[^"\n]*"/, 'string.subject'],
        [/"[^"\n]*/, 'invalid'],
        [/\d+:\d\d(?!\d)(?:am|pm)?(?![A-Za-z0-9_])/, 'number.time'],
        [/\d+(?:am|pm)?(?![A-Za-z0-9_:])/, 'number.time'],
        [/\d+(?::\d*)?[A-Za-z0-9_]*/, 'invalid'],
        [/[A-Za-z_][A-Za-z0-9_]*/, { cases: { '@keywords': 'keyword', '@days': 'type.day', '@default': 'identifier.subject' } }],
        [/[-–—]/, 'delimiter.sep'],
        [/;/, 'delimiter.end'],
        [/./, 'invalid'],
      ],
    },
  } as monaco.languages.IMonarchLanguage);

  /* ---- themes ---- */
  const base = (dark: boolean) => dark ? 'vs-dark' : 'vs';
  const rules = (c: Record<string, string>): monaco.editor.ITokenThemeRule[] => [
    { token: '', foreground: c.fg },
    { token: 'keyword', foreground: c.keyword, fontStyle: 'bold' },
    { token: 'type.day', foreground: c.day, fontStyle: 'bold' },
    { token: 'number.time', foreground: c.time },
    { token: 'identifier.subject', foreground: c.subject },
    { token: 'string.subject', foreground: c.subject },
    { token: 'identifier.room', foreground: c.room },
    { token: 'string.room', foreground: c.room },
    { token: 'identifier.teacher', foreground: c.teacher },
    { token: 'string.teacher', foreground: c.teacher },
    { token: 'delimiter.end', foreground: c.semi, fontStyle: 'bold' },
    { token: 'delimiter.sep', foreground: c.sep, fontStyle: 'bold' },
    { token: 'comment', foreground: c.comment, fontStyle: 'italic' },
    { token: 'comment.todo', foreground: c.todo, fontStyle: 'bold italic' },
    { token: 'comment.warn', foreground: c.warn, fontStyle: 'bold italic' },
    { token: 'comment.question', foreground: c.question, fontStyle: 'italic' },
    { token: 'invalid', foreground: c.invalid, fontStyle: 'underline' },
  ];
  monaco.editor.defineTheme('waqt-light', {
    base: base(false), inherit: true,
    rules: rules({ fg: '1f2937', keyword: '7c3aed', day: '0f766e', time: 'c2410c', subject: '1d4ed8', room: 'a16207', teacher: 'be185d', semi: '475569', sep: '94a3b8', comment: '6b7280', todo: 'd97706', warn: 'dc2626', question: '2563eb', invalid: 'dc2626' }),
    colors: {
      'editor.background': '#ffffff', 'editor.foreground': '#1f2937', 'editorLineNumber.foreground': '#a3acb9', 'editorLineNumber.activeForeground': '#0f766e',
      'editor.lineHighlightBackground': '#f1f5f9', 'editor.selectionBackground': '#99f6e4aa', 'editor.inactiveSelectionBackground': '#e2e8f0',
      'editorCursor.foreground': '#0f766e', 'editorIndentGuide.background1': '#e5e7eb', 'editorGutter.background': '#ffffff',
      'minimap.background': '#fafafa', 'editorOverviewRuler.border': '#00000000', 'scrollbarSlider.background': '#94a3b855', 'scrollbarSlider.hoverBackground': '#64748b77',
      'editorWidget.background': '#ffffff', 'editorWidget.border': '#d9dee5', 'editorHoverWidget.background': '#ffffff', 'editorHoverWidget.border': '#d9dee5',
      'editorError.foreground': '#dc2626', 'editorWarning.foreground': '#d97706', 'editorInlayHint.foreground': '#0f766e', 'editorInlayHint.background': '#ccfbf1',
    },
  });
  monaco.editor.defineTheme('waqt-dark', {
    base: base(true), inherit: true,
    rules: rules({ fg: 'e5e7eb', keyword: 'c4b5fd', day: '5eead4', time: 'fdba74', subject: '93c5fd', room: 'fcd34d', teacher: 'f9a8d4', semi: '94a3b8', sep: '64748b', comment: '7d8aa0', todo: 'fbbf24', warn: 'f87171', question: '60a5fa', invalid: 'f87171' }),
    colors: {
      'editor.background': '#0f1720', 'editor.foreground': '#e5e7eb', 'editorLineNumber.foreground': '#4b5a6e', 'editorLineNumber.activeForeground': '#5eead4',
      'editor.lineHighlightBackground': '#16212d', 'editor.selectionBackground': '#115e5977', 'editor.inactiveSelectionBackground': '#1e2a38',
      'editorCursor.foreground': '#5eead4', 'editorIndentGuide.background1': '#1e2a38', 'editorGutter.background': '#0f1720',
      'minimap.background': '#0c131b', 'editorOverviewRuler.border': '#00000000', 'scrollbarSlider.background': '#47556955', 'scrollbarSlider.hoverBackground': '#64748b77',
      'editorWidget.background': '#16212d', 'editorWidget.border': '#243447', 'editorHoverWidget.background': '#16212d', 'editorHoverWidget.border': '#243447',
      'editorError.foreground': '#f87171', 'editorWarning.foreground': '#fbbf24', 'editorInlayHint.foreground': '#5eead4', 'editorInlayHint.background': '#134e4a99',
    },
  });
  monaco.editor.defineTheme('waqt-projector', {
    base: base(false), inherit: true,
    rules: rules({ fg: '000000', keyword: '5b21b6', day: '0b5f58', time: '9a3412', subject: '1e40af', room: '854d0e', teacher: '9d174d', semi: '1e293b', sep: '334155', comment: '4b5563', todo: 'b45309', warn: 'b91c1c', question: '1d4ed8', invalid: 'b91c1c' }),
    colors: {
      'editor.background': '#ffffff', 'editor.foreground': '#000000', 'editorLineNumber.foreground': '#64748b', 'editorLineNumber.activeForeground': '#000000',
      'editor.lineHighlightBackground': '#eef2f7', 'editor.selectionBackground': '#5eead4aa', 'editorCursor.foreground': '#000000',
      'editorWidget.background': '#ffffff', 'editorWidget.border': '#94a3b8', 'editorInlayHint.foreground': '#0b5f58', 'editorInlayHint.background': '#99f6e4',
    },
  });

  /* ---- completion: only on Ctrl+Space (never steals Enter while typing) ---- */
  monaco.languages.registerCompletionItemProvider(LANG, {
    provideCompletionItems(model, position) {
      const w = model.getWordUntilPosition(position);
      const range = { startLineNumber: position.lineNumber, endLineNumber: position.lineNumber, startColumn: w.startColumn, endColumn: w.endColumn };
      const K = monaco.languages.CompletionItemKind;
      const items: monaco.languages.CompletionItem[] = [
        { label: 'class (template)', kind: K.Snippet, insertText: '${1:Math} ${2:Mon} ${3:9}-${4:10} room ${5:A1} by ${6:Ali};', insertTextRules: monaco.languages.CompletionItemInsertTextRule.InsertAsSnippet, detail: 'one class', range },
        { label: 'free (template)', kind: K.Snippet, insertText: 'free ${1:Mon};', insertTextRules: monaco.languages.CompletionItemInsertTextRule.InsertAsSnippet, detail: 'free hours of a day', range },
        { label: 'clash;', kind: K.Snippet, insertText: 'clash;', detail: 'list every overlapping pair', range },
        ...KEYWORDS.map(k => ({ label: k, kind: K.Keyword, insertText: k, detail: 'keyword', range })),
        ...['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun'].map(d => ({ label: d, kind: K.EnumMember, insertText: d, detail: 'day', range })),
      ];
      return { suggestions: items };
    },
  });

  /* ---- hover: from the real Java tokens ---- */
  const tokenAt = (model: monaco.editor.ITextModel, pos: monaco.Position): Tok | null => {
    const r = live.result; if (!r || live.version !== model.getVersionId()) return null;
    const off = model.getOffsetAt(pos);
    for (const t of r.tokens) if (t.kind !== '$' && off >= t.start && off <= t.end && (off < t.end || t.end === t.start)) return t;
    for (const t of r.tokens) if (t.kind !== '$' && off === t.end) return t;
    return null;
  };
  monaco.languages.registerHoverProvider(LANG, {
    provideHover(model, pos) {
      const t = tokenAt(model, pos); if (!t) return null;
      const lines: string[] = [];
      const r = live.result!;
      const prev = t.i > 0 ? r.tokens[t.i - 1] : undefined;
      if (t.kind === 'time' && t.time) {
        if (t.time.minutes !== null) lines.push(`**time** · \`${hhmm(t.time.minutes)}\` (${t.time.minutes} minutes after midnight)`, t.time.ap ? `read as ${t.time.h}${t.time.ap}` : `no am/pm → read as a 24-hour clock`);
        else lines.push(`**not a real time** · ${t.time.bad ?? ''}`);
      } else if (t.kind === 'day' && t.day) lines.push(`**day** · ${t.day.name} (index ${t.day.idx})`, `\`${t.lexeme}\` is one of the 18 accepted day spellings`);
      else if (['free', 'clash', 'room', 'by', 'to'].includes(t.kind)) {
        const d: Record<string, string> = { free: 'free <day>; prints the free hours of the day between the working-day window', clash: 'clash; lists every pair of classes that overlap (so far)', room: 'room <name> gives the room of the class', by: 'by <name> gives the teacher of the class', to: '`9 to 10` is the same as `9-10`' };
        lines.push(`**keyword** · \`${t.lexeme}\``, d[t.kind]);
      } else if (t.kind === 'id' || t.kind === 'str') {
        const role = prev?.kind === 'room' ? 'room name' : prev?.kind === 'by' ? 'teacher name' : 'subject name';
        lines.push(`**${role}** · \`${t.str ?? t.lexeme}\``, t.kind === 'str' ? 'quoted name (may contain spaces)' : 'plain name (letters, digits, underscore; not starting with a digit)');
      } else if (t.kind === '-') lines.push('**separator** · between the start and the end time');
      else if (t.kind === ';') lines.push('**end of statement**');
      if (!lines.length) return null;
      const s = model.getPositionAt(t.start), e = model.getPositionAt(t.end);
      return { range: new monaco.Range(s.lineNumber, s.column, e.lineNumber, e.column), contents: lines.map(value => ({ value })) };
    },
  });

  /* ---- inlay hints: the 24-hour value of every time, from the Java lexer ---- */
  monaco.languages.registerInlayHintsProvider(LANG, {
    onDidChangeInlayHints: hintsChanged.event,
    provideInlayHints(model) {
      const r = live.result;
      if (!live.hints || !r || live.version !== model.getVersionId()) return { hints: [], dispose() {} };
      const hints: monaco.languages.InlayHint[] = [];
      for (const t of r.tokens) {
        if (t.kind !== 'time' || !t.time || t.time.minutes === null) continue;
        const canon = hhmm(t.time.minutes);
        if (t.lexeme === canon) continue;
        const p = model.getPositionAt(t.end);
        hints.push({ position: { lineNumber: p.lineNumber, column: p.column }, label: `→ ${canon}`, kind: monaco.languages.InlayHintKind.Parameter, paddingLeft: true, tooltip: `${t.lexeme} means ${canon}` });
      }
      return { hints, dispose() {} };
    },
  });
}

export function defineTheme(name: 'light' | 'dark' | 'projector') {
  monaco.editor.setTheme('waqt-' + name);
}
