import type { CompileResult, Example, Knobs, Meta, TestsResult } from './types';

async function get<T>(path: string): Promise<T> {
  const r = await fetch(path, { cache: 'no-store' });
  if (!r.ok) throw new Error(`${path}: HTTP ${r.status}`);
  return r.json();
}
async function post<T>(path: string, body: string, signal?: AbortSignal): Promise<T> {
  const r = await fetch(path, { method: 'POST', body, signal, headers: { 'Content-Type': 'text/plain; charset=utf-8' } });
  if (!r.ok && r.status !== 500) throw new Error(`${path}: HTTP ${r.status}`);
  return r.json();
}

/** the backend answers a too-large program or an internal error with a short object; fill in everything the views read */
function normalize(r: Partial<CompileResult>): CompileResult {
  return {
    ok: false, failedAt: null, phases: {}, timings: {}, problems: [], warnings: [], tokens: [], comments: [],
    parse: { accepted: false, steps: [], stepsTotal: 0, stepsTruncated: false, nodes: 0, root: null },
    ast: null, sem: null, tac: null, opt: null, stack: null, run: null, vm: null,
    analyzer: { codeLines: 0, commentLines: 0, tokens: 0, names: 0, parserSteps: 0, maxStack: 0, treeNodes: 0, treeDepth: 0 },
    ...r,
  } as CompileResult;
}

export const api = {
  ping: () => get<{ ok: boolean }>('api/ping'),
  meta: () => get<Meta>('api/meta'),
  examples: () => get<{ examples: Example[] }>('api/examples'),
  tests: () => get<TestsResult>('api/tests'),
  compile: (src: string, k: Knobs, signal?: AbortSignal) => {
    const q = new URLSearchParams({
      recover: k.recover ? '1' : '0', fold: k.fold ? '1' : '0', propagate: k.propagate ? '1' : '0', dead: k.dead ? '1' : '0', duplicate: k.duplicate ? '1' : '0',
      ws: String(k.ws), we: String(k.we),
    });
    return post<Partial<CompileResult>>('api/compile?' + q.toString(), src, signal).then(normalize);
  },
  grammar: (op: 'analyze' | 'leftrec' | 'factor' | 'ambiguity' | 'parse', text: string, start: string, extra: Record<string, string> = {}) => {
    const q = new URLSearchParams({ start, ...extra });
    return post<any>(`api/grammar/${op}?` + q.toString(), text);
  },
};
