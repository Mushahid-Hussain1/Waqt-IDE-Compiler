import { useEffect, useMemo, useRef, useState } from 'react';
import { useApp } from '../ctx';
import { Icon } from '../icons';
import { clsx } from '../util';
import type { PNode, TNode } from '../types';
import { Empty, Player } from './common';

interface L { key: string; label: string; sub: string; x: number; y: number; w: number; cls: string; tok?: number; line?: number; children: L[]; pending: boolean; id?: number }

const CH = 7.4;
function measure(label: string, sub: string) { return Math.max(46, Math.max(label.length, sub.length * 0.9) * CH + 20); }

/** simple tidy-tree layout: leaves get consecutive x slots, parents are centred over children */
function layout(root: L): { w: number; h: number } {
  let cursor = 0; let maxD = 0; const GAP = 14, LV = 74;
  const go = (n: L, d: number) => {
    maxD = Math.max(maxD, d); n.y = d * LV + 30;
    if (n.children.length === 0) { n.x = cursor + n.w / 2; cursor += n.w + GAP; return; }
    n.children.forEach(c => go(c, d + 1));
    const a = n.children[0], b = n.children[n.children.length - 1]; n.x = (a.x + b.x) / 2;
  };
  // iterative guard: depth of the parse tree for a right-recursive list is large, recursion is still fine below ~5000 levels
  go(root, 0);
  return { w: Math.max(cursor, 200) + 40, h: (maxD + 1) * LV + 50 };
}

function buildParse(n: PNode, step: number, tokLine: (i: number) => number | undefined): L {
  // a node is "done" once the parser step that expanded or matched it has happened; its children appear at that moment
  const done = n.step !== undefined && n.step <= step;
  const l: L = {
    key: 'p' + n.id, id: n.id, label: n.eps ? 'ε' : n.end ? '$' : n.sym, sub: n.prod && done ? `prod ${n.prod}` : '', x: 0, y: 0, w: 0, children: [], pending: !done,
    cls: n.err ? 'err' : n.eps ? 'eps' : n.term || n.end ? 'tm' : 'nt', tok: done ? n.tok : undefined, line: done && n.tok !== undefined ? tokLine(n.tok) : undefined,
  };
  if (done) l.children = (n.ch ?? []).map(c => buildParse(c, step, tokLine));
  l.w = measure(l.label, l.sub);
  return l;
}
function buildAst(n: TNode, p: string): L {
  const l: L = { key: p, label: n.label, sub: n.sub, x: 0, y: 0, w: 0, cls: !n.ch || n.ch.length === 0 ? 'astleaf' : 'ast', children: [], pending: false };
  l.children = (n.ch ?? []).map((c, i) => buildAst(c, p + '.' + i)); l.w = measure(l.label, l.sub); return l;
}

export function TreeView() {
  const { result, treeAst, setTreeAst, pstep, setPstep, gotoRange, gotoLine, focus } = useApp();
  const [view, setView] = useState({ x: 0, y: 0, k: 1 }); const box = useRef<HTMLDivElement>(null);
  const drag = useRef<{ x: number; y: number; vx: number; vy: number } | null>(null);
  const total = result?.parse.steps.length ?? 0;
  const toks = result?.tokens ?? [];
  const built = useMemo(() => {
    if (!result) return null;
    const root = treeAst ? (result.ast ? buildAst(result.ast, 'a') : null) : (result.parse.root ? buildParse(result.parse.root, pstep, i => toks[i]?.line) : null);
    if (!root) return null; const size = layout(root); return { root, size };
  }, [result, treeAst, pstep, toks]);
  const fit = () => {
    const b = box.current; if (!b || !built) return; const r = b.getBoundingClientRect();
    const fitK = Math.min(1.2, Math.min((r.width - 40) / built.size.w, (r.height - 40) / built.size.h));
    const k = Math.max(fitK, 0.5);   // never smaller than readable: a big tree is panned, not shrunk to dots
    const rootX = built.root.x * k;
    setView({ k, x: fitK >= 0.5 ? (r.width - built.size.w * k) / 2 : r.width / 2 - rootX, y: 16 });
  };
  const sig = built ? `${treeAst}-${built.size.w}-${built.size.h}` : '';
  useEffect(() => { fit(); /* eslint-disable-next-line */ }, [treeAst, result?.parse.root?.id, built?.size.w === undefined]);
  const onWheel = (e: React.WheelEvent) => {
    const b = box.current; if (!b) return; const r = b.getBoundingClientRect(); const mx = e.clientX - r.left, my = e.clientY - r.top;
    const f = e.deltaY < 0 ? 1.12 : 1 / 1.12; const k = Math.max(0.15, Math.min(3, view.k * f));
    setView(v => ({ k, x: mx - (mx - v.x) * (k / v.k), y: my - (my - v.y) * (k / v.k) }));
  };
  const nodes: L[] = []; const edges: [L, L][] = [];
  const walk = (n: L) => { nodes.push(n); n.children.forEach(c => { edges.push([n, c]); walk(c); }); };
  if (built) walk(built.root);
  if (!result || result.limit || result.internalError) return <div className="view"><Empty title="No tree yet">Type a program in the editor.</Empty></div>;
  const tooBig = !treeAst && !result.parse.root;
  return (
    <div className="view flush" data-testid="view-tree">
      <div className="toolbar">
        <div className="seg"><button className={clsx(!treeAst && 'on')} onClick={() => setTreeAst(false)} data-testid="tree-parse">Parse tree</button><button className={clsx(treeAst && 'on')} onClick={() => setTreeAst(true)} disabled={!result.ast} data-testid="tree-ast">AST</button></div>
        <span className="muted" style={{ flex: 1 }}>{treeAst ? 'The AST keeps only what the next phases need.' : 'Concrete tree: every grammar symbol, exactly as the parser built it.'}</span>
        {nodes.length > 0 && <span className="mono muted" data-testid="tree-count">{nodes.length} nodes</span>}
      </div>
      {!treeAst && total > 0 && <Player step={pstep} total={total} set={setPstep} label="Step" testid="tplayer" />}
      <div className="treewrap" ref={box} onWheel={onWheel}
        onPointerDown={e => { if ((e.target as HTMLElement).closest('.tn')) return; drag.current = { x: e.clientX, y: e.clientY, vx: view.x, vy: view.y }; (e.currentTarget as HTMLElement).setPointerCapture(e.pointerId); }}
        onPointerMove={e => { const d = drag.current; if (d) setView(v => ({ ...v, x: d.vx + e.clientX - d.x, y: d.vy + e.clientY - d.y })); }}
        onPointerUp={() => { drag.current = null; }} data-testid="treewrap">
        {tooBig && <div className="empty"><b>The parse tree is too large to draw</b>Use the AST, or a shorter program.</div>}
        {!built && !tooBig && <div className="empty"><b>{treeAst ? 'No AST: the program has errors' : 'Nothing to draw'}</b>{treeAst ? 'The AST is only built when parsing succeeds.' : 'The parser produced no tree.'}</div>}
        {built && (
          <svg role="img" aria-label={treeAst ? 'Abstract syntax tree' : 'Parse tree'}>
            <g transform={`translate(${view.x} ${view.y}) scale(${view.k})`}>
              {edges.map(([a, b], i) => <path key={i} className={clsx('edge', b.pending && 'pending')} d={`M${a.x},${a.y + 20} C${a.x},${a.y + 46} ${b.x},${b.y - 26} ${b.x},${b.y - 20}`} />)}
              {nodes.map(n => {
                const hl = (n.line !== undefined && focus?.line === n.line && n.tok !== undefined);
                return (
                  <g key={n.key} className={clsx('tn', n.cls, n.pending && 'pending', hl && 'hl')} transform={`translate(${n.x - n.w / 2} ${n.y - 20})`} data-sym={n.label}
                    onClick={() => { if (n.tok !== undefined && toks[n.tok]) { const t = toks[n.tok]; t.kind === '$' ? gotoLine(t.line, 'tree') : gotoRange(t.start, t.end, t.line, 'tree'); } }}>
                    <title>{n.sub ? `${n.label} · ${n.sub}` : n.label}</title>
                    <rect width={n.w} height={40} rx={8} />
                    <text x={n.w / 2} y={n.sub ? 17 : 25}>{n.label}</text>
                    {n.sub && <text className="sub" x={n.w / 2} y={31}>{n.sub}</text>}
                  </g>
                );
              })}
            </g>
          </svg>
        )}
        <div className="tree-hud">
          <button className="icon-btn" onClick={() => setView(v => ({ ...v, k: Math.min(3, v.k * 1.2) }))} aria-label="Zoom in"><Icon n="plus" size={15} /></button>
          <button className="icon-btn" onClick={() => setView(v => ({ ...v, k: Math.max(.15, v.k / 1.2) }))} aria-label="Zoom out"><Icon n="minus" size={15} /></button>
          <button className="icon-btn" onClick={fit} aria-label="Fit to view" title="Fit the whole tree"><Icon n="fit" size={15} /></button>
        </div>
        <span style={{ display: 'none' }}>{sig}</span>
      </div>
    </div>
  );
}
