"""Monarch (instant colouring) must classify every token exactly like the Java lexer.  usage: python3 monarch_test.py [url] [count]"""
import sys, json, time, random, os
import os
HERE = os.path.dirname(os.path.abspath(__file__)); ROOT = os.path.abspath(os.path.join(HERE, '..', '..'))
sys.argv = sys.argv[:1] + [sys.argv[1] if len(sys.argv) > 1 else 'http://127.0.0.1:8766/']
N = int(sys.argv[2]) if len(sys.argv) > 2 else 3000
exec(open(os.path.join(HERE, 'browser_tests.py')).read().split("with sync_playwright() as p:")[0])
random.seed(7)
texts = []
for f in [os.path.join(ROOT, 'tools', 'corpus.jsonl'), os.path.join(ROOT, 'tools', 'corpus2.jsonl')]:
    lines = open(f, encoding='utf-8').read().split('\n')
    random.shuffle(lines)
    for l in lines[:N // 2]:
        if not l.strip(): continue
        t = json.loads(l)
        if any(c in t for c in '\r  \u0085\u000b\u000c'): continue
        texts.append(t)
import glob
for f in sorted(glob.glob(os.path.join(ROOT, 'hard_tests', '*.waqt'))):
    t = open(f, encoding='utf-8').read()
    if not any(c in t for c in '\r  '): texts.append(t)
JS = '''async (texts) => {
  const KW = new Set(['free','clash','room','by','to']); const out = {n:0, cleanProgs:0, tokensChecked:0, mism:[], lexNoInvalid:0, lexProgs:0, cleanWithInvalid:[]};
  for (const text of texts) {
    const r = await (await fetch('api/compile?recover=1&fold=1&propagate=1&dead=1&duplicate=1&ws=480&we=1080', {method:'POST', body:text})).json();
    if (r.limit) continue; out.n++;
    const starts = [0]; const re = /\\r\\n|\\r|\\n/g; let m; while ((m = re.exec(text))) starts.push(m.index + m[0].length);
    const mt = window.__waqt.tokenize(text);
    const typeAt = (pos) => { let L = 0; for (let i = 0; i < starts.length; i++) if (starts[i] <= pos) L = i; const col = pos - starts[L]; const toks = mt[L] ? mt[L].tokens : []; let ty = null; for (const t of toks) if (t.offset <= col) ty = t.type.replace(/\\.waqt$/, ''); return ty; };
    const hasInvalid = mt.some(l => l.tokens.some(t => t.type.startsWith('invalid')));
    const lexBad = r.problems.some(p => p.phase === 'lexical');
    if (lexBad) { out.lexProgs++; if (hasInvalid || r.tokens.some(t => t.time && t.time.bad)) out.lexNoInvalid++; continue; }
    out.cleanProgs++;
    if (hasInvalid) { out.cleanWithInvalid.push(text.slice(0, 120)); }
    let prev = null;
    for (const t of r.tokens) {
      if (t.kind === '$') break;
      const role = prev && prev.kind === 'room' ? 'room' : prev && prev.kind === 'by' ? 'teacher' : 'subject';
      let want;
      if (KW.has(t.kind)) want = 'keyword'; else if (t.kind === 'day') want = 'type.day'; else if (t.kind === 'time') want = 'number.time';
      else if (t.kind === 'id') want = 'identifier.' + role; else if (t.kind === 'str') want = 'string.' + role; else if (t.kind === '-') want = 'delimiter.sep'; else if (t.kind === ';') want = 'delimiter.end'; else want = '?' + t.kind;
      const got = typeAt(t.start); out.tokensChecked++;
      if (got !== want && out.mism.length < 25) out.mism.push({text: text.slice(0, 100), lexeme: t.lexeme, kind: t.kind, want, got});
      prev = t;
    }
  }
  return out;
}'''
with sync_playwright() as p:
    b = p.chromium.launch(executable_path=CHROME, args=['--no-sandbox'])
    pg = fresh(b)
    t0 = time.time(); res = pg.evaluate(JS, texts)
    print(f"{res['n']} programs ({res['cleanProgs']} lex-clean), {res['tokensChecked']} tokens compared, {len(res['mism'])} mismatches, {time.time()-t0:.0f}s")
    print(f"lexical-error programs: {res['lexProgs']}, flagged invalid by Monarch (or bad time token): {res['lexNoInvalid']}")
    print('clean programs wrongly marked invalid:', len(res['cleanWithInvalid']))
    for m in res['mism'][:12]: print('MISMATCH', m)
    for m in res['cleanWithInvalid'][:5]: print('INVALID-ON-CLEAN', repr(m))
    b.close()
sys.exit(0 if not res['mism'] and not res['cleanWithInvalid'] else 1)
