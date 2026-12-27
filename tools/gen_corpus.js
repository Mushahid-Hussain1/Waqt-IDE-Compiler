// node gen_corpus.js [seed] [count] > corpus.jsonl
const AG = require('/home/claude/work/waqt/t_load.js');
let a = parseInt(process.argv[2] || '7', 10); const COUNT = parseInt(process.argv[3] || '20000', 10);
const R = () => { a |= 0; a = a + 0x6D2B79F5 | 0; let t = Math.imul(a ^ a >>> 15, 1 | a); t = t + Math.imul(t ^ t >>> 7, 61 | t) ^ t; return ((t ^ t >>> 14) >>> 0) / 4294967296; };
const ri = (x, y) => x + Math.floor(R() * (y - x + 1)); const pick = arr => arr[Math.floor(R() * arr.length)];
const out = []; const add = s => out.push(JSON.stringify(s));
AG.TESTS.forEach(t => add(t.src)); AG.EXAMPLES.forEach(e => add(e.code));
const subjects = ['Math', 'Physics', 'Chem', 'Bio', 'CS_402', '"Data Structures"', '"free"', 'Algebra', 'MATH', 'math', 'Zoology', 'A', 'b', 'B', '"a b"', '"Ünï"', 'Compilers'];
const days = ['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun', 'Monday', 'tuesday', 'WED', 'Thurs', 'Weds', 'sunday'];
const times = () => { const f = () => { const h = ri(0, 24), m = pick([0, 0, 0, 15, 30, 45, 5, 59]); const k = ri(0, 6); if (k === 0) return '' + h; if (k === 1) return h + ':' + String(m).padStart(2, '0'); if (k === 2) return (ri(1, 12)) + pick(['am', 'pm', 'AM', 'PM']); if (k === 3) return (ri(1, 12)) + ':' + String(m).padStart(2, '0') + pick(['am', 'pm']); return h + ':' + String(m).padStart(2, '0'); };
  return f() + pick([' - ', '-', ' to ', ' TO ', '–', ' — ']) + f(); };
const rooms = ['A1', 'a1', 'B2', '"Lab 1"', 'X', '101', '"101"'], teachers = ['Ali', 'ali', 'Sara', '"Dr Ali"', 'T'];
function attr() { const k = ri(0, 4); return k === 0 ? pick(subjects) : k === 1 ? pick(days) : k === 2 ? times() : k === 3 ? 'room ' + pick(rooms) : 'by ' + pick(teachers); }
function stmt() {
  const k = ri(0, 9);
  if (k === 0) return 'free ' + pick(days) + ';'; if (k === 1) return 'clash;';
  let at = [pick(subjects), pick(days), times()]; if (R() < .5) at.push('room ' + pick(rooms)); if (R() < .4) at.push('by ' + pick(teachers));
  if (R() < .08) at.push(attr()); if (R() < .05) at.splice(ri(0, at.length - 1), 1);
  for (let i = at.length - 1; i > 0; i--) { const j = ri(0, i); [at[i], at[j]] = [at[j], at[i]]; }
  return at.join(pick([' ', ' ', '  ', '\n', '\t'])) + pick([';', ';', ';', ' ;', ';  // c']);
}
function program() { const n = ri(0, 12); const s = []; for (let i = 0; i < n; i++) s.push(stmt()); return s.join(pick(['\n', ' ', '\r\n', '\n\n'])); }
const alphabet = ['Math', 'Mon', '9', '10', '9:30', '9:5', '9am', '2pm', '-', 'to', ';', 'free', 'clash', 'room', 'by', '"x"', '"', '$', '@', '//', '/*', '*/', '\n', ' ', 'Tue', '25', '12am', '12pm', '0am', '24:00', '24:01', '99999', '123456789012345678', '9abc', '–', ',', '.', '(', ')', 'ß', 'É', 'é', ' ', '\r', '﻿'];
function mutate(s) {
  let r = s; const k = ri(1, 3);
  for (let i = 0; i < k; i++) {
    const t = ri(0, 4), p = ri(0, r.length);
    if (t === 0 && r.length) r = r.slice(0, p) + r.slice(p + ri(1, 3));
    else if (t === 1) r = r.slice(0, p) + pick(alphabet) + r.slice(p);
    else if (t === 2 && r.length) r = r.slice(0, p) + pick(alphabet) + r.slice(p + 1);
    else if (t === 3) r = r.slice(0, p) + ' ' + pick(alphabet) + ' ' + r.slice(p);
    else r = r.slice(0, p) + ';' + r.slice(p);
  }
  return r;
}
function garbage() { const n = ri(0, 30); let s = ''; for (let i = 0; i < n; i++) s += pick(alphabet) + pick([' ', '', ' ']); return s; }
while (out.length < COUNT) { const k = R(); if (k < .35) add(program()); else if (k < .8) add(mutate(program())); else if (k < .93) add(garbage()); else add(mutate(mutate(program()))); }
process.stdout.write(out.join('\n') + '\n');
