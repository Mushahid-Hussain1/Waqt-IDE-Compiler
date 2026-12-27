import { useState } from 'react';
import { api } from '../api';
import { useApp } from '../ctx';
import { clsx } from '../util';
import type { TestsResult } from '../types';
import { Empty, Lead, Stat } from './common';

export function TestsView() {
  const { openText } = useApp();
  const [res, setRes] = useState<TestsResult | null>(null); const [busy, setBusy] = useState(false); const [err, setErr] = useState(''); const [only, setOnly] = useState(false);
  const run = async () => { setBusy(true); setErr(''); try { setRes(await api.tests()); } catch (e) { setErr(String(e)); } finally { setBusy(false); } };
  const failed = res ? res.rows.filter(r => r.status !== 'pass') : [];
  const groups = new Map<string, typeof failed>(); (res?.rows ?? []).filter(r => !only || r.status !== 'pass').forEach(r => { if (!groups.has(r.group)) groups.set(r.group, []); groups.get(r.group)!.push(r); });
  return (
    <div className="view" data-testid="view-tests">
      <Lead title="Built-in test suite">These tests run inside the Java compiler on the machine you are using, not in the browser. Every row compiles a program and compares tokens, errors and output with the expected answer. Click a row to open its program in the editor.</Lead>
      <div className="toolbar" style={{ border: '1px solid var(--border)', borderRadius: 10 }}>
        <button className="btn primary" onClick={run} disabled={busy} data-testid="run-tests">{busy ? 'Running…' : res ? 'Run again' : 'Run all tests'}</button>
        {res && <label style={{ display: 'flex', gap: 6, alignItems: 'center' }}><input type="checkbox" checked={only} onChange={e => setOnly(e.target.checked)} /> show only failures</label>}
        <span style={{ flex: 1 }} />{res && <span className="mono muted">{res.ms.toFixed(0)} ms</span>}
      </div>
      {err && <div className="card err">{err}</div>}
      {!res && !busy && <Empty title="Press “Run all tests”">It takes about a second.</Empty>}
      {res && <>
        <div className="cards" style={{ marginTop: 10 }}>
          <Stat v={`${res.pass}/${res.total}`} l="compiler tests passed" tone={res.pass === res.total ? 'ok' : 'err'} />
          <Stat v={`${res.checksPass}/${res.checks.length}`} l="grammar checks passed" tone={res.checksPass === res.checks.length ? 'ok' : 'err'} />
        </div>
        <span data-testid="tests-result" data-pass={res.pass} data-total={res.total} data-checks={res.checksPass} data-checks-total={res.checks.length} style={{ display: 'none' }} />
        <div className="grouph">Grammar checks</div>
        <div className="tablebox"><table className="t"><tbody>{res.checks.map((c, i) => <tr key={i}><td style={{ width: 70 }}><span className={clsx('chip', c.status === 'pass' ? 'ok' : 'err')}>{c.status}</span></td><td>{c.name}</td><td className="muted">{c.detail}</td></tr>)}</tbody></table></div>
        {[...groups.entries()].map(([g, rows]) => (
          <div key={g}><div className="grouph">{g} · {rows.filter(r => r.status === 'pass').length}/{rows.length}</div>
            <div className="tablebox"><table className="t"><tbody>{rows.map((r, i) => (
              <tr key={i} className="row" onClick={() => r.src && openText(r.name + '.waqt', r.src)}>
                <td style={{ width: 70 }}><span className={clsx('chip', r.status === 'pass' ? 'ok' : 'err')}>{r.status}</span></td><td>{r.name}</td><td className="muted mono" style={{ fontSize: 11.5 }}>{r.detail}</td><td className="faint mono" style={{ width: 70, textAlign: 'right' }}>{r.ms.toFixed(1)} ms</td>
              </tr>))}</tbody></table></div></div>
        ))}
      </>}
    </div>
  );
}
