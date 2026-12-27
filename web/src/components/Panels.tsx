import { clsx, hhmm, ms, PHASE_KEYS, PHASE_LABEL, phaseStatus, phaseTime } from '../util';
import { Icon } from '../icons';
import type { CompileResult, Focus, Knobs } from '../types';

export function PipelineBar({ result, onPick, animKey, active, stale }: { result: CompileResult | null; onPick(k: string): void; animKey: number; active: string; stale?: boolean }) {
  const st = phaseStatus(result);
  const owner: Record<string, string> = { lexer: 'tokens', parser: 'parser', ast: 'tree', semantic: 'semantic', tac: 'code', optimizer: 'code', codegen: 'code', run: 'run' };
  return (
    <div className={clsx('pipeline', stale && 'stale')} role="list" aria-label="Compiler pipeline" data-stale={String(!!stale)}>
      {PHASE_KEYS.map((k, i) => (
        <div key={k + animKey} style={{ display: 'flex', alignItems: 'stretch', flex: '1 1 0', minWidth: 0 }} role="listitem">
          {i > 0 && <div className={clsx('parrow', st[PHASE_KEYS[i - 1]] === 'ok' && st[k] === 'ok' && 'ok')} />}
          <button className={clsx('pchip', st[k], animKey > 0 && 'anim', owner[k] === active && 'on')} style={animKey > 0 ? { animationDelay: `${i * 70}ms` } : undefined} onClick={() => onPick(owner[k])}
            title={`${PHASE_LABEL[k]}: ${st[k] === 'ok' ? 'finished' : st[k] === 'error' ? 'found an error' : st[k] === 'skipped' ? 'not run (an earlier phase failed)' : 'waiting'}`} data-phase={k} data-status={st[k]}>
            <span className="ptop"><span className="tick">{st[k] === 'ok' ? '✓' : st[k] === 'error' ? '✕' : '·'}</span>{PHASE_LABEL[k]}</span>
            <span className="pms">{st[k] === 'skipped' ? 'not run' : st[k] === 'idle' ? '—' : ms(phaseTime(result, k))}</span>
          </button>
        </div>
      ))}
    </div>
  );
}

function srcPreview(src: string, line: number, col: number, len: number) {
  const lines = src.replace(/\r\n?/g, '\n').split('\n'); const t = lines[line - 1] ?? '';
  if (t.length === 0) return <span className="src">(empty line)</span>;
  const a = Math.max(0, col - 1), b = Math.min(t.length, a + Math.max(1, len));
  const from = Math.max(0, a - 40);
  return <div className="src">{from > 0 ? '…' : ''}{t.slice(from, a)}<b>{t.slice(a, Math.max(b, a + 1)) || ' '}</b>{t.slice(b, b + 50)}</div>;
}

export function ProblemsList({ result, src, focus, onGoto }: { result: CompileResult | null; src: string; focus: Focus | null; onGoto(line: number, start?: number, end?: number): void }) {
  if (!result) return <div className="empty"><b>Waiting for the compiler</b>Type something in the editor.</div>;
  if (result.limit) return <div className="plist"><div className="card warn">{result.limit}</div></div>;
  if (result.internalError) return <div className="plist"><div className="card err"><b>Internal error</b><div className="mono">{result.internalError}</div></div></div>;
  const n = result.problems.length + result.warnings.length;
  if (n === 0) return <div className="empty"><b>No problems</b>{result.ok ? 'All 8 phases ran without a single error or warning.' : ''}</div>;
  return (
    <div className="plist" role="list">
      {result.problems.map((p, i) => (
        <div key={'p' + i} role="listitem" className={clsx('pcard', 'p-' + p.phase, focus?.line === p.line && 'hl')} onClick={() => onGoto(p.line, p.start, p.start + Math.max(1, p.len))}>
          <div style={{ display: 'flex', gap: 8, alignItems: 'center' }}><span className={clsx('chip', p.phase)}>{p.phase} error</span><span className="mono muted">line {p.line}, column {p.col}</span></div>
          <div className="msg">{p.msg}</div>
          {srcPreview(src, p.line, p.col, p.len)}
        </div>
      ))}
      {result.warnings.map((w, i) => (
        <div key={'w' + i} role="listitem" className={clsx('pcard', 'warning', focus?.line === w.line && 'hl')} onClick={() => onGoto(w.line)}>
          <div style={{ display: 'flex', gap: 8, alignItems: 'center' }}><span className="chip warn">warning</span><span className="mono muted">line {w.line}</span></div>
          <div className="msg">{w.msg}</div>
        </div>
      ))}
    </div>
  );
}

function FreeBar({ text, ws, we }: { text: string; ws: number; we: number }) {
  const m = /^free (\w+): (.*)$/.exec(text);
  if (!m) return null;
  const gaps: [number, number][] = []; const re = /(\d\d):(\d\d)-(\d\d):(\d\d)/g; let g;
  while ((g = re.exec(m[2]))) gaps.push([+g[1] * 60 + +g[2], +g[3] * 60 + +g[4]]);
  const span = we - ws;
  return (
    <div>
      <div className="freebar" aria-hidden="true">{gaps.map((x, i) => <i key={i} style={{ left: `${Math.max(0, (x[0] - ws) / span) * 100}%`, width: `${Math.max(0, (Math.min(x[1], we) - Math.max(x[0], ws)) / span) * 100}%` }} />)}</div>
      <div className="freeaxis"><span>{hhmm(ws)}</span><span>{hhmm(Math.round((ws + we) / 2))}</span><span>{hhmm(we)}</span></div>
    </div>
  );
}

export function OutputList({ result, knobs, focus, onGoto }: { result: CompileResult | null; knobs: Knobs; focus: Focus | null; onGoto(line: number): void }) {
  if (!result?.run) return <div className="empty"><b>No output yet</b>{result && !result.ok ? 'The program has an error, so the virtual machine did not run. Fix the problems first.' : 'Write a program with free Mon; or clash; to see answers here.'}</div>;
  const out = result.run.output;
  return (
    <div className="plist">
      {out.length === 0 && <div className="empty"><b>The program ran, but it prints nothing</b>Add <span className="mono">free Mon;</span> or <span className="mono">clash;</span> to ask the timetable a question.</div>}
      {out.map((o, i) => (
        <div key={i} className={clsx('pcard', focus?.line === o.line && 'hl')} style={{ borderLeftColor: o.kind === 'free' ? 'var(--ok)' : 'var(--err)' }} onClick={() => onGoto(o.line)}>
          <div style={{ display: 'flex', gap: 8, alignItems: 'center' }}><span className={clsx('chip', o.kind === 'free' ? 'ok' : 'err')}>{o.kind}</span><span className="mono muted">line {o.line}</span></div>
          <div className="mono" style={{ margin: '5px 0 2px' }}>{o.text}</div>
          {o.kind === 'free' && <FreeBar text={o.text} ws={knobs.ws} we={knobs.we} />}
        </div>
      ))}
      {result.run.error && <div className="card err">{result.run.error}</div>}
    </div>
  );
}

export function BottomTabs({ tab, setTab, result, onClose }: { tab: 'problems' | 'output'; setTab(t: 'problems' | 'output'): void; result: CompileResult | null; onClose(): void }) {
  const e = result?.problems.length ?? 0, w = result?.warnings.length ?? 0, o = result?.run?.output.length ?? 0;
  return (
    <div className="tabs" role="tablist" aria-label="Panel">
      <button role="tab" aria-selected={tab === 'problems'} className={clsx('tab', tab === 'problems' && 'active')} onClick={() => setTab('problems')}>Problems {e > 0 && <span className="badge err">{e}</span>}{w > 0 && <span className="badge warn">{w}</span>}{e + w === 0 && result && <span className="badge ok">0</span>}</button>
      <button role="tab" aria-selected={tab === 'output'} className={clsx('tab', tab === 'output' && 'active')} onClick={() => setTab('output')}>Output {o > 0 && <span className="badge">{o}</span>}</button>
      <div style={{ flex: 1 }} />
      <button className="icon-btn" style={{ alignSelf: 'center', marginRight: 4 }} onClick={onClose} title="Hide the panel" aria-label="Hide the panel"><Icon n="chevD" size={15} /></button>
    </div>
  );
}
