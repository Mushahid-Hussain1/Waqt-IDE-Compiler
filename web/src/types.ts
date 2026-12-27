// Shapes of the JSON that the Java backend (waqt.web.Api) returns.
export interface Tok {
  i: number; kind: string; lexeme: string; cat: string; line: number; col: number; start: number; end: number;
  time?: { h: number; m: number; ap: string | null; minutes: number | null; bad: string | null };
  day?: { idx: number; name: string };
  str?: string;
}
export interface Problem { phase: string; line: number; col: number; len: number; start: number; msg: string; expected: string[] | null }
export interface Warning { phase: string; line: number; msg: string }
export interface Act { t: 'expand' | 'match' | 'error' | 'skip' | 'accept'; tok?: number; prod?: number; count?: number; msg?: string }
export interface Step { n: number; pos: number; stack: string[]; la: string; act: Act }
export interface PNode {
  id: number; sym: string; term?: boolean; eps?: boolean; end?: boolean; err?: boolean; prod?: number; step?: number; tok?: number; skipped?: number[]; ch?: PNode[];
}
export interface TNode { label: string; sub: string; ch?: TNode[] }
export interface Slot {
  id: string; subject: string; day: number; dayName: string; start: number; end: number; room: string; teacher: string; written: string;
  duplicateOf: string | null; line: number; startTok: number; endTok: number;
}
export interface SubjectRow { name: string; classes: number; minutes: number; line: number; days: string[]; rooms: string[]; teachers: string[] }
export interface Clash { a: string; b: string; sameRoom: boolean; sameTeacher: boolean }
export interface Instr { k: string; text: string; line: number }
export interface StackIns { op: string; arg: string; text: string; line: number }
export interface OptLog { kind: 'fold' | 'propagate' | 'dead' | 'duplicate'; text: string; line: number }
export interface OutRow { kind: 'free' | 'clash'; text: string; line: number }
export interface TRow { subject: string; day: number; dayName: string; start: number; end: number; room: string; teacher: string; text: string; line: number }
export interface VmStep {
  pc: number; op: string; arg: string; line: number; stack: string[]; depth: number;
  store?: { name: string; value: unknown }; slot?: { text: string; added: boolean }; out?: { kind: string; text: string }[];
}
export interface Analyzer {
  codeLines: number; commentLines: number; tokens: number; names: number; parserSteps: number; maxStack: number; treeNodes: number; treeDepth: number; astCounts?: Record<string, number>;
}
export interface CompileResult {
  ok: boolean; failedAt: string | null; phases: Record<string, string>; timings: Record<string, number>;
  problems: Problem[]; warnings: Warning[];
  limit?: string; internalError?: string;
  tokens: Tok[]; comments: number[][];
  parse: { accepted: boolean; steps: Step[]; stepsTotal: number; stepsTruncated: boolean; nodes: number; root: PNode | null };
  ast: TNode | null;
  sem: { slots: Slot[]; subjects: SubjectRow[]; clashes: Clash[]; clashTotal: number } | null;
  tac: Instr[] | null;
  opt: { code: Instr[]; log: OptLog[]; before: number; after: number } | null;
  stack: StackIns[] | null;
  run: { output: OutRow[]; steps: number; vars: Record<string, unknown>; timetable: TRow[]; error: string | null; errorLine: number } | null;
  vm: { steps: VmStep[]; truncated: boolean; total: number } | null;
  analyzer: Analyzer;
}
export interface Prod { id: number; lhs: string; rhs: string[]; text: string; family: string; line: number; director: string[] | null; nullable: boolean }
export interface GrammarModel {
  empty: boolean; errors: { line: number; msg: string }[];
  prods: Prod[]; nts: string[]; terms: string[]; termsAll: string[]; start: string; nullable: string[];
  first: Record<string, string[]>; follow: Record<string, string[]>; table: Record<string, Record<string, number[]>>;
  conflicts: { nt: string; term: string; prods: number[] }[]; leftRec: { nt: string; cycle: string[]; immediate: boolean }[];
  prefixIssues: { nt: string; symbol: string; prods: number[] }[]; isLL1: boolean; cells: number;
}
export interface Meta {
  name: string; version: string; keywords: string[]; dayNames: string[]; days: { word: string; idx: number; name: string }[];
  sdd: { prod: number; rule: string }[]; sddNote: string; semRules: { id: string; text: string }[];
  winStart: number; winEnd: number; grammarText: string; draftText: string; grammar: GrammarModel; phases: string[];
}
export interface Example { id: string; group: string; title: string; desc: string; code: string; err: string; tags: string[]; out: string[]; slots: number }
export interface TestRow { name: string; group: string; status: string; detail: string; src: string; ms: number }
export interface TestsResult { checks: { name: string; status: string; detail: string }[]; checksPass: number; rows: TestRow[]; pass: number; total: number; ms: number }

export interface Knobs {
  recover: boolean; fold: boolean; propagate: boolean; dead: boolean; duplicate: boolean; ws: number; we: number;
}
export const DEFAULT_KNOBS: Knobs = { recover: true, fold: true, propagate: true, dead: true, duplicate: true, ws: 480, we: 1080 };

/** the line / range that is highlighted in every view (cross-phase linking) */
export interface Focus { line: number; start?: number; end?: number; from: string }
