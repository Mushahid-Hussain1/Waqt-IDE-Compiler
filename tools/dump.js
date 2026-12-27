// node dump.js corpus.jsonl  -> canonical dump of the JS compiler (for differential testing against Java)
const AG = require('/home/claude/work/waqt/t_load.js');
const fs = require('fs');
const lines = fs.readFileSync(process.argv[2], 'utf8').split('\n').filter(l => l.length);
const e = s => String(s).replace(/\\/g, '\\\\').replace(/\n/g, '\\n').replace(/\r/g, '\\r');
const out = [];
lines.forEach((l, idx) => {
  const src = JSON.parse(l);
  out.push('#' + idx);
  let r;
  try { r = AG.compile(src); } catch (ex) { out.push('CRASH ' + ex.message); return; }
  out.push('ok=' + r.ok + ' failedAt=' + (r.failedAt || ''));
  r.lex.tokens.forEach(t => out.push('K ' + [t.kind, e(t.lexeme), t.line, t.col, t.start, t.end, t.cat, t.value && t.value.minutes !== undefined ? t.value.minutes : '', t.value && t.value.bad ? e(t.value.bad) : ''].join('|')));
  r.parse.steps.forEach(s => {
    const a = s.act; const d = a.t === 'match' ? a.tok.kind + '@' + a.tok.start : a.t === 'expand' ? a.prod : a.t === 'error' ? e(a.msg) : a.t === 'skip' ? a.count : '';
    out.push('A ' + [s.n, s.pos, s.la, a.t, d, s.stack.join(' ')].join('|'));
  });
  r.parse.errors.forEach(p => out.push('E ' + [p.line, p.col, p.len, e(p.msg), (p.expected || []).join(',')].join('|')));
  r.problems.forEach(p => out.push('P ' + [p.phase, p.line, p.col, p.len, e(p.msg)].join('|')));
  r.warnings.forEach(w => out.push('W ' + w.line + '|' + e(w.msg)));
  if (r.sem) { r.sem.subjects.forEach(s => out.push('J ' + [e(s.name), s.classes, s.minutes, s.days.join(','), s.rooms.map(e).join(','), s.teachers.map(e).join(','), s.line].join('|')));
    r.sem.slots.forEach(s => out.push('Q ' + [s.id, e(s.subject), s.day, s.start, s.end, e(s.room), e(s.teacher), s.line, s.duplicateOf || '', s.written].join('|')));
    out.push('C ' + r.sem.clashes.length); }
  if (r.astTree) { const w = (n, d) => { out.push('N ' + d + ' ' + n.label + ' ' + e(n.sub || '')); n.children.forEach(c => w(c, d + 1)); }; w(r.astTree, 0); }
  if (r.tac) r.tac.forEach(i => out.push('T ' + e(AG.tacText(i))));
  if (r.opt) { r.opt.code.forEach(i => out.push('O ' + e(AG.tacText(i)))); r.opt.log.forEach(g => out.push('L ' + [g.kind, e(g.text), g.line].join('|'))); }
  if (r.stack) r.stack.forEach(i => out.push('S ' + e(AG.stackText(i))));
  if (r.run) { r.run.output.forEach(o => out.push('R ' + [o.kind, e(o.text), o.line].join('|')));
    r.run.timetable.forEach(m => out.push('M ' + [e(m.subject), m.day, m.start, m.end, e(m.room), e(m.teacher)].join('|'))); out.push('steps ' + r.run.steps); }
});
process.stdout.write(out.join('\n') + '\n');
