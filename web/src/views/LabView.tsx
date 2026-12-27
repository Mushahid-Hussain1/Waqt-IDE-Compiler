import { useEffect, useState } from 'react';
import { api } from '../api';
import { useApp } from '../ctx';
import { Empty, Lead } from './common';
import { GrammarModelView } from './GrammarView';
import type { GrammarModel } from '../types';

const PRESETS: { id: string; title: string; start: string; text: string; input?: string }[] = [
  { id: 'draft', title: 'Waqt: natural first draft (not LL(1))', start: 'Program', text: '', input: 'id day time - time ;' },
  { id: 'final', title: 'Waqt: final LL(1) grammar', start: 'Program', text: '', input: 'id day time - time ; free day ;' },
  { id: 'expr', title: 'Expressions (left recursive)', start: 'E', text: 'E -> E + T | T\nT -> T * F | F\nF -> ( E ) | id', input: 'id + id * id' },
  { id: 'amb', title: 'Ambiguous expression grammar', start: 'E', text: 'E -> E + E | E * E | ( E ) | id', input: 'id + id * id' },
  { id: 'ifelse', title: 'Dangling else', start: 'S', text: 'S -> if E then S | if E then S else S | other\nE -> id', input: 'if id then if id then other else other' },
  { id: 'll1', title: 'A small LL(1) grammar', start: 'E', text: 'E -> T X\nX -> + T X | eps\nT -> F Y\nY -> * F Y | eps\nF -> ( E ) | id', input: 'id + id * id' },
];

export function LabView() {
  const { meta } = useApp();
  const [text, setText] = useState(''); const [start, setStart] = useState('Program'); const [input, setInput] = useState('id day time - time ;');
  const [model, setModel] = useState<GrammarModel | null>(null);
  const [tr, setTr] = useState<{ kind: string; text: string; log: string[]; after: GrammarModel } | null>(null);
  const [amb, setAmb] = useState<any>(null); const [pr, setPr] = useState<any>(null);
  const [busy, setBusy] = useState(''); const [err, setErr] = useState(''); const [len, setLen] = useState(8);
  useEffect(() => { if (meta && !text) setText(meta.draftText.trim()); }, [meta]); // eslint-disable-line
  useEffect(() => {
    if (!text.trim()) return;
    const id = setTimeout(() => { api.grammar('analyze', text, start).then(setModel).catch(e => setErr(String(e))); }, 300);
    return () => clearTimeout(id);
  }, [text, start]);
  const clear = () => { setTr(null); setAmb(null); setPr(null); setErr(''); };
  const load = (id: string) => {
    const p = PRESETS.find(x => x.id === id)!; clear();
    setText(id === 'draft' ? meta?.draftText.trim() ?? '' : id === 'final' ? meta?.grammarText.trim() ?? '' : p.text); setStart(p.start); setInput(p.input ?? '');
  };
  const run = async (what: string) => {
    setBusy(what); clear();
    try {
      if (what === 'leftrec' || what === 'factor') { const r = await api.grammar(what, text, start); if (r.error) setErr(r.error); else setTr({ kind: what, text: r.text, log: r.log, after: r.after }); }
      else if (what === 'ambiguity') { const r = await api.grammar('ambiguity', text, start, { len: String(len) }); if (r.error) setErr(r.error); else setAmb(r); }
      else if (what === 'parse') { const r = await api.grammar('parse', text, start, { input }); if (r.error) setErr(r.error); else setPr(r); }
    } catch (e) { setErr(String(e)); } finally { setBusy(''); }
  };
  if (!meta) return <div className="view"><Empty title="Loading…" /></div>;
  return (
    <div className="view" data-testid="view-lab">
      <Lead title="Grammar lab: analyse any grammar">Write any context-free grammar. The lab computes FIRST, FOLLOW and the LL(1) table, finds left recursion, common prefixes and conflicts, can fix them for you, checks ambiguity, and parses a list of terminals. This is the tool behind the "natural draft → LL(1)" story.</Lead>
      <div className="toolbar" style={{ border: '1px solid var(--border)', borderRadius: 10 }}>
        <span className="muted">Load</span>
        <select className="select" onChange={e => { if (e.target.value) load(e.target.value); e.target.value = ''; }} defaultValue="" aria-label="Load an example grammar" data-testid="lab-preset">
          <option value="" disabled>choose an example…</option>{PRESETS.map(p => <option key={p.id} value={p.id}>{p.title}</option>)}
        </select>
        <span className="sep" /><span className="muted">start symbol</span><input className="input mono" style={{ width: 110 }} value={start} onChange={e => setStart(e.target.value)} aria-label="Start symbol" data-testid="lab-start" />
        <span style={{ flex: 1 }} />
        <button className="btn sm" onClick={() => run('leftrec')} disabled={!!busy} data-testid="lab-leftrec">Remove left recursion</button>
        <button className="btn sm" onClick={() => run('factor')} disabled={!!busy} data-testid="lab-factor">Left factor</button>
        <span className="sep" /><span className="muted">max length</span><input type="number" min={2} max={12} className="input" style={{ width: 54 }} value={len} onChange={e => setLen(Math.max(2, Math.min(12, +e.target.value || 8)))} aria-label="Ambiguity max length" />
        <button className="btn sm" onClick={() => run('ambiguity')} disabled={!!busy} data-testid="lab-amb">Check ambiguity</button>
      </div>
      <textarea className="input mono" style={{ width: '100%', minHeight: 170, marginTop: 10, fontSize: 12.5 }} value={text} onChange={e => { setText(e.target.value); clear(); }} spellCheck={false} aria-label="Grammar text" data-testid="lab-text"
        placeholder={'E -> E + T | T\nT -> id\n# a line starting with # is a comment. Use eps for the empty string.'} />
      {err && <div className="card err">{err}</div>}
      {busy && <div className="muted" style={{ margin: '6px 0' }}>Working…</div>}

      {tr && (
        <div className="card info" data-testid="lab-transform">
          <b>{tr.kind === 'leftrec' ? 'Left recursion removed' : 'Left factoring done'}</b>
          <ul style={{ margin: '6px 0 6px 18px', padding: 0 }}>{tr.log.map((l, i) => <li key={i}>{l}</li>)}{tr.log.length === 0 && <li className="muted">Nothing to change.</li>}</ul>
          <div className="code" style={{ maxHeight: 220 }}>{tr.text.trim()}</div>
          <div style={{ display: 'flex', gap: 8, marginTop: 8 }}><button className="btn sm primary" onClick={() => { setText(tr.text.trim()); clear(); }} data-testid="lab-use">Use this grammar</button><span className="muted">Result is {tr.after.isLL1 ? <b style={{ color: 'var(--ok)' }}>LL(1)</b> : <b style={{ color: 'var(--err)' }}>not yet LL(1)</b>}{tr.after.conflicts.length ? `, ${tr.after.conflicts.length} conflict(s)` : ''}.</span></div>
        </div>
      )}
      {amb && (
        <div className={'card ' + (amb.witness ? 'err' : 'ok')} data-testid="lab-ambiguity">
          {amb.witness ? <><b>Ambiguous.</b> The string <span className="mono">{amb.witness.text}</span> has {amb.witness.trees} different parse trees.</> : <><b>No ambiguity found</b> for strings up to length {amb.maxLen} ({amb.strings} strings checked{amb.truncated ? ', search was cut off' : ''}). This is evidence, not a proof.</>}
          {amb.witness?.derivations && <div className="code" style={{ marginTop: 8, maxHeight: 200 }}>{Array.isArray(amb.witness.derivations) ? amb.witness.derivations.join('\n\n') : String(amb.witness.derivations)}</div>}
        </div>
      )}

      <div className="toolbar" style={{ border: '1px solid var(--border)', borderRadius: 10, marginTop: 10 }}>
        <span className="muted">Parse these terminals</span><input className="input mono" style={{ flex: 1, minWidth: 220 }} value={input} onChange={e => setInput(e.target.value)} aria-label="Input terminals" data-testid="lab-input" />
        <button className="btn sm primary" onClick={() => run('parse')} disabled={!!busy} data-testid="lab-parse">Parse</button>
      </div>
      {pr && (
        <div style={{ marginTop: 8 }} data-testid="lab-parse-result">
          {pr.leftRecursive ? <div className="card err"><b>Cannot parse:</b> {pr.leftRecursive.join(', ')} {pr.leftRecursive.length > 1 ? 'are' : 'is'} left-recursive. Remove the left recursion first.</div> : <>
            <div className={'card ' + (pr.accepted ? 'ok' : 'err')}><b>{pr.accepted ? 'Accepted' : 'Rejected'}</b>{pr.errors?.map((e: string, i: number) => <div key={i}>{e}</div>)}{pr.unknown?.length > 0 && <div>Not terminals of this grammar: <span className="mono">{pr.unknown.join(' ')}</span>. Terminals are: <span className="mono">{pr.terms.join(' ')}</span></div>}</div>
            <div className="tablebox" style={{ maxHeight: 280 }}><table className="t"><thead><tr><th>#</th><th>Stack</th><th>Lookahead</th><th>Action</th></tr></thead>
              <tbody>{pr.steps.map((s: any) => <tr key={s.n}><td className="faint mono">{s.n}</td><td className="mono">{s.stack.slice(0, 8).join(' ')}{s.stack.length > 8 ? ' …' : ''}</td><td className="mono">{s.la}</td><td className="mono">{s.action}</td></tr>)}</tbody></table></div></>}
        </div>
      )}
      <div style={{ marginTop: 14 }}>{model && <GrammarModelView g={model} />}</div>
    </div>
  );
}
