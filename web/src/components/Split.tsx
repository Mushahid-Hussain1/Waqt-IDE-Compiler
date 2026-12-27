import { useCallback, useEffect, useRef, useState, type ReactNode } from 'react';
import { clsx } from '../util';

interface Props {
  dir: 'h' | 'v';              // h: side by side, v: stacked
  first: ReactNode; second: ReactNode;
  /** size of the first pane: a ratio 0..1 of the container */
  ratio: number; onRatio(r: number): void;
  min?: number;                // minimum pixel size of each pane
  collapsedFirst?: boolean; collapsedSecond?: boolean;
  defaultRatio?: number;
}
export function Split({ dir, first, second, ratio, onRatio, min = 160, collapsedFirst, collapsedSecond, defaultRatio }: Props) {
  const box = useRef<HTMLDivElement>(null);
  const [drag, setDrag] = useState(false);
  const start = useCallback((e: React.PointerEvent) => {
    e.preventDefault(); (e.target as HTMLElement).setPointerCapture(e.pointerId); setDrag(true);
  }, []);
  const move = useCallback((e: React.PointerEvent) => {
    if (!drag || !box.current) return;
    const r = box.current.getBoundingClientRect();
    const size = dir === 'h' ? r.width : r.height; const pos = dir === 'h' ? e.clientX - r.left : e.clientY - r.top;
    const lo = Math.min(0.5, min / size), hi = Math.max(0.5, 1 - min / size);
    onRatio(Math.max(lo, Math.min(hi, pos / size)));
  }, [drag, dir, min, onRatio]);
  useEffect(() => { document.body.style.cursor = drag ? (dir === 'h' ? 'col-resize' : 'row-resize') : ''; return () => { document.body.style.cursor = ''; }; }, [drag, dir]);
  const h = dir === 'h';
  const fs: React.CSSProperties = collapsedFirst ? { display: 'none' } : collapsedSecond ? { flex: 1 } : { flex: `0 0 ${ratio * 100}%` };
  const ss: React.CSSProperties = collapsedSecond ? { display: 'none' } : { flex: 1 };
  return (
    <div ref={box} style={{ display: 'flex', flexDirection: h ? 'row' : 'column', flex: 1, minWidth: 0, minHeight: 0 }}>
      <div className="pane" style={fs}>{first}</div>
      {!collapsedFirst && !collapsedSecond && (
        <div className={clsx('splitter', dir, drag && 'drag')} onPointerDown={start} onPointerMove={move} onPointerUp={() => setDrag(false)}
          onDoubleClick={() => defaultRatio !== undefined && onRatio(defaultRatio)} role="separator" aria-orientation={h ? 'vertical' : 'horizontal'} title="Drag to resize · double-click to reset" />
      )}
      <div className="pane" style={ss}>{second}</div>
    </div>
  );
}
