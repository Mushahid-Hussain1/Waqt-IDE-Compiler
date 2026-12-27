import { useApp } from '../ctx';
import { clsx } from '../util';
import type { GrammarModel } from '../types';
import { Empty, Lead, Stat } from './common';

export function LL1Table({ g, cell, compact }: { g: GrammarModel; cell?: { nt: string; term: string } | null; compact?: boolean }) {
  if (g.empty) return <Empty title="No grammar" />;
  const cols = g.termsAll.length ? g.termsAll : [...g.terms, '$'];
  const confl = new Set(g.conflicts.map(c => c.nt + '\u0000' + c.term));
  return (
    <div className="tablebox" style={{ maxHeight: compact ? 360 : undefined }}>
      <table className="llt" data-testid="ll1table">
        <thead><tr><th /> {cols.map(c => <th key={c} className="mono">{c}</th>)}</tr></thead>
        <tbody>{g.nts.map(nt => (
          <tr key={nt}><th className="rowh">{nt}</th>
            {cols.map(t => { const v = g.table[nt]?.[t]; const key = nt + '\u0000' + t; const isCur = cell && cell.nt === nt && cell.term === t;
              return <td key={t} className={clsx(!!(v && v.length) && (confl.has(key) ? 'conf' : 'fill'), isCur && 'cur')} title={v?.length ? v.map(id => g.prods.find(p => p.id === id)?.text).join('\n') : ''}>{v && v.length ? v.join(',') : ''}</td>; })}
          </tr>))}</tbody>
      </table>
    </div>
  );
}

export function SetTable({ g }: { g: GrammarModel }) {
  return (
    <div className="tablebox"><table className="t">
      <thead><tr><th>Non-terminal</th><th>Nullable</th><th>FIRST</th><th>FOLLOW</th></tr></thead>
      <tbody>{g.nts.map(nt => <tr key={nt}><td className="mono" style={{ color: 'var(--info)', fontWeight: 600 }}>{nt}</td><td>{g.nullable.includes(nt) ? <span className="chip ok">yes</span> : <span className="faint">no</span>}</td>
        <td className="mono">{'{ ' + (g.first[nt] ?? []).join(', ') + ' }'}</td><td className="mono">{'{ ' + (g.follow[nt] ?? []).join(', ') + ' }'}</td></tr>)}</tbody></table></div>
  );
}

export function ProdTable({ g }: { g: GrammarModel }) {
  return (
    <div className="tablebox"><table className="t">
      <thead><tr><th>#</th><th>Production</th><th>Chosen when the lookahead is</th></tr></thead>
      <tbody>{g.prods.map(p => <tr key={p.id}><td className="faint mono">{p.id}</td><td className="mono">{p.text}</td><td className="mono muted">{p.director ? '{ ' + p.director.join(', ') + ' }' : ''}</td></tr>)}</tbody></table></div>
  );
}

export function GrammarIssues({ g }: { g: GrammarModel }) {
  return (
    <>
      {g.errors.map((e, i) => <div key={i} className="card err">Line {e.line}: {e.msg}</div>)}
      {g.leftRec.map((l, i) => <div key={'l' + i} className="card err"><span className="chip err">left recursion</span> <b className="mono">{l.nt}</b> {l.immediate ? 'derives itself as its own first symbol' : 'is part of a cycle: ' + l.cycle.join(' → ')}. A predictive parser would loop forever.</div>)}
      {g.prefixIssues.map((p, i) => <div key={'p' + i} className="card warn"><span className="chip warn">common prefix</span> alternatives of <b className="mono">{p.nt}</b> start with <span className="mono">{p.symbol}</span> (productions {p.prods.join(', ')}). One token of lookahead cannot choose. Left-factor it.</div>)}
      {g.conflicts.map((c, i) => <div key={'c' + i} className="card err"><span className="chip err">conflict</span> cell [<b className="mono">{c.nt}</b>, <b className="mono">{c.term}</b>] holds productions {c.prods.join(' and ')}.</div>)}
    </>
  );
}

export function GrammarModelView({ g }: { g: GrammarModel }) {
  if (g.empty) return <><GrammarIssues g={g} /><Empty title="Nothing to analyse">Write some productions like <span className="mono">E -&gt; T X</span>.</Empty></>;
  return (
    <>
      <div className="cards">
        <Stat v={g.prods.length} l="productions" /><Stat v={g.nts.length} l="non-terminals" /><Stat v={g.terms.length} l="terminals" /><Stat v={g.cells} l="table cells" />
        <Stat v={g.conflicts.length} l="conflicts" tone={g.conflicts.length ? 'err' : 'ok'} /><Stat v={g.isLL1 ? 'LL(1)' : 'not LL(1)'} l="verdict" tone={g.isLL1 ? 'ok' : 'err'} />
      </div>
      <div style={{ marginTop: 8 }}><GrammarIssues g={g} /></div>
      <div className="grouph">Productions</div><ProdTable g={g} />
      <div className="grouph">FIRST and FOLLOW</div><SetTable g={g} />
      <div className="grouph">LL(1) parsing table</div><LL1Table g={g} />
    </>
  );
}

export function GrammarView() {
  const { meta } = useApp();
  if (!meta) return <div className="view"><Empty title="Loading the grammar…" /></div>;
  const g = meta.grammar;
  return (
    <div className="view" data-testid="view-grammar">
      <Lead title="The Waqt grammar">The language is defined by this LL(1) grammar. Every cell of the parsing table holds at most one production, so one token of lookahead is always enough and the parser never backtracks. The same table drives the Parser tab.</Lead>
      <GrammarModelView g={g} />
      <div className="grouph">Grammar source</div><div className="code" data-testid="grammar-source">{meta.grammarText.trim()}</div>
    </div>
  );
}

export function SddView() {
  const { meta } = useApp();
  if (!meta) return <div className="view"><Empty title="Loading…" /></div>;
  const g = meta.grammar; const by = new Map(meta.sdd.map(s => [s.prod, s.rule]));
  return (
    <div className="view" data-testid="view-sdd">
      <Lead title="Syntax-directed definition">{meta.sddNote}</Lead>
      <div className="tablebox"><table className="t">
        <thead><tr><th>#</th><th>Production</th><th>Semantic action</th></tr></thead>
        <tbody>{g.prods.map(p => <tr key={p.id}><td className="faint mono">{p.id}</td><td className="mono">{p.text}</td><td className="mono" style={{ whiteSpace: 'pre-wrap' }}>{by.get(p.id) ?? <span className="faint">(no action)</span>}</td></tr>)}</tbody></table></div>
    </div>
  );
}

export function AnalyzerView() {
  const { result } = useApp();
  if (!result || result.limit || result.internalError) return <div className="view"><Empty title="No program analysed yet" /></div>;
  const a = result.analyzer; const total = Object.values(result.timings).reduce((x, y) => x + y, 0);
  const max = Math.max(0.0001, ...Object.values(result.timings));
  return (
    <div className="view" data-testid="view-analyzer">
      <Lead title="Program analyzer">Numbers about the current program and how long each phase of the Java compiler took.</Lead>
      <div className="cards">
        <Stat v={a.codeLines} l="code lines" /><Stat v={a.commentLines} l="comment lines" /><Stat v={a.tokens} l="tokens" /><Stat v={a.names} l="distinct names" />
        <Stat v={a.parserSteps} l="parser steps" /><Stat v={a.maxStack} l="max parser stack" /><Stat v={a.treeNodes} l="parse tree nodes" /><Stat v={a.treeDepth} l="parse tree depth" />
      </div>
      {a.astCounts && <><div className="grouph">AST nodes</div><div className="cards">{Object.entries(a.astCounts).map(([k, v]) => <Stat key={k} v={v} l={k} />)}</div></>}
      <div className="grouph">Time per phase · total {total.toFixed(2)} ms</div>
      <div className="card">{Object.entries(result.timings).map(([k, v]) => (
        <div key={k} style={{ display: 'grid', gridTemplateColumns: '90px 1fr 70px', gap: 10, alignItems: 'center', margin: '5px 0' }}>
          <span>{k}</span><div style={{ height: 8, borderRadius: 4, background: 'var(--panel3)' }}><div style={{ height: 8, borderRadius: 4, background: 'var(--accent)', width: `${Math.max(1, (v / max) * 100)}%` }} /></div><span className="mono muted" style={{ textAlign: 'right' }}>{v.toFixed(2)} ms</span>
        </div>))}</div>
    </div>
  );
}
