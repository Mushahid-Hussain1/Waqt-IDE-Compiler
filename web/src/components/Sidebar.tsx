import { useEffect, useState } from 'react';
import { Icon } from '../icons';
import { api } from '../api';
import { clsx, hhmm } from '../util';
import type { Example, Knobs, Meta } from '../types';
import { DEFAULT_KNOBS } from '../types';

export interface FileItem { id: string; name: string; text: string }

export function ExplorerPanel({ files, activeId, onSelect, onClose, onNew, onRename, onOpenExample, onOpenFile }: {
  files: FileItem[]; activeId: string; onSelect(id: string): void; onClose(id: string): void; onNew(): void; onRename(id: string, n: string): void; onOpenExample(e: Example): void; onOpenFile(): void;
}) {
  const [examples, setExamples] = useState<Example[] | null>(null); const [err, setErr] = useState('');
  const [edit, setEdit] = useState<string | null>(null);
  useEffect(() => { api.examples().then(r => setExamples(r.examples)).catch(e => setErr(String(e))); }, []);
  const groups = new Map<string, Example[]>(); (examples ?? []).forEach(e => { if (!groups.has(e.group)) groups.set(e.group, []); groups.get(e.group)!.push(e); });
  return (
    <>
      <div className="side-head"><span>Explorer</span><span style={{ display: 'flex', gap: 2 }}>
        <button className="icon-btn" style={{ width: 24, height: 24 }} onClick={onNew} title="New file" aria-label="New file"><Icon n="plus" size={14} /></button>
        <button className="icon-btn" style={{ width: 24, height: 24 }} onClick={onOpenFile} title="Open a .waqt file" aria-label="Open file"><Icon n="upload" size={14} /></button></span></div>
      <div className="side-body">
        <div className="grouph" style={{ marginTop: 2 }}>Open files</div>
        {files.map(f => (
          <div key={f.id} className={clsx('fitem', f.id === activeId && 'on')} onClick={() => onSelect(f.id)} onDoubleClick={() => setEdit(f.id)} data-testid="file-item">
            <Icon n="file" size={14} />
            {edit === f.id
              ? <input className="input" autoFocus defaultValue={f.name} style={{ height: 22, flex: 1, minWidth: 0 }} onClick={e => e.stopPropagation()}
                  onBlur={e => { onRename(f.id, e.target.value.trim() || f.name); setEdit(null); }} onKeyDown={e => { if (e.key === 'Enter') (e.target as HTMLInputElement).blur(); if (e.key === 'Escape') setEdit(null); }} />
              : <span style={{ overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>{f.name}</span>}
            {files.length > 1 && <button className="x" onClick={e => { e.stopPropagation(); onClose(f.id); }} aria-label={`Close ${f.name}`}><Icon n="x" size={12} /></button>}
          </div>
        ))}
        <div className="grouph">Library · click to open</div>
        {err && <div className="card err">Could not load the examples: {err}</div>}
        {!examples && !err && <div className="muted">Loading…</div>}
        {[...groups.entries()].map(([g, list]) => (
          <div key={g}>
            <div className="grouph" style={{ marginTop: 10, color: 'var(--faint)' }}>{g}</div>
            {list.map(e => (
              <div key={e.id} className="ex" onClick={() => onOpenExample(e)} data-testid="example">
                <b>{e.title} {e.err && <span className={clsx('chip', e.err === 'syntax' ? 'syntax' : e.err === 'semantic' ? 'semantic' : 'err')} style={{ marginLeft: 4 }}>{e.err} error</span>}</b>
                <span>{e.desc}</span>
              </div>
            ))}
          </div>
        ))}
      </div>
    </>
  );
}

export function LanguagePanel({ meta, onInsert }: { meta: Meta | null; onInsert(t: string): void }) {
  const Ins = ({ t, children }: { t: string; children: string }) => <button className="chip mono k-id" style={{ cursor: 'pointer', border: 0 }} onClick={() => onInsert(t)} title="Insert at the cursor">{children}</button>;
  return (
    <>
      <div className="side-head"><span>Language</span></div>
      <div className="side-body">
        <div className="grouph" style={{ marginTop: 2 }}>5 reserved words</div>
        <div className="swatches">{(meta?.keywords ?? ['free', 'clash', 'room', 'by', 'to']).map(k => <span key={k} className="chip mono k-keyword">{k}</span>)}</div>
        <p className="muted" style={{ lineHeight: 1.5 }}>Keywords are not case sensitive. Put a name in quotes to use one as a name: <span className="mono">"free"</span>.</p>
        <div className="grouph">A class: any order</div>
        <div className="card mono" style={{ fontSize: 12, lineHeight: 1.7 }}><span className="role-subject">Math</span> Mon <span style={{ color: 'var(--time)' }}>9-10</span> room <span className="role-room">A1</span> by <span className="role-teacher">Ali</span>;</div>
        <p className="muted" style={{ lineHeight: 1.5 }}>Subject, day and time are required; <b>room</b> and <b>by</b> are optional, each at most once.</p>
        <div className="grouph">Insert a template</div>
        <div className="swatches"><Ins t={'Math Mon 9-10 room A1 by Ali;\n'}>class</Ins><Ins t={'free Mon;\n'}>free</Ins><Ins t={'clash;\n'}>clash</Ins><Ins t={'// note: '}>comment</Ins><Ins t={'"Data Structures"'}>"quoted"</Ins></div>
        <div className="grouph">Day spellings (18)</div>
        <div className="swatches">{(meta?.days ?? []).map(d => <span key={d.word} className="chip mono k-day" title={`${d.word} → ${d.name}`}>{d.word}</span>)}</div>
        <div className="grouph">Time formats</div>
        <div className="card mono" style={{ fontSize: 12, lineHeight: 1.8 }}>9 · 9:30 · 14:00 · 9am · 2:30pm · 24:00<br /><span className="muted" style={{ fontFamily: 'var(--font)' }}>Bare numbers use a 24-hour clock. Minutes need exactly two digits. A separator is <b>-</b> or <b>to</b>.</span></div>
        <div className="grouph">Questions</div>
        <div className="card mono" style={{ fontSize: 12, lineHeight: 1.8 }}>free Mon;&nbsp;&nbsp;→ free hours<br />clash;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;→ overlapping classes</div>
        <div className="grouph">Semantic rules</div>
        {(meta?.semRules ?? []).map(r => <div key={r.id} style={{ display: 'flex', gap: 8, margin: '5px 0', lineHeight: 1.45 }}><span className="chip semantic" style={{ alignSelf: 'flex-start' }}>{r.id}</span><span className="muted">{r.text}</span></div>)}
      </div>
    </>
  );
}

function Knob({ title, on, set, children, testid }: { title: string; on: boolean; set(v: boolean): void; children: React.ReactNode; testid: string }) {
  return (
    <div className="knob">
      <div className="kt"><span>{title}</span><label className="switch"><input type="checkbox" checked={on} onChange={e => set(e.target.checked)} aria-label={title} data-testid={testid} /><i /></label></div>
      <p>{children}</p>
    </div>
  );
}

export function SettingsPanel({ knobs, setKnobs, theme, setTheme, fontSize, setFontSize, minimap, setMinimap, wrap, setWrap, hints, setHints }: {
  knobs: Knobs; setKnobs(k: Knobs): void; theme: string; setTheme(t: 'light' | 'dark' | 'projector'): void; fontSize: number; setFontSize(n: number): void;
  minimap: boolean; setMinimap(b: boolean): void; wrap: boolean; setWrap(b: boolean): void; hints: boolean; setHints(b: boolean): void;
}) {
  const k = (p: Partial<Knobs>) => setKnobs({ ...knobs, ...p });
  const changed = JSON.stringify(knobs) !== JSON.stringify(DEFAULT_KNOBS);
  return (
    <>
      <div className="side-head"><span>Settings</span>{changed && <button className="btn sm ghost" onClick={() => setKnobs(DEFAULT_KNOBS)}>Reset compiler</button>}</div>
      <div className="side-body">
        <div className="grouph" style={{ marginTop: 2 }}>Compiler switches · live</div>
        <p className="muted" style={{ margin: '0 2px 8px', lineHeight: 1.5 }}>Every switch is sent to the Java compiler and the whole IDE updates at once. The defaults reproduce the exact behaviour of the project.</p>
        <Knob title="Parser error recovery" on={knobs.recover} set={v => k({ recover: v })} testid="knob-recover">On: panic-mode recovery skips to a safe token and keeps parsing, so you see every real error. Off: the parser stops at the first error.</Knob>
        <Knob title="Optimizer · constant folding" on={knobs.fold} set={v => k({ fold: v })} testid="knob-fold">Computes 9 × 60 + 0 at compile time instead of at run time.</Knob>
        <Knob title="Optimizer · constant propagation" on={knobs.propagate} set={v => k({ propagate: v })} testid="knob-propagate">Replaces a temporary that is known to be a constant by its value.</Knob>
        <Knob title="Optimizer · dead code removal" on={knobs.dead} set={v => k({ dead: v })} testid="knob-dead">Deletes temporaries that nobody reads afterwards.</Knob>
        <Knob title="Optimizer · duplicate classes" on={knobs.duplicate} set={v => k({ duplicate: v })} testid="knob-duplicate">Drops a class that was written twice.</Knob>
        <div className="knob">
          <div className="kt"><span>Working day for <span className="mono">free</span></span><span className="chip mono acc" data-testid="window-label">{hhmm(knobs.ws)}–{hhmm(knobs.we)}</span></div>
          <div style={{ display: 'grid', gridTemplateColumns: '40px 1fr', gap: 4, alignItems: 'center', marginTop: 8 }}>
            <span className="muted">from</span><input type="range" min={0} max={1380} step={15} value={knobs.ws} onChange={e => k({ ws: Math.min(+e.target.value, knobs.we - 15) })} aria-label="Working day starts" data-testid="ws" />
            <span className="muted">to</span><input type="range" min={60} max={1440} step={15} value={knobs.we} onChange={e => k({ we: Math.max(+e.target.value, knobs.ws + 15) })} aria-label="Working day ends" data-testid="we" />
          </div>
          <p>The default is 08:00–18:00. Change it and every <span className="mono">free</span> answer changes.</p>
        </div>

        <div className="grouph">Look and feel</div>
        <div className="knob">
          <div className="kt"><span>Theme</span></div>
          <div className="seg" style={{ marginTop: 8 }}>{(['light', 'dark', 'projector'] as const).map(t => <button key={t} className={clsx(theme === t && 'on')} onClick={() => setTheme(t)} data-testid={'theme-' + t}>{t[0].toUpperCase() + t.slice(1)}</button>)}</div>
          <p>Projector: pure white, stronger colours, easier to read on a classroom screen.</p>
        </div>
        <div className="knob"><div className="kt"><span>Editor font size</span><span className="mono muted">{fontSize}px</span></div><input type="range" min={11} max={26} value={fontSize} onChange={e => setFontSize(+e.target.value)} style={{ width: '100%', marginTop: 8 }} aria-label="Editor font size" data-testid="fontsize" /></div>
        <Knob title="Minimap" on={minimap} set={setMinimap} testid="opt-minimap">The small overview on the right edge of the editor.</Knob>
        <Knob title="Word wrap" on={wrap} set={setWrap} testid="opt-wrap">Wrap long lines instead of scrolling sideways.</Knob>
        <Knob title="Inline time hints" on={hints} set={setHints} testid="opt-hints">Shows the 24-hour value after a time, for example <span className="mono">9 → 09:00</span>. The value comes from the Java lexer.</Knob>
      </div>
    </>
  );
}
