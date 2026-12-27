import { useMemo } from 'react';
import { useApp } from '../ctx';
import { clsx } from '../util';
import { Empty, Lead, Player, Stat, scrollWithin, tokText } from './common';
import { LL1Table } from './GrammarView';

export function ParserView() {
  const { result, meta, pstep, setPstep, gotoRange, gotoLine } = useApp();
  const g = meta?.grammar;
  const steps = result?.parse.steps ?? [];
  const total = steps.length;
  const cur = pstep > 0 ? steps[Math.min(pstep, total) - 1] : null;
  const toks = result?.tokens ?? [];
  const pos = cur ? cur.pos : 0;
  const prod = cur?.act.t === 'expand' ? g?.prods.find(p => p.id === cur.act.prod) : undefined;
  const termSyms = useMemo(() => new Set(g?.terms ?? []), [g]);
  if (!result || result.limit || result.internalError || !g) return <div className="view"><Empty title="Parser has nothing to show yet">Type a program in the editor.</Empty></div>;
  const errs = result.problems.filter(p => p.phase === 'syntax').length;
  const lookTok = cur ? toks.find(t => t.kind === cur.la) : undefined;
  const cell = cur ? { nt: cur.stack[0], term: cur.la } : null;
  const actText = (a: typeof steps[number]['act']) => {
    if (a.t === 'expand') return `expand with production ${a.prod}`;
    if (a.t === 'match') return 'match and consume the token';
    if (a.t === 'accept') return 'accept: the whole input is a valid program';
    if (a.t === 'skip') return `panic mode: skip ${a.count ?? 0} token(s)`;
    return 'syntax error';
  };
  return (
    <div className="view flush" data-testid="view-parser">
      <Player step={pstep} total={total} set={setPstep} label="Step" testid="pplayer" />
      <div style={{ flex: 1, overflow: 'auto', padding: '14px 16px 24px' }}>
        <Lead title="LL(1) table-driven parser">There is no recursion. A single explicit stack holds what the parser still expects. Each step looks at the top of the stack and at one token of lookahead, and the parsing table says what to do.</Lead>
        <div className="cards"><Stat v={total} l="parser steps" /><Stat v={result.analyzer.maxStack} l="max stack depth" /><Stat v={errs} l="syntax errors" tone={errs ? 'err' : 'ok'} /><Stat v={result.parse.accepted ? 'accepted' : 'rejected'} l="result" tone={result.parse.accepted ? 'ok' : 'err'} /></div>
        {result.parse.stepsTruncated && <div className="card warn" style={{ marginTop: 8 }}>This program needs {result.parse.stepsTotal} parser steps; the player shows the first {total}.</div>}

        <div className="two" style={{ marginTop: 12 }}>
          <div>
            <div className="grouph" style={{ marginTop: 0 }}>Input tokens · lookahead is highlighted</div>
            <div className="tokstrip" data-testid="tokstrip" style={{ maxHeight: 150, overflow: 'auto' }}>
              {toks.map((t, i) => <button key={i} className={clsx('tkc', cur && i < pos && 'done', cur && i === pos && 'now')} style={{ cursor: 'pointer' }} onClick={() => t.kind === '$' ? gotoLine(t.line, 'parser') : gotoRange(t.start, t.end, t.line, 'parser')}>{tokText(t)}</button>)}
            </div>
            <div className="grid2" style={{ marginTop: 14 }}>
              <div>
                <div className="grouph" style={{ marginTop: 0 }}>Stack · top first</div>
                <div className="stackcol" data-testid="pstack">
                  {!cur && <span className="muted">Press Play or →. At the start the stack holds only the start symbol and $.</span>}
                  {cur?.stack.map((s, i) => <div key={i} className={clsx('sym', termSyms.has(s) || s === '$' ? (s === '$' ? 'end' : 't') : 'nt', i === 0 && 'top')}>{s}</div>)}
                </div>
              </div>
              <div>
                <div className="grouph" style={{ marginTop: 0 }}>What the parser does now</div>
                {cur ? (
                  <div className={clsx('act', cur.act.t)} data-testid="pact">
                    <div><b className="mono">{cur.stack[0] ?? '—'}</b> on top, lookahead <b className="mono">{cur.la === '$' ? '$ (end)' : cur.la}</b>{lookTok && lookTok.kind !== '$' && <span className="muted"> ("{lookTok.lexeme}")</span>}</div>
                    <div style={{ marginTop: 4 }}><b>{actText(cur.act)}</b></div>
                    {prod && <div className="mono" style={{ marginTop: 6, color: 'var(--info)' }}>{prod.text}</div>}
                    {cur.act.msg && <div style={{ marginTop: 6 }}>{cur.act.msg}</div>}
                  </div>
                ) : <div className="act muted">Not started.</div>}
                {pstep >= total && total > 0 && <div className="muted" style={{ marginTop: 8 }}>The parse tree in the Tree tab now shows everything that was built.</div>}
              </div>
            </div>
          </div>
          <div>
            <div className="grouph" style={{ marginTop: 0 }}>Parsing table · the cell used now is outlined</div>
            <LL1Table g={g} cell={cell} compact />
          </div>
        </div>

        <h3 className="v-title" style={{ marginTop: 20, fontSize: 14 }}>Every step</h3>
        <div className="tablebox" style={{ maxHeight: 340 }}>
          <table className="t" data-testid="steptable">
            <thead><tr><th>#</th><th>Stack (top first)</th><th>Lookahead</th><th>Action</th></tr></thead>
            <tbody>
              {steps.map(s => (
                <tr key={s.n} className={clsx('row', s.n === pstep && 'cur')} onClick={() => setPstep(s.n)} ref={el => { if (el && s.n === pstep) scrollWithin(el.closest('.tablebox') as HTMLElement, el); }}>
                  <td className="faint mono">{s.n}</td>
                  <td className="mono" style={{ maxWidth: 320, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>{s.stack.slice(0, 7).join(' ')}{s.stack.length > 7 ? ' …' : ''}</td>
                  <td className="mono">{s.la}</td>
                  <td>{s.act.t === 'expand' ? <span className="mono">{g.prods.find(p => p.id === s.act.prod)?.text}</span> : s.act.t === 'match' ? <span className="chip ok">match</span> : s.act.t === 'accept' ? <span className="chip ok">accept</span> : s.act.t === 'skip' ? <span className="chip warn">skip {s.act.count}</span> : <span className="chip err">error</span>}{s.act.msg && <span className="muted"> {s.act.msg}</span>}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
}
