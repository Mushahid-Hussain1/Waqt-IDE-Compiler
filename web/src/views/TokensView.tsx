import { useApp } from '../ctx';
import { clsx, hhmm, nameRole } from '../util';
import { Empty, Lead, Stat, inFocus, tokClass, tokText } from './common';

export function TokensView() {
  const { result, focus, gotoRange, gotoLine } = useApp();
  if (result?.limit) return <div className="view"><Empty title="Program too large for the browser">{result.limit}</Empty></div>;
  if (result?.internalError) return <div className="view"><Empty title="Internal error">{result.internalError}</Empty></div>;
  if (!result) return <div className="view"><Empty title="No tokens yet">Type a program in the editor.</Empty></div>;
  const toks = result.tokens; const bad = result.problems.filter(p => p.phase === 'lexical').length;
  const role = (i: number) => nameRole(toks, i);
  return (
    <div className="view" data-testid="view-tokens">
      <Lead title="Lexer: characters → tokens">The Lexer reads the text left to right and cuts it into tokens. Comments and spaces are thrown away here, so the parser never sees them. Click a row to jump to it in the editor.</Lead>
      <div className="cards">
        <Stat v={toks.filter(t => t.kind !== '$').length} l="tokens" /><Stat v={result.analyzer.names} l="distinct names" /><Stat v={result.comments.length} l="comments skipped" />
        <Stat v={bad} l="lexical errors" tone={bad ? 'err' : 'ok'} />
      </div>
      <div className="tablebox" style={{ marginTop: 10 }}>
        <table className="t" data-testid="token-table">
          <thead><tr><th style={{ width: 40 }}>#</th><th>Lexeme</th><th>Token kind</th><th>Category</th><th>Meaning</th><th style={{ width: 70 }}>Line:Col</th></tr></thead>
          <tbody>
            {toks.map(t => (
              <tr key={t.i} className={clsx('row', inFocus(focus, t.line, t.start, t.end) && 'hl')} onClick={() => t.kind === '$' ? gotoLine(t.line, 'tokens') : gotoRange(t.start, t.end, t.line, 'tokens')}>
                <td className="faint mono">{t.i}</td>
                <td><span className={clsx('chip mono', tokClass(t))}>{tokText(t)}</span></td>
                <td className="mono">{t.kind}</td>
                <td className="muted">{t.cat}</td>
                <td>
                  {t.time && (t.time.bad ? <span className="chip err">{t.time.bad}</span> : <span>→ <b className="mono">{hhmm(t.time.minutes ?? 0)}</b> <span className="muted">({t.time.minutes} min{t.time.ap ? ', ' + t.time.ap : ', 24-hour'})</span></span>)}
                  {t.day && <span>→ <b>{t.day.name}</b></span>}
                  {t.str !== undefined && <span className="muted">name: <span className="mono">{t.str}</span></span>}
                  {t.kind === 'id' && <span className={clsx('muted', 'role-' + role(t.i))}>{role(t.i) === 'room' ? 'room name' : role(t.i) === 'teacher' ? 'teacher name' : 'subject name'}</span>}
                  {t.kind === '$' && <span className="muted">end of input</span>}
                </td>
                <td className="mono muted">{t.line}:{t.col}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      {result.comments.length > 0 && <>
        <h3 className="v-title" style={{ marginTop: 18, fontSize: 14 }}>Comments the lexer skipped</h3>
        <div className="cards">{result.comments.map((c, i) => <button key={i} className="chip mono" style={{ cursor: 'pointer', border: 0 }} onClick={() => gotoRange(c[0], c[1], c[2], 'tokens')}>line {c[2]}</button>)}</div>
      </>}
    </div>
  );
}
