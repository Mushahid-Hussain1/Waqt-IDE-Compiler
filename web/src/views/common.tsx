import { useEffect, useRef, useState } from 'react';
import { Icon } from '../icons';
import { clsx } from '../util';
import type { Tok } from '../types';

/** step player: restart / back / play / next + slider + speed */
export function Player({ step, total, set, label = 'Step', testid }: { step: number; total: number; set(n: number): void; label?: string; testid: string }) {
  const [playing, setPlaying] = useState(false); const [speed, setSpeed] = useState(4);
  const ref = useRef({ step, total, set }); ref.current = { step, total, set };
  useEffect(() => {
    if (!playing) return;
    const id = setInterval(() => {
      const c = ref.current;
      if (c.step >= c.total) { setPlaying(false); return; }
      c.set(c.step + 1);
    }, Math.round(1100 / speed));
    return () => clearInterval(id);
  }, [playing, speed]);
  useEffect(() => { if (step >= total) setPlaying(false); }, [step, total]);
  const k = (e: React.KeyboardEvent) => {
    if ((e.target as HTMLElement).tagName === 'INPUT') return;   // the speed slider keeps its own arrow keys
    if (e.key === 'ArrowRight') { e.preventDefault(); set(Math.min(total, step + 1)); }
    if (e.key === 'ArrowLeft') { e.preventDefault(); set(Math.max(0, step - 1)); }
    if (e.key === ' ') { e.preventDefault(); setPlaying(p => !p); }
  };
  return (
    <div className="toolbar nowrap" onKeyDown={k} data-testid={testid}>
      <button className="icon-btn" onClick={() => { setPlaying(false); set(0); }} title="Back to the start" aria-label="Restart"><Icon n="restart" size={15} /></button>
      <button className="icon-btn" onClick={() => set(Math.max(0, step - 1))} disabled={step <= 0} title="One step back (←)" aria-label="Previous step"><Icon n="prev" size={15} /></button>
      <button className="btn sm primary" onClick={() => { if (step >= total) set(0); setPlaying(p => !p); }} aria-label={playing ? 'Pause' : 'Play'}><Icon n={playing ? 'pause' : 'play'} size={12} />{playing ? 'Pause' : step >= total ? 'Replay' : 'Play'}</button>
      <button className="icon-btn" onClick={() => set(Math.min(total, step + 1))} disabled={step >= total} title="One step forward (→)" aria-label="Next step"><Icon n="next" size={15} /></button>
      <input type="range" min={0} max={total} value={step} onChange={e => { setPlaying(false); set(+e.target.value); }} style={{ flex: 1, minWidth: 50 }} aria-label={`${label} slider`} />
      <span className="mono muted" style={{ minWidth: 84, textAlign: 'right', whiteSpace: 'nowrap' }} data-testid={testid + '-pos'}>{label} {step} / {total}</span>
      <Icon n="zap" size={13} style={{ color: 'var(--muted)' }} /><input type="range" min={1} max={20} value={speed} onChange={e => setSpeed(+e.target.value)} style={{ width: 56 }} aria-label="Speed" title="Playback speed" />
    </div>
  );
}

export function Stat({ v, l, tone }: { v: string | number; l: string; tone?: 'ok' | 'err' | 'warn'; }) {
  return <div className={clsx('stat', tone)}><b>{v}</b><span>{l}</span></div>;
}

const KW = new Set(['free', 'clash', 'room', 'by', 'to']);
export function tokClass(t: Tok): string {
  if (t.kind === '$') return 'k-eof';
  if (KW.has(t.kind)) return 'k-keyword';
  if (t.kind === 'day') return 'k-day';
  if (t.kind === 'time') return 'k-time';
  if (t.kind === 'str') return 'k-str';
  if (t.kind === 'id') return 'k-id';
  if (t.kind === ';') return 'k-semi';
  return 'k-sep';
}
export function tokText(t: Tok) { return t.kind === '$' ? '$ (end)' : t.lexeme; }

/** is this range focused? */
export function inFocus(f: { line: number; start?: number; end?: number } | null, line: number, start?: number, end?: number) {
  if (!f) return false;
  if (f.start !== undefined && f.end !== undefined && start !== undefined && end !== undefined) return start < f.end && end > f.start;
  return f.line === line;
}

export function Empty({ title, children }: { title: string; children?: React.ReactNode }) { return <div className="empty"><b>{title}</b>{children}</div>; }

export function Lead({ title, children }: { title: string; children: React.ReactNode }) { return <><h2 className="v-title">{title}</h2><p className="v-lead">{children}</p></>; }

/** scroll a row into view inside its own scroll container only (scrollIntoView would also move the outer page) */
export function scrollWithin(container: HTMLElement | null, row: HTMLElement | null) {
  if (!container || !row) return;
  const c = container.getBoundingClientRect(), r = row.getBoundingClientRect();
  if (r.top < c.top + 30) container.scrollTop += r.top - c.top - 40;
  else if (r.bottom > c.bottom - 8) container.scrollTop += r.bottom - c.bottom + 40;
}
