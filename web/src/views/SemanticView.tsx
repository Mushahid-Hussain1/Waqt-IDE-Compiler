import { useApp } from '../ctx';
import { clsx, hhmm } from '../util';
import { Empty, Lead, Stat } from './common';

export function SemanticView() {
  const { result, meta, focus, gotoLine } = useApp();
  if (!result || result.limit || result.internalError) return <div className="view"><Empty title="Semantic analysis has nothing to show">Type a program in the editor.</Empty></div>;
  const sem = result.sem; const sErr = result.problems.filter(p => p.phase === 'semantic');
  if (!sem) return <div className="view"><Empty title="Semantic analysis did not run">{result.failedAt === 'syntax' || result.failedAt === 'lexical' ? `Fix the ${result.failedAt} errors first: the semantic phase needs a valid tree.` : 'No result.'}</Empty></div>;
  const dup = sem.slots.filter(s => s.duplicateOf).length;
  const clashIds = new Set<string>(); sem.clashes.forEach(c => { clashIds.add(c.a); clashIds.add(c.b); });
  return (
    <div className="view" data-testid="view-semantic">
      <Lead title="Semantic analysis: does the program make sense?">The grammar only checks the shape. Here eight rules (SR1–SR8) check the meaning: times in range, start before end, no duplicate attributes, and so on. The symbol table below is built from the AST.</Lead>
      <div className="cards">
        <Stat v={sem.slots.length} l="classes" /><Stat v={sem.subjects.length} l="subjects" /><Stat v={sErr.length} l="semantic errors" tone={sErr.length ? 'err' : 'ok'} />
        <Stat v={result.warnings.length} l="warnings" tone={result.warnings.length ? 'warn' : 'ok'} /><Stat v={dup} l="duplicate classes" tone={dup ? 'warn' : undefined} /><Stat v={sem.clashTotal} l="clashing pairs" tone={sem.clashTotal ? 'warn' : 'ok'} />
      </div>

      <h3 className="v-title" style={{ marginTop: 14, fontSize: 14 }}>Rules checked</h3>
      <div className="card">{(meta?.semRules ?? []).map(r => {
        const hit = sErr.some(e => e.msg.includes(r.id)) ;
        return <div key={r.id} style={{ display: 'flex', gap: 9, margin: '3px 0', alignItems: 'baseline' }}><span className={clsx('chip', hit ? 'err' : 'ok')}>{r.id}</span><span>{r.text}</span></div>;
      })}</div>

      {sErr.length > 0 && <>{sErr.map((p, i) => <div key={i} className="card err" style={{ cursor: 'pointer' }} onClick={() => gotoLine(p.line, 'semantic', p.start, p.start + Math.max(1, p.len))}><span className="chip semantic">line {p.line}</span> {p.msg}</div>)}</>}

      <h3 className="v-title" style={{ marginTop: 14, fontSize: 14 }}>Symbol table: classes</h3>
      <div className="tablebox"><table className="t" data-testid="slot-table">
        <thead><tr><th>Id</th><th>Subject</th><th>Day</th><th>Time</th><th>Room</th><th>Teacher</th><th>Written as</th><th>Notes</th></tr></thead>
        <tbody>{sem.slots.map(s => (
          <tr key={s.id} className={clsx('row', focus?.line === s.line && 'hl', s.duplicateOf && 'dim')} onClick={() => gotoLine(s.line, 'semantic')}>
            <td className="mono faint">{s.id}</td><td><b className="role-subject">{s.subject}</b></td><td>{s.dayName}</td><td className="mono">{hhmm(s.start)}–{hhmm(s.end)}</td>
            <td className="role-room">{s.room || <span className="faint">—</span>}</td><td className="role-teacher">{s.teacher || <span className="faint">—</span>}</td><td className="mono muted">{s.written}</td>
            <td>{s.duplicateOf && <span className="chip warn">duplicate of {s.duplicateOf}</span>} {clashIds.has(s.id) && <span className="chip err">clash</span>}</td>
          </tr>))}
          {sem.slots.length === 0 && <tr><td colSpan={8} className="muted">No classes in this program.</td></tr>}
        </tbody></table></div>

      <h3 className="v-title" style={{ marginTop: 14, fontSize: 14 }}>Symbol table: subjects</h3>
      <div className="tablebox"><table className="t">
        <thead><tr><th>Subject</th><th>Classes</th><th>Hours per week</th><th>Days</th><th>Rooms</th><th>Teachers</th></tr></thead>
        <tbody>{sem.subjects.map(s => <tr key={s.name} className={clsx('row', focus?.line === s.line && 'hl')} onClick={() => gotoLine(s.line, 'semantic')}>
          <td><b className="role-subject">{s.name}</b></td><td>{s.classes}</td><td className="mono">{(s.minutes / 60).toFixed(s.minutes % 60 ? 2 : 0)}</td><td>{s.days.join(', ')}</td><td>{s.rooms.join(', ') || '—'}</td><td>{s.teachers.join(', ') || '—'}</td></tr>)}
          {sem.subjects.length === 0 && <tr><td colSpan={6} className="muted">No subjects.</td></tr>}</tbody></table></div>

      {result.warnings.length > 0 && <><h3 className="v-title" style={{ marginTop: 14, fontSize: 14 }}>Warnings</h3>{result.warnings.map((w, i) => <div key={i} className="card warn" style={{ cursor: 'pointer' }} onClick={() => gotoLine(w.line, 'semantic')}><span className="chip warn">line {w.line}</span> {w.msg}</div>)}</>}
      {sem.clashTotal > 0 && <><h3 className="v-title" style={{ marginTop: 14, fontSize: 14 }}>Clashing pairs ({sem.clashTotal})</h3>
        {sem.clashes.slice(0, 60).map((c, i) => <div key={i} className="card" style={{ padding: '6px 11px', marginBottom: 5 }}><span className="mono">{c.a} ↔ {c.b}</span> {c.sameRoom && <span className="chip err">same room</span>} {c.sameTeacher && <span className="chip err">same teacher</span>}{!c.sameRoom && !c.sameTeacher && <span className="chip warn">time overlap</span>}</div>)}
        {sem.clashTotal > 60 && <div className="muted">… and {sem.clashTotal - 60} more.</div>}</>}
    </div>
  );
}
