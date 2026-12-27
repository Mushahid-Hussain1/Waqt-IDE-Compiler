import { useMemo } from 'react';
import { useApp } from '../ctx';
import { clsx, hhmm } from '../util';
import { Empty, Lead, Stat } from './common';

function hue(s: string) { let h = 0; for (const c of s.toLowerCase()) h = (h * 31 + c.charCodeAt(0)) % 360; return h; }
const PX = 0.9;    // pixels per minute

export function TimetableView() {
  const { result, knobs, focus, gotoLine, theme } = useApp();
  const sem = result?.sem;
  const model = useMemo(() => {
    if (!sem) return null;
    const slots = sem.slots.filter(s => !s.duplicateOf);
    const clash = new Set<string>(); sem.clashes.forEach(c => { clash.add(c.a); clash.add(c.b); });
    let lo = Math.min(knobs.ws, ...slots.map(s => s.start), 1440), hi = Math.max(knobs.we, ...slots.map(s => s.end), 0);
    lo = Math.floor(lo / 60) * 60; hi = Math.min(1440, Math.ceil(hi / 60) * 60);
    const days = [0, 1, 2, 3, 4]; slots.forEach(s => { if (!days.includes(s.day)) days.push(s.day); }); days.sort((a, b) => a - b);
    // lanes per day so overlapping classes sit side by side
    const lanes = new Map<string, { lane: number; of: number }>();
    for (const d of days) {
      const list = slots.filter(s => s.day === d).sort((a, b) => a.start - b.start || a.end - b.end);
      const groups: typeof list[] = []; let end = -1;
      for (const s of list) { if (groups.length === 0 || s.start >= end) { groups.push([s]); end = s.end; } else { groups[groups.length - 1].push(s); end = Math.max(end, s.end); } }
      for (const g of groups) { const ends: number[] = []; const lane = new Map<string, number>(); for (const s of g) { let l = ends.findIndex(e => e <= s.start); if (l < 0) { l = ends.length; ends.push(0); } ends[l] = s.end; lane.set(s.id, l); } for (const s of g) lanes.set(s.id, { lane: lane.get(s.id)!, of: ends.length }); }
    }
    return { slots, clash, lo, hi, days, lanes };
  }, [sem, knobs.ws, knobs.we]);
  if (!result || result.limit || result.internalError) return <div className="view"><Empty title="No timetable yet">Type a program in the editor.</Empty></div>;
  if (!sem || !model) return <div className="view"><Empty title="The timetable is built after semantic analysis">Fix the Problems first.</Empty></div>;
  const { slots, clash, lo, hi, days, lanes } = model;
  const H = (hi - lo) * PX; const dayName = (d: number) => ['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun'][d] ?? String(d);
  const dark = theme === 'dark';
  return (
    <div className="view" data-testid="view-timetable">
      <Lead title="Timetable">Every class the program describes, drawn on a week. The green band is the working day used by <span className="mono">free</span> ({hhmm(knobs.ws)}–{hhmm(knobs.we)}). A red outline marks classes that overlap another class.</Lead>
      <div className="cards"><Stat v={slots.length} l="classes drawn" /><Stat v={clash.size} l="classes in a clash" tone={clash.size ? 'err' : 'ok'} /><Stat v={new Set(slots.map(s => s.subject.toLowerCase())).size} l="subjects" /></div>
      <div style={{ display: 'grid', gridTemplateColumns: '46px 1fr', marginTop: 12 }}>
        <div className="ttlabels" style={{ marginTop: 30, height: H }}>{Array.from({ length: (hi - lo) / 60 + 1 }, (_, i) => <span key={i} style={{ top: i * 60 * PX }}>{hhmm(lo + i * 60)}</span>)}</div>
        <div className="ttgrid" style={{ gridTemplateColumns: `repeat(${days.length}, 1fr)` }} data-testid="ttgrid">
          {days.map(d => (
            <div className="ttcol" key={d}>
              <div className="tthead">{dayName(d)}</div>
              <div style={{ position: 'relative', height: H }}>
                <div className="ttwin" style={{ top: (knobs.ws - lo) * PX, height: (knobs.we - knobs.ws) * PX }} />
                {Array.from({ length: (hi - lo) / 60 + 1 }, (_, i) => <div key={i} className="ttline" style={{ top: i * 60 * PX }} />)}
                {slots.filter(s => s.day === d).map(s => {
                  const ln = lanes.get(s.id) ?? { lane: 0, of: 1 }; const h = hue(s.subject);
                  return (
                    <div key={s.id} className={clsx('ttblock', clash.has(s.id) && 'clash', focus?.line === s.line && 'hl')} data-testid="ttblock"
                      style={{ top: (s.start - lo) * PX, height: Math.max(22, (s.end - s.start) * PX - 2), left: `calc(${(ln.lane / ln.of) * 100}% + 2px)`, width: `calc(${100 / ln.of}% - 4px)`, background: dark ? `hsl(${h} 45% 28%)` : `hsl(${h} 70% 88%)`, color: dark ? '#fff' : `hsl(${h} 50% 20%)` }}
                      onClick={() => gotoLine(s.line, 'timetable')} title={`${s.subject} · ${s.dayName} ${hhmm(s.start)}–${hhmm(s.end)}${s.room ? ' · room ' + s.room : ''}${s.teacher ? ' · ' + s.teacher : ''}`}>
                      <b>{s.subject}</b>{hhmm(s.start)}–{hhmm(s.end)}{s.room && <><br />room {s.room}</>}{s.teacher && <><br />{s.teacher}</>}
                    </div>
                  );
                })}
              </div>
            </div>
          ))}
        </div>
      </div>
      {slots.length === 0 && <Empty title="No classes">Add a class like <span className="mono">Math Mon 9-10;</span></Empty>}
    </div>
  );
}
