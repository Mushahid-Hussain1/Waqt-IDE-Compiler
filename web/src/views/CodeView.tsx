import { useApp } from '../ctx';
import { clsx } from '../util';
import type { Instr, StackIns } from '../types';
import { Empty, Lead, Stat } from './common';

function IList({ items, view, limit = 400 }: { items: (Instr | StackIns)[]; view: string; limit?: number }) {
  const { focus, gotoLine } = useApp();
  return (
    <div className="ilist" data-testid={'ilist-' + view}>
      {items.slice(0, limit).map((x, i) => (
        <div key={i} className={clsx('irow', focus?.line === x.line && 'hl')} onClick={() => gotoLine(x.line, 'code')}>
          <span className="n">{i}</span>
          <span className={clsx('op' in x && 'op op-' + x.op)}>{x.text}</span>
          <span className="ln">line {x.line}</span>
        </div>
      ))}
      {items.length > limit && <div className="irow muted">… {items.length - limit} more instructions</div>}
      {items.length === 0 && <div className="irow muted">(empty)</div>}
    </div>
  );
}

export function CodeView() {
  const { result } = useApp();
  if (!result || result.limit || result.internalError) return <div className="view"><Empty title="No code yet">Type a program in the editor.</Empty></div>;
  if (!result.tac) return <div className="view"><Empty title="Code generation did not run">Code is only generated for a program without errors. Fix the Problems first.</Empty></div>;
  const o = result.opt;
  return (
    <div className="view" data-testid="view-code">
      <Lead title="Intermediate code → optimizer → stack code">The semantic phase hands over a validated AST. It is translated to three-address code (TAC), the optimizer improves it, and the last phase emits the stack-machine instructions that the VM executes.</Lead>
      <div className="cards">
        <Stat v={result.tac.length} l="TAC instructions" />{o && <><Stat v={o.after} l="after optimizing" tone="ok" /><Stat v={o.before - o.after} l="removed" /></>}
        <Stat v={result.stack?.length ?? 0} l="stack instructions" />
      </div>
      <div className="two" style={{ marginTop: 12 }}>
        <div><div className="grouph" style={{ marginTop: 0 }}>1 · Three-address code</div><IList items={result.tac} view="tac" /></div>
        <div><div className="grouph" style={{ marginTop: 0 }}>2 · After the optimizer</div>{o ? <IList items={o.code} view="opt" /> : <Empty title="Not run" />}</div>
      </div>
      <h3 className="v-title" style={{ marginTop: 18, fontSize: 14 }}>What the optimizer did ({o?.log.length ?? 0} changes)</h3>
      <div className="tablebox" data-testid="optlog">
        {(o?.log ?? []).map((l, i) => <OptRow key={i} l={l} />)}
        {o && o.log.length === 0 && <div className="empty" style={{ padding: 16 }}><b>Nothing to optimize</b>This program has no constant expressions, dead temporaries or duplicate classes. Try the "Optimizer" example.</div>}
      </div>
      <div className="grouph" style={{ marginTop: 18 }}>3 · Stack code (executed by the VM)</div>
      {result.stack && <IList items={result.stack} view="stack" />}
    </div>
  );
}
function OptRow({ l }: { l: { kind: string; text: string; line: number } }) {
  const { gotoLine, focus } = useApp();
  return <div className={clsx('logrow', focus?.line === l.line && 'hl')} onClick={() => gotoLine(l.line, 'code')}><span className={clsx('chip', 'lg-' + l.kind)} style={{ minWidth: 86, justifyContent: 'center' }}>{l.kind}</span><span className="tx">{l.text}</span><span className="faint mono" style={{ marginLeft: 'auto' }}>line {l.line}</span></div>;
}
