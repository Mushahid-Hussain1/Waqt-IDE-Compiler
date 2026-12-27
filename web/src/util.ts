import type { Tok } from './types';

export const hhmm = (m: number) => `${String(Math.floor(m / 60)).padStart(2, '0')}:${String(m % 60).padStart(2, '0')}`;
export const clsx = (...a: (string | false | null | undefined)[]) => a.filter(Boolean).join(' ');
export const ms = (v: number | undefined) => (v === undefined ? '' : v < 0.01 ? '<0.01 ms' : v < 10 ? `${v.toFixed(2)} ms` : `${v.toFixed(1)} ms`);

/** which role a name token plays: it follows `room`, follows `by`, or is the subject (mirrors  Attr → room Name | by Name | Name) */
export function nameRole(tokens: Tok[], i: number): 'subject' | 'room' | 'teacher' {
  const p = i > 0 ? tokens[i - 1] : undefined;
  if (p && p.kind === 'room') return 'room';
  if (p && p.kind === 'by') return 'teacher';
  return 'subject';
}

export function download(name: string, text: string, mime = 'text/plain') {
  const url = URL.createObjectURL(new Blob([text], { type: mime + ';charset=utf-8' }));
  const a = document.createElement('a'); a.href = url; a.download = name; document.body.appendChild(a); a.click();
  setTimeout(() => { URL.revokeObjectURL(url); a.remove(); }, 500);
}

export const PHASE_LABEL: Record<string, string> = {
  lexer: 'Lexer', parser: 'Parser', ast: 'AST', semantic: 'Semantic', tac: 'TAC', optimizer: 'Optimizer', codegen: 'Stack code', run: 'VM',
};
export const PHASE_KEYS = ['lexer', 'parser', 'ast', 'semantic', 'tac', 'optimizer', 'codegen', 'run'] as const;

/** status of every phase, derived from the compile result */
export function phaseStatus(r: import('./types').CompileResult | null): Record<string, 'ok' | 'error' | 'skipped' | 'idle'> {
  const out: Record<string, 'ok' | 'error' | 'skipped' | 'idle'> = {};
  for (const k of PHASE_KEYS) out[k] = 'idle';
  if (!r || r.limit || r.internalError) return out;
  const ph = r.phases;
  out.lexer = ph.lexer === 'ok' ? 'ok' : ph.lexer === 'error' ? 'error' : 'idle';
  out.parser = ph.parser === 'ok' ? 'ok' : ph.parser === 'error' ? 'error' : 'idle';
  out.ast = r.ast ? 'ok' : 'skipped';
  out.semantic = ph.semantic === 'ok' ? 'ok' : ph.semantic === 'error' ? 'error' : 'skipped';
  out.tac = ph.tac === 'ok' ? 'ok' : 'skipped';
  out.optimizer = ph.opt === 'ok' ? 'ok' : 'skipped';
  out.codegen = ph.codegen === 'ok' ? 'ok' : 'skipped';
  out.run = ph.run === 'ok' ? 'ok' : ph.run === 'error' ? 'error' : 'skipped';
  return out;
}
export function phaseTime(r: import('./types').CompileResult | null, k: string): number | undefined {
  if (!r) return undefined;
  const map: Record<string, string> = { lexer: 'lexer', parser: 'parser', ast: 'ast', semantic: 'semantic', tac: 'tac', optimizer: 'optimizer', codegen: 'codegen', run: 'run' };
  return r.timings[map[k]];
}
