import { useEffect, useMemo, useRef, useState } from 'react';
import { Icon, LogoMark } from '../icons';
import { clsx, ms } from '../util';
import type { CompileResult } from '../types';

export interface Command { id: string; title: string; group: string; kbd?: string; run(): void; hint?: string }
export type MenuItem = { label: string; kbd?: string; run?: () => void; checked?: boolean; disabled?: boolean } | '-';

function Menu({ label, items, openId, setOpen, id }: { label: string; items: MenuItem[]; openId: string | null; setOpen(id: string | null): void; id: string }) {
  const open = openId === id;
  return (
    <div style={{ position: 'relative' }} onMouseEnter={() => openId && openId !== id && setOpen(id)}>
      <button className={clsx('menu-btn', open && 'open')} onClick={() => setOpen(open ? null : id)} aria-haspopup="menu" aria-expanded={open}>{label}</button>
      {open && (
        <div className="menu-pop" role="menu">
          {items.map((it, i) => it === '-' ? <div key={i} className="menu-sep" /> : (
            <button key={i} role="menuitem" className="menu-item" disabled={it.disabled} onClick={() => { setOpen(null); it.run?.(); }}>
              <span>{it.checked !== undefined && <span style={{ display: 'inline-block', width: 16 }}>{it.checked ? '✓' : ''}</span>}{it.label}</span>
              {it.kbd && <span className="kbd">{it.kbd}</span>}
            </button>
          ))}
        </div>
      )}
    </div>
  );
}

export function TitleBar({ menus, onPalette, theme, onTheme, demo, onDemo, onRun, compiling, autoRun, onAutoRun, stale }: {
  menus: { label: string; items: MenuItem[] }[]; onPalette(): void; theme: string; onTheme(): void; demo: boolean; onDemo(): void; onRun(): void; compiling: boolean; autoRun: boolean; onAutoRun(): void; stale: boolean;
}) {
  const [open, setOpen] = useState<string | null>(null);
  const ref = useRef<HTMLDivElement>(null);
  useEffect(() => {
    const h = (e: MouseEvent) => { if (open && ref.current && !ref.current.contains(e.target as Node)) setOpen(null); };
    const k = (e: KeyboardEvent) => { if (e.key === 'Escape') setOpen(null); };
    window.addEventListener('mousedown', h); window.addEventListener('keydown', k);
    return () => { window.removeEventListener('mousedown', h); window.removeEventListener('keydown', k); };
  }, [open]);
  return (
    <header className="titlebar" ref={ref}>
      <div className="logo"><LogoMark /><span>Waqt <small>IDE</small></span></div>
      <nav className="menus" aria-label="Menu">{menus.map(m => <Menu key={m.label} id={m.label} label={m.label} items={m.items} openId={open} setOpen={setOpen} />)}</nav>
      <div className="spacer" />
      <button className="palette-btn" onClick={onPalette} aria-label="Open the command palette"><Icon n="search" size={14} /><span>Search commands and examples</span><span className="kbd" style={{ marginLeft: 'auto' }}>Ctrl+Shift+P</span></button>
      <div className="spacer" />
      <button className={clsx('btn toggle', autoRun && 'on')} onClick={onAutoRun} aria-pressed={autoRun} data-testid="autorun" title={autoRun ? 'Auto-run is on: the views update as you type. Click to switch it off.' : 'Auto-run is off: nothing runs until you press Run. Click to switch it on.'}><Icon n="zap" size={13} />Auto-run<span className="pill">{autoRun ? 'on' : 'off'}</span></button>
      <button className={clsx('btn primary', stale && 'attention')} onClick={onRun} data-testid="run" title="Compile and run now (Ctrl+Enter)"><Icon n="play" size={13} />{compiling ? 'Running…' : 'Run'}<span className="kbd" style={{ background: 'rgba(255,255,255,.18)', color: 'inherit', borderColor: 'transparent' }}>Ctrl+↵</span></button>
      <button className={clsx('icon-btn', demo && 'active')} onClick={onDemo} title="Presentation mode: bigger text, only the essentials (Alt+D)" aria-pressed={demo}><Icon n="monitor" /></button>
      <button className="icon-btn" onClick={onTheme} title={`Theme: ${theme} (click to change)`} aria-label="Change theme"><Icon n={theme === 'dark' ? 'moon' : 'sun'} /></button>
    </header>
  );
}

export function ActivityBar({ active, onPick, items }: { active: string | null; onPick(id: string): void; items: { id: string; icon: string; title: string }[] }) {
  return (
    <nav className="activity" aria-label="Side panels">
      {items.map(i => <button key={i.id} className={clsx('act-btn', active === i.id && 'active')} onClick={() => onPick(i.id)} title={i.title} aria-label={i.title} aria-pressed={active === i.id}><Icon n={i.icon} size={19} /></button>)}
    </nav>
  );
}

export function StatusBar({ result, compiling, offline, line, col, sel, knobsText, fileName, onProblems, theme, stale }: {
  stale: boolean; result: CompileResult | null; compiling: boolean; offline: boolean; line: number; col: number; sel: number; knobsText: string; fileName: string; onProblems(): void; theme: string;
}) {
  const errs = result?.problems.length ?? 0, warns = result?.warnings.length ?? 0;
  const total = result ? Object.values(result.timings).reduce((a, b) => a + b, 0) : 0;
  const bad = errs > 0 || !!result?.limit || !!result?.internalError;
  let msg = 'Starting…';
  if (offline) msg = 'Backend not reachable';
  else if (result?.limit) msg = 'Program too large';
  else if (result?.internalError) msg = 'Internal error';
  else if (stale) msg = 'Edited since the last run · press Run (Ctrl+Enter)';
  else if (result) msg = result.ok ? `Compiled · 8 phases · ${ms(total)}` : `${result.failedAt ?? 'error'} error${errs > 1 ? 's' : ''}`;
  return (
    <footer className={clsx('statusbar', bad && !stale && 'bad', offline && 'off', stale && !offline && 'stale')} role="status" data-stale={String(stale)}>
      <span className="sbtn" style={{ cursor: 'default' }}><Icon n={offline || stale ? 'alert' : bad ? 'x' : 'check'} size={13} />{compiling && !offline ? 'Compiling…' : msg}</span>
      <button className="sbtn" onClick={onProblems} title="Show problems"><Icon n="x" size={12} />{errs}<Icon n="alert" size={12} />{warns}</button>
      <div className="spacer" />
      <span className="sbtn" style={{ cursor: 'default' }} title="Your switches (Settings panel)">{knobsText}</span>
      <span className="sbtn" style={{ cursor: 'default' }}>Ln {line}, Col {col}{sel ? ` (${sel} selected)` : ''}</span>
      <span className="sbtn" style={{ cursor: 'default' }}>{fileName}</span>
      <span className="sbtn" style={{ cursor: 'default' }}>Waqt · UTF-8 · {theme}</span>
    </footer>
  );
}

export function CommandPalette({ commands, onClose }: { commands: Command[]; onClose(): void }) {
  const [q, setQ] = useState(''); const [sel, setSel] = useState(0);
  const input = useRef<HTMLInputElement>(null);
  useEffect(() => { input.current?.focus(); }, []);
  const list = useMemo(() => {
    const t = q.trim().toLowerCase(); if (!t) return commands;
    const parts = t.split(/\s+/);
    return commands.filter(c => { const s = (c.group + ' ' + c.title).toLowerCase(); return parts.every(p => s.includes(p)); });
  }, [q, commands]);
  useEffect(() => { setSel(0); }, [q]);
  useEffect(() => { const el = document.querySelector('.pitem.sel') as HTMLElement | null; const box = document.querySelector('.plist2') as HTMLElement | null; if (el && box) { if (el.offsetTop < box.scrollTop) box.scrollTop = el.offsetTop - 6; else if (el.offsetTop + el.offsetHeight > box.scrollTop + box.clientHeight) box.scrollTop = el.offsetTop + el.offsetHeight - box.clientHeight + 6; } }, [sel]);
  const run = (c?: Command) => { if (!c) return; onClose(); setTimeout(() => c.run(), 0); };
  return (
    <div className="scrim" onMouseDown={onClose}>
      <div className="palette" onMouseDown={e => e.stopPropagation()} role="dialog" aria-label="Command palette">
        <input ref={input} value={q} placeholder="Type a command, a view or an example…" onChange={e => setQ(e.target.value)} aria-label="Search commands"
          onKeyDown={e => {
            if (e.key === 'ArrowDown') { e.preventDefault(); setSel(s => Math.min(list.length - 1, s + 1)); }
            else if (e.key === 'ArrowUp') { e.preventDefault(); setSel(s => Math.max(0, s - 1)); }
            else if (e.key === 'Enter') { e.preventDefault(); run(list[sel]); }
            else if (e.key === 'Escape') { e.preventDefault(); onClose(); }
          }} />
        <div className="plist2" role="listbox">
          {list.length === 0 && <div className="empty">No command matches “{q}”.</div>}
          {list.map((c, i) => (
            <div key={c.id} role="option" aria-selected={i === sel} className={clsx('pitem', i === sel && 'sel')} onMouseEnter={() => setSel(i)} onClick={() => run(c)}>
              <span className="grp">{c.group}</span><span>{c.title}</span>{c.kbd && <span className="kbd">{c.kbd}</span>}
            </div>
          ))}
        </div>
      </div>
    </div>
  );
}

export function Toasts({ items }: { items: { id: number; msg: string }[] }) {
  return <div className="toasts" aria-live="polite">{items.map(t => <div key={t.id} className="toast">{t.msg}</div>)}</div>;
}
