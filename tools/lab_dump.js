const AG = require('/home/claude/work/waqt/t_load.js');
const P = [
 ['wdraft','Program',AG.DRAFT_TEXT,'id day time - time ;'],['waqt','Program',AG.GRAMMAR_TEXT,'id day time - time room id ; free day ; clash ;'],
 ['wtime','TimeRange','TimeRange -> time - time | time to time','time to time'],['amb','E','E -> E + E | E * E | ( E ) | id','id + id * id'],
 ['lay','E','E -> E + T | T\nT -> T * F | F\nF -> ( E ) | id','id + id * id'],['else','S','S -> if E then S | if E then S else S | a\nE -> b','if b then if b then a else a'],
 ['ind','S','S -> A a | b\nA -> A c | S d | eps','b a'],['ll1','S','S -> ( S ) S | eps','( ( ) ) ( )'],
 ['bad','S','S -> a b','a b a'],['empty','S','','x']];
const e = s => String(s).replace(/\\/g, '\\\\').replace(/\n/g, '\\n');
const out = [];
function mdl(tag, m) {
  if (m.empty) { out.push(tag + ' EMPTY ' + m.errors.map(x => x.line + ':' + e(x.msg)).join(';')); return; }
  out.push(tag + ' M ' + [m.prods.length, m.nts.join(','), m.terms.join(','), m.stats.cells, m.isLL1].join('|'));
  m.prods.forEach(p => out.push(tag + ' P ' + p.id + ' ' + e(p.lhs) + ' -> ' + p.rhs.join(' ') + ' | ' + (p.director || []).join(',')));
  m.nts.forEach(n => out.push(tag + ' F ' + n + ' ' + [...m.first.get(n)].join(',') + ' / ' + [...m.follow.get(n)].join(',') + ' / ' + m.nullable.has(n)));
  m.conflicts.forEach(c => out.push(tag + ' X ' + c.nt + ' ' + c.term + ' ' + c.prods.join(',')));
  m.leftRec.forEach(x => out.push(tag + ' L ' + x.nt + ' ' + x.cycle.join('>') + ' ' + x.immediate));
  m.prefixIssues.forEach(x => out.push(tag + ' Q ' + x.nt + ' ' + x.symbol + ' ' + x.prods.join(',')));
}
for (const [id, st, text, sample] of P) {
  const m = AG.buildModel(text, st || undefined); mdl(id, m); if (m.empty) continue;
  const lr = AG.removeLeftRecursion(m); out.push(id + ' LR ' + lr.log.map(e).join(' ## ') + ' ## ' + e(lr.text));
  const lf = AG.leftFactor(m); out.push(id + ' LF ' + lf.log.map(e).join(' ## ') + ' ## ' + e(lf.text));
  mdl(id + '.lr', AG.buildModel(lr.text, st)); mdl(id + '.lf', AG.buildModel(lf.text, st));
  const a = AG.ambiguityCheck(m, { maxLen: 9, maxForms: 120000, maxLevels: 60 });
  out.push(id + ' AMB ' + [a.strings, a.maxLen, a.truncated, a.witness ? e(a.witness.text) + '#' + a.witness.trees : 'none'].join('|'));
  if (a.witness) a.witness.derivations.forEach(d => out.push(id + ' DER ' + e(d.join(' => '))));
  if (!m.leftRec.length) {
    const toks = sample.trim().split(/\s+/).filter(Boolean).map((k, i) => ({ kind: k, lexeme: k, line: 1, col: i + 1 })); toks.push({ kind: '$', lexeme: '', line: 1, col: toks.length + 1 });
    const res = AG.parseLL1(m, toks, { recover: false, describe: t => (t.kind === '$' ? 'end of input' : `'${t.kind}'`) });
    out.push(id + ' PARSE ' + res.accepted + ' ' + res.errors.map(x => e(x.msg)).join(';'));
    res.steps.forEach(s => out.push(id + ' S ' + [s.n, s.pos, s.la, s.act.t, s.act.t === 'expand' ? s.act.prod : s.act.t === 'error' ? e(s.act.msg) : '', s.stack.join(' ')].join('|')));
    const w = (n, d) => { out.push(id + ' N ' + d + ' ' + n.sym); n.children.forEach(c => w(c, d + 1)); }; w(res.root, 0);
  }
}
console.log(out.join('\n'));
