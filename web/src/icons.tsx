import type { CSSProperties } from 'react';

const P: Record<string, string> = {
  files: 'M14 3H7a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2V8z M14 3v5h5',
  book: 'M4 5a2 2 0 0 1 2-2h13v16H6a2 2 0 0 0-2 2z M4 19V5 M9 7h6',
  sliders: 'M4 6h10 M18 6h2 M4 12h4 M12 12h8 M4 18h12 M20 18h0 M14 4v4 M8 10v4 M16 16v4',
  play: 'M7 4.5v15l12-7.5z', pause: 'M8 5v14 M16 5v14', next: 'M6 5l10 7-10 7z M18 5v14', prev: 'M18 5L8 12l10 7z M6 5v14', restart: 'M3 12a9 9 0 1 0 3-6.7 M3 4v5h5',
  x: 'M6 6l12 12 M18 6L6 18', plus: 'M12 5v14 M5 12h14', search: 'M11 4a7 7 0 1 0 0 14 7 7 0 0 0 0-14z M20 20l-4-4',
  sun: 'M12 8a4 4 0 1 0 0 8 4 4 0 0 0 0-8z M12 2v2 M12 20v2 M2 12h2 M20 12h2 M5 5l1.5 1.5 M17.5 17.5L19 19 M5 19l1.5-1.5 M17.5 6.5L19 5',
  moon: 'M20 14.5A8.5 8.5 0 1 1 9.5 4a7 7 0 0 0 10.5 10.5z', monitor: 'M3 5h18v11H3z M8 20h8 M12 16v4',
  download: 'M12 4v11 M7 11l5 5 5-5 M5 20h14', upload: 'M12 16V5 M7 9l5-5 5 5 M5 20h14', save: 'M5 3h11l4 4v14H5z M8 3v6h8 M8 21v-7h8v7',
  check: 'M5 12.5l4.5 4.5L19 7', alert: 'M12 3l10 18H2z M12 10v5 M12 18h0', info: 'M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18z M12 11v5 M12 8h0',
  chevR: 'M9 6l6 6-6 6', chevD: 'M6 9l6 6 6-6', tokens: 'M4 7h6v4H4z M14 7h6v4h-6z M4 15h6v4H4z M14 15h3 M20 15h0',
  tree: 'M12 3v5 M12 8H5v5 M12 8h7v5 M5 13v3 M19 13v3 M3 18h4v3H3z M17 18h4v3h-4z M10 3h4v0', stack: 'M3 7l9-4 9 4-9 4z M3 12l9 4 9-4 M3 17l9 4 9-4',
  table: 'M3 5h18v14H3z M3 10h18 M9 5v14', cpu: 'M7 7h10v10H7z M10 3v4 M14 3v4 M10 17v4 M14 17v4 M3 10h4 M3 14h4 M17 10h4 M17 14h4',
  cal: 'M4 6h16v14H4z M4 10h16 M8 3v4 M16 3v4', flask: 'M9 3h6 M10 3v6l-5 9a2 2 0 0 0 2 3h10a2 2 0 0 0 2-3l-5-9V3', code: 'M8 7l-5 5 5 5 M16 7l5 5-5 5 M14 4l-4 16',
  layout: 'M3 5h18v14H3z M12 5v14', layoutL: 'M3 5h18v14H3z M3 15h18', zap: 'M13 2L4 14h7l-1 8 9-12h-7z', gauge: 'M12 14l4-5 M4 18a9 9 0 1 1 16 0',
  file: 'M14 3H7a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2V8z', folder: 'M3 6a2 2 0 0 1 2-2h4l2 2h8a2 2 0 0 1 2 2v9a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z',
  sigma: 'M18 5H6l7 7-7 7h12', bug: 'M9 7a3 3 0 0 1 6 0 M7 12h10 M12 8v13 M5 9l3 2 M19 9l-3 2 M5 17l3-2 M19 17l-3-2 M8 8h8v8a4 4 0 0 1-8 0z',
  lab: 'M10 3v6L4 19a2 2 0 0 0 1.7 3h12.6a2 2 0 0 0 1.7-3L14 9V3 M8 3h8 M7 15h10', list: 'M8 6h12 M8 12h12 M8 18h12 M4 6h0 M4 12h0 M4 18h0',
  maximize: 'M4 9V4h5 M20 9V4h-5 M4 15v5h5 M20 15v5h-5', minus: 'M5 12h14', fit: 'M4 9V4h5 M20 9V4h-5 M4 15v5h5 M20 15v5h-5', term: 'M4 5h16v14H4z M7 9l3 3-3 3 M12 15h5',
  undo: 'M9 14L4 9l5-5 M4 9h10a6 6 0 0 1 0 12h-3', keyboard: 'M3 6h18v12H3z M7 10h0 M11 10h0 M15 10h0 M7 14h10',
};

export function Icon({ n, size = 16, style, stroke = 1.8 }: { n: string; size?: number; style?: CSSProperties; stroke?: number }) {
  const filled = n === 'play';
  return (
    <svg width={size} height={size} viewBox="0 0 24 24" fill={filled ? 'currentColor' : 'none'} stroke="currentColor" strokeWidth={stroke} strokeLinecap="round" strokeLinejoin="round" style={style} aria-hidden="true">
      {(P[n] || '').split(' M').map((d, i) => <path key={i} d={(i === 0 ? '' : 'M') + d} />)}
    </svg>
  );
}

export function LogoMark({ size = 24 }: { size?: number }) {
  return (
    <svg width={size} height={size} viewBox="0 0 32 32" aria-hidden="true">
      <rect width="32" height="32" rx="8" fill="var(--accent)" />
      <circle cx="16" cy="16" r="8" fill="none" stroke="var(--accent-fg)" strokeWidth="2.4" />
      <path d="M16 11v5l3.4 2" fill="none" stroke="var(--accent-fg)" strokeWidth="2.4" strokeLinecap="round" />
    </svg>
  );
}
