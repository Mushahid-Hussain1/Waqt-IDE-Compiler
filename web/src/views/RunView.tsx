import { useMemo } from 'react';
import { useApp } from '../ctx';
import { clsx } from '../util';
import { Empty, Lead, Player, Stat, scrollWithin } from './common';

export function RunView() {
  const { result, vstep, setVstep, gotoLine } = useApp();
  const steps = result?.vm?.steps ?? []; const total = steps.length;
  const k = Math.min(vstep, total);
  const cur = k > 0 ? steps[k - 1] : null;
  const state = useMemo(() => {
    const vars: Record<string, unknown> = {}; const slots: { text: string; added: boolean }[] = []; const out: { kind: string; text: string }[] = [];
    for (let i = 0; i < k; i++) { const s = steps[i]; if (s.store) vars[s.store.name] = s.store.value; if (s.slot) slots.push(s.slot); if (s.out) out.push(...s.out); }
    return { vars, slots, out };
  }, [steps, k]);
  if (!result || result.limit || result.internalError) return <div className="view"><Empty title="The VM has not run">Type a program in the editor.</Empty></div>;
  if (!result.vm || !result.stack) return <div className="view"><Empty title="The VM did not run">Programs with errors are never executed. Fix the Problems first.</Empty></div>;
  const code = result.stack;
  return (
    <div className="view flush" data-testid="view-run">
      <Player step={vstep} total={total} set={setVstep} label="Instr" testid="vplayer" />
      <div style={{ flex: 1, overflow: 'auto', padding: '14px 16px 24px' }}>
        <Lead title="Virtual machine: running the stack code">The VM executes one instruction at a time. Values are pushed on the operand stack, <span className="mono">STORE</span> keeps a temporary, <span className="mono">SLOT</span> adds a class to the timetable, and <span className="mono">FREE</span> / <span className="mono">CLASH</span> print the answers.</Lead>
        <div className="cards"><Stat v={result.run?.steps ?? 0} l="instructions executed" /><Stat v={result.run?.output.length ?? 0} l="output lines" /><Stat v={result.run?.timetable.length ?? 0} l="rows in timetable" />{result.run?.error && <Stat v="stopped" l={result.run.error} tone="err" />}</div>
        {result.vm.truncated && <div className="card warn" style={{ marginTop: 8 }}>Long run: the player shows the first {total} of {result.vm.total} instructions. The output below is complete.</div>}
        <div className="two" style={{ marginTop: 12 }}>
          <div>
            <div className="grouph" style={{ marginTop: 0 }}>Program</div>
            <div className="ilist" style={{ maxHeight: 360, overflow: 'auto' }} data-testid="vm-code">
              {code.map((x, i) => (
                <div key={i} className={clsx('irow', cur && cur.pc === i && 'cur')} onClick={() => gotoLine(x.line, 'run')} ref={el => { if (el && cur && cur.pc === i) scrollWithin(el.parentElement, el); }}>
                  <span className="n">{i}</span><span className={clsx('op op-' + x.op)}>{x.text}</span><span className="ln">line {x.line}</span>
                </div>
              ))}
            </div>
          </div>
          <div>
            <div className="grid2" style={{ gridTemplateColumns: '150px 1fr' }}>
              <div>
                <div className="grouph" style={{ marginTop: 0 }}>Operand stack · top first</div>
                <div className="stackcol" data-testid="vm-stack">
                  {(!cur || cur.stack.length === 0) && <span className="muted">{cur ? '(empty)' : 'Press Play or →'}</span>}
                  {cur?.stack.map((s, i) => <div key={i} className={clsx('sym', i === 0 && 'top')} style={{ whiteSpace: 'nowrap', overflow: 'hidden', textOverflow: 'ellipsis' }} title={s}>{s}</div>)}
                  {cur && cur.depth > 14 && <span className="muted">depth {cur.depth}</span>}
                </div>
              </div>
              <div>
                <div className="grouph" style={{ marginTop: 0 }}>Instruction just executed</div>
                {cur ? <div className="act expand" data-testid="vm-cur"><span className={clsx('mono op op-' + cur.op)}>{cur.op}{cur.arg ? ' ' + cur.arg : ''}</span>
                  {cur.store && <div style={{ marginTop: 4 }}>stored <b className="mono">{cur.store.name}</b> = <b className="mono">{String(cur.store.value)}</b></div>}
                  {cur.slot && <div style={{ marginTop: 4 }}>{cur.slot.added ? 'added to the timetable' : <span className="chip warn">duplicate: not added again</span>}<div className="mono muted" style={{ marginTop: 2 }}>{cur.slot.text}</div></div>}
                  {cur.out?.map((o, i) => <div key={i} className="mono" style={{ marginTop: 4, color: o.kind === 'free' ? 'var(--ok)' : 'var(--err)' }}>→ {o.text}</div>)}
                </div> : <div className="act muted">Not started.</div>}
                <div className="grouph">Variables</div>
                <div className="card mono" style={{ fontSize: 12, minHeight: 40 }} data-testid="vm-vars">{Object.keys(state.vars).length === 0 ? <span className="muted">none yet</span> : Object.entries(state.vars).slice(-24).map(([n, v]) => <div key={n}><span style={{ color: 'var(--warn)' }}>{n}</span> = {String(v)}</div>)}</div>
              </div>
            </div>
            <div className="grouph">Timetable built so far ({state.slots.filter(s => s.added).length})</div>
            <div className="card mono" style={{ fontSize: 12, maxHeight: 120, overflow: 'auto', minHeight: 40 }}>{state.slots.length === 0 ? <span className="muted">empty</span> : state.slots.map((s, i) => <div key={i} style={{ opacity: s.added ? 1 : .45, textDecoration: s.added ? 'none' : 'line-through' }}>{s.text}</div>)}</div>
          </div>
        </div>
        <div className="grouph">Output {k < total ? '(so far)' : ''}</div>
        <div className="card mono" style={{ fontSize: 12.5 }} data-testid="vm-out">{(k >= total ? (result.run?.output ?? []) : state.out).length === 0 ? <span className="muted">nothing printed</span> : (k >= total ? (result.run?.output ?? []) : state.out).map((o, i) => <div key={i} style={{ color: o.kind === 'free' ? 'var(--ok)' : 'var(--err)' }}>{o.text}</div>)}</div>
      </div>
    </div>
  );
}
