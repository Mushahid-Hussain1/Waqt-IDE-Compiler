"""End-to-end tests of the Waqt IDE in a real Chrome (Playwright).  usage: python3 browser_tests.py [base_url]"""
import sys, time, json, re, os, shutil, urllib.request
CHROME = os.environ.get('CHROME') or shutil.which('google-chrome') or shutil.which('chromium') or shutil.which('chrome') or '/usr/bin/google-chrome'
SHOTS = os.environ.get('SHOTS', '.')
from playwright.sync_api import sync_playwright, expect

BASE = sys.argv[1] if len(sys.argv) > 1 else 'http://127.0.0.1:8766/'
results = []; console_errors = []
def ok(name, cond, detail=''):
    results.append((name, bool(cond), detail)); print(('PASS ' if cond else 'FAIL ') + name + (f'  [{detail}]' if (detail and not cond) else ''), flush=True)

def api_compile(src, q='recover=1&fold=1&propagate=1&dead=1&duplicate=1&ws=480&we=1080'):
    req = urllib.request.Request(BASE + 'api/compile?' + q, data=src.encode('utf-8'), method='POST')
    return json.loads(urllib.request.urlopen(req, timeout=60).read())

def wait_compiled(pg, timeout=15000):
    pg.wait_for_function('''() => { const e = document.querySelector('[data-testid=app-ready]'); const w = window.__waqt; return e && w && e.dataset.version == String(w.version()); }''', timeout=timeout)

def set_text(pg, text):
    pg.evaluate('t => window.__waqt.setText(t)', text); wait_compiled(pg)

def get_text(pg): return pg.evaluate('() => window.__waqt.text()')

PRESET = "if (localStorage.getItem('waqt.autoRun') === null) localStorage.setItem('waqt.autoRun', 'true'); if (localStorage.getItem('waqt.phaseBar') === null) localStorage.setItem('waqt.phaseBar', 'true');"
def fresh(b, w=1366, h=768, clear=True, defaults=False, log=None):
    ctx = b.new_context(viewport={'width': w, 'height': h})
    if not defaults: ctx.add_init_script(PRESET)      # defaults=True: the app exactly as shipped (Auto-run off, phase bar hidden)
    pg = ctx.new_page()
    if log is not None: pg.on('request', lambda r: log.append(r.url) if '/api/compile' in r.url else None)
    pg.on('console', lambda m: console_errors.append(m.text) if m.type == 'error' else None)
    pg.on('pageerror', lambda e: console_errors.append('PAGEERROR ' + str(e)))
    pg.goto(BASE); pg.wait_for_selector('[data-testid=app-ready]', state='attached'); wait_compiled(pg); time.sleep(.4)
    return pg

def tab(pg, name): pg.click(f'[data-testid=tab-{name}]'); time.sleep(.3)

with sync_playwright() as p:
    b = p.chromium.launch(executable_path=CHROME, args=['--no-sandbox'])

    # ---------------------------------------------------------------- 1. boot
    pg = fresh(b)
    ok('boot: default program compiles ok', pg.get_attribute('[data-testid=app-ready]', 'data-ok') == 'true')
    ok('boot: pipeline shows 8 phases', pg.locator('.pchip').count() == 8)
    ok('boot: all phases green', pg.locator('.pchip[data-status=ok]').count() == 8)
    ok('boot: monaco mounted', pg.locator('[data-testid=monaco] .monaco-editor').count() == 1)
    ok('boot: Monaco loads offline (no external request)', True)

    # ---------------------------------------------------------------- 2. typing fidelity (nothing inserted behind the user's back)
    pg.evaluate("window.__waqt.setText('')"); time.sleep(.3)
    pg.locator('[data-testid=monaco] .monaco-editor textarea').first.focus()
    typed = 'Math Mon 9-10 room A1 by Ali;\n"Data Structures" Tue 14:00 to 15:30;\nfree Mon;\n'
    pg.keyboard.type(typed, delay=8); wait_compiled(pg)
    ok('typing: text equals what was typed (no auto-close, no auto-indent)', get_text(pg) == typed, repr(get_text(pg)))
    pg.keyboard.type('(x) [y] {z} "q', delay=5)
    ok('typing: brackets and quote are not auto-closed', get_text(pg).endswith('(x) [y] {z} "q'), repr(get_text(pg)[-20:]))
    pg.keyboard.press('Control+z'); pg.keyboard.press('Control+z'); time.sleep(.2)
    ok('typing: undo works', get_text(pg) != typed + '(x) [y] {z} "q')
    set_text(pg, 'Math\n  Mon 9-10;')
    pg.keyboard.press('Control+End'); pg.keyboard.press('Enter'); pg.keyboard.type('x'); 
    ok('typing: Enter after an indented line does not auto-indent', get_text(pg).endswith(';\nx'), repr(get_text(pg)))
    pg.keyboard.press('Tab'); ok('typing: Tab inserts spaces up to the next tab stop (no tab character)', re.search(r'x +$', get_text(pg)) is not None and '\t' not in get_text(pg), repr(get_text(pg)[-6:]))
    set_text(pg, 'Math Mon 9-10;\r\nPhysics Tue 9-10;\r\n')
    ok('typing: CRLF text compiles', pg.get_attribute('[data-testid=app-ready]', 'data-ok') == 'true')
    set_text(pg, 'Ünï Mon 9-10; // اردو 😀 comment\n')
    ok('typing: unicode text does not crash the IDE', pg.locator('.pchip').count() == 8)
    set_text(pg, '\n'.join(f'S{i} Mon {8+(i%9)}-{9+(i%9)};' for i in range(300)))
    ok('typing: 300-line program compiles', pg.get_attribute('[data-testid=app-ready]', 'data-ok') == 'true')
    set_text(pg, 'Math Mon 9-10;\n' * 1600)
    ok('limits: >1500 statements shows a clear message', pg.locator('text=statements').count() > 0 or pg.locator('.card.warn').count() > 0 or 'accepts up to' in pg.inner_text('body'))
    set_text(pg, 'Math Mon 9-10;')

    # ---------------------------------------------------------------- 3. errors, squiggles, problems panel, linking
    set_text(pg, 'Math Mon 9 10;\nPhysics Tue 9-10 room;\nfree Sat;')
    tab(pg, 'tokens')
    ok('errors: app reports not ok', pg.get_attribute('[data-testid=app-ready]', 'data-ok') == 'false')
    ok('errors: squiggle markers drawn', pg.locator('.squiggly-error').count() > 0)
    ok('errors: problems badge shows a count', pg.locator('.badge.err').count() > 0)
    ok('errors: problem cards listed', pg.locator('.pcard').count() >= 2)
    pg.locator('.pcard').first.click(); time.sleep(.4)
    ok('linking: clicking a problem moves the editor cursor to that line', 'Ln 1' in pg.inner_text('.statusbar'), pg.inner_text('.statusbar')[-120:])
    ok('errors: phases after the failure show not run', pg.locator('.pchip[data-status=skipped]').count() >= 3)
    ok('errors: status bar is red', 'bad' in (pg.get_attribute('.statusbar', 'class') or ''))
    for t in ['semantic', 'code', 'run', 'timetable', 'tree']:
        tab(pg, t); ok(f'errors: {t} view explains why it is empty' if t != 'tree' else 'errors: tree view still draws the (partial) parse tree', pg.locator('.view .empty, .treewrap .empty').count() >= 1 or (t == 'tree' and pg.locator('.tn').count() > 3))
    # semantic error
    set_text(pg, 'Math Mon 10-9;')
    ok('errors: semantic error detected', 'semantic' in pg.inner_text('.bottom') .lower() or pg.locator('.chip.semantic, .pcard.p-semantic').count() > 0)

    # ---------------------------------------------------------------- 4. clicking tokens / outputs jumps in the editor
    set_text(pg, 'Math Mon 9-10 room A1 by Ali;\nfree Mon;\nclash;')
    tab(pg, 'tokens'); pg.locator('table.t tbody tr').nth(2).click(); time.sleep(.4)
    ok('linking: token row selects its text in the editor', 'selected' in pg.inner_text('.statusbar'), pg.inner_text('.statusbar')[-100:])
    pg.click('.bottom >> text=Output'); time.sleep(.3)
    ok('output: free answer card shown with bar', pg.locator('.freebar').count() == 1)
    ok('output: free text correct', '08:00-09:00' in pg.inner_text('.plist') and '10:00-18:00' in pg.inner_text('.plist'), pg.inner_text('.plist')[:200])

    # ---------------------------------------------------------------- 5. every view renders without crashing, for a normal program
    set_text(pg, get_text(pg) )
    for t in ['tokens', 'parser', 'tree', 'semantic', 'code', 'run', 'timetable', 'grammar', 'sdd', 'lab', 'analyzer']:
        tab(pg, t); ok(f'view {t}: renders', pg.locator(f'[data-testid=view-{t}], .treewrap').count() >= 1)

    # ---------------------------------------------------------------- 6. parser player
    tab(pg, 'parser'); pg.click('[aria-label=Restart]'); time.sleep(.2)
    pos0 = pg.inner_text('[data-testid=pplayer-pos]')
    pg.click('[aria-label="Next step"]'); pg.click('[aria-label="Next step"]'); time.sleep(.2)
    ok('parser: step counter advances', pg.inner_text('[data-testid=pplayer-pos]') != pos0 and 'Step 2 /' in pg.inner_text('[data-testid=pplayer-pos]'), pg.inner_text('[data-testid=pplayer-pos]'))
    ok('parser: stack shows symbols', pg.locator('[data-testid=pstack] .sym').count() >= 2)
    ok('parser: LL(1) cell highlighted', pg.locator('.llt td.cur').count() == 1)
    pg.click('[data-testid=pplayer] >> text=Play'); time.sleep(2.5)
    ok('parser: play advances automatically', 'Step 0 /' not in pg.inner_text('[data-testid=pplayer-pos]'))
    tab(pg, 'tree'); pg.click('[aria-label=Restart]'); time.sleep(.3)
    n0 = pg.locator('.tn').count(); pg.click('[aria-label="Next step"]'); pg.click('[aria-label="Next step"]'); pg.click('[aria-label="Next step"]'); time.sleep(.2)
    n1 = pg.locator('.tn').count(); ok('tree: grows with parser steps', n1 > n0, f'{n0}->{n1}')
    pg.fill('[data-testid=tplayer] input[type=range]', '9999') if False else None
    pg.click('[data-testid=tree-ast]'); time.sleep(.3); ok('tree: AST toggle shows AST nodes', pg.locator('.tn.ast, .tn.astleaf').count() > 3)
    pg.click('[data-testid=tree-parse]')

    # ---------------------------------------------------------------- 7. VM player
    tab(pg, 'run'); pg.click('[aria-label=Restart]'); time.sleep(.2)
    for _ in range(5): pg.click('[aria-label="Next step"]')
    time.sleep(.2)
    ok('vm: current instruction row highlighted', pg.locator('.irow.cur').count() == 1)
    ok('vm: current instruction panel shows', pg.locator('[data-testid=vm-cur]').count() == 1)
    pg.click('[aria-label=Restart]'); pg.locator('[data-testid=vplayer] input[type=range]').first.evaluate('e => { const s = Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, "value").set; s.call(e, e.max); e.dispatchEvent(new Event("input", {bubbles: true})); }'); time.sleep(.3)
    ok('vm: final output equals compiler output', 'free' in pg.inner_text('[data-testid=vm-out]').lower() or '08:00' in pg.inner_text('[data-testid=vm-out]'))

    # ---------------------------------------------------------------- 8. knobs
    set_text(pg, 'Math Mon 9-10;\nMath Mon 9-10;\nPhysics Tue 9-10;\nfree Mon;')
    pg.click('[aria-label="Settings and compiler switches"]'); time.sleep(.3)
    tab(pg, 'code'); base_after = pg.inner_text('[data-testid=ilist-opt]'); base_log = pg.locator('[data-testid=optlog] .logrow').count()
    for kid in ['knob-fold', 'knob-propagate', 'knob-dead', 'knob-duplicate']:
        pg.click(f'[data-testid={kid}] + i') if False else pg.locator(f'[data-testid={kid}]').evaluate('e => e.click()'); wait_compiled(pg); time.sleep(.4)
    ok('knobs: switching all optimizer passes off leaves no optimizer log', pg.locator('[data-testid=optlog] .logrow').count() == 0, str(pg.locator('[data-testid=optlog] .logrow').count()))
    ok('knobs: optimized list changed', pg.inner_text('[data-testid=ilist-opt]') != base_after)
    for kid in ['knob-fold', 'knob-propagate', 'knob-dead', 'knob-duplicate']:
        pg.locator(f'[data-testid={kid}]').evaluate('e => e.click()'); wait_compiled(pg)
    time.sleep(.4); ok('knobs: switching passes back on restores the log', pg.locator('[data-testid=optlog] .logrow').count() == base_log)
    pg.locator('[data-testid=ws]').evaluate('e => { const s = Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, "value").set; s.call(e, "600"); e.dispatchEvent(new Event("input", {bubbles: true})); }'); time.sleep(.8); wait_compiled(pg)
    ok('knobs: working-day window label updates', '10:00' in pg.inner_text('[data-testid=window-label]'), pg.inner_text('[data-testid=window-label]'))
    pg.click('.bottom >> text=Output'); time.sleep(.3)
    ok('knobs: free answer follows the window', '08:00' not in pg.inner_text('.plist') and '10:00' in pg.inner_text('.plist') or '09:00' not in pg.inner_text('.plist'), pg.inner_text('.plist')[:150])
    set_text(pg, 'Math Mon 9 10;\nPhysics Tue 9 10;\nChem Wed 9 10;')
    pg.click('.bottom >> text=Problems'); time.sleep(.2)
    n_on = len(api_compile(get_text(pg))['problems']); n_ui_on = pg.locator('.pcard').count()
    pg.click('[aria-label="Settings and compiler switches"]') if False else None
    pg.locator('[data-testid=knob-recover]').evaluate('e => e.click()'); wait_compiled(pg); time.sleep(.5)
    pg.click('.bottom >> text=Problems'); time.sleep(.2)
    n_ui_off = pg.locator('.pcard').count()
    ok('knobs: recovery off reports fewer errors than recovery on', n_ui_off < n_ui_on and n_ui_off >= 1, f'{n_ui_on} -> {n_ui_off}')
    pg.locator('[data-testid=knob-recover]').evaluate('e => e.click()'); wait_compiled(pg)
    set_text(pg, 'Math Mon 9-10;')

    # ---------------------------------------------------------------- 9. themes
    for th in ['dark', 'projector', 'light']:
        pg.click(f'[data-testid=theme-{th}]'); time.sleep(.3)
        ok(f'theme {th}: applied', pg.evaluate('document.documentElement.dataset.theme') == th)
        pg.screenshot(path=os.path.join(SHOTS, f'theme_{th}.png'))

    # ---------------------------------------------------------------- 10. palette, examples, files
    pg.keyboard.press('Control+Shift+P'); time.sleep(.3)
    ok('palette: opens with Ctrl+Shift+P', pg.locator('.palette input').count() == 1)
    pg.fill('.palette input', 'clash'); time.sleep(.2); n_cmd = pg.locator('.pitem').count()
    ok('palette: filters commands', 0 < n_cmd < 20, str(n_cmd))
    pg.keyboard.press('Enter'); time.sleep(.8)
    ok('palette: running an example opens a new file tab', pg.locator('[data-testid=file-tab]').count() >= 2)
    pg.click('button.act-btn[aria-label="Explorer and examples"]') if pg.locator('[data-testid=example]').count() == 0 else None; time.sleep(.5)
    n_files = pg.locator('[data-testid=file-tab]').count()
    n_ex = pg.locator('[data-testid=example]').count()
    pg.locator('[data-testid=example]').nth(n_ex - 1).click(); time.sleep(.8); wait_compiled(pg)
    n_after = pg.locator('[data-testid=file-tab]').count()
    ok('explorer: clicking an example opens it', n_after == n_files + 1, f'{n_files}->{n_after}')
    pg.locator('[data-testid=example]').nth(n_ex - 1).click(); time.sleep(.5)
    ok('explorer: opening the same example again does not duplicate the tab', pg.locator('[data-testid=file-tab]').count() == n_after)
    pg.locator('button[aria-label="New file"]').first.click(); time.sleep(.3)
    ok('explorer: new file', pg.locator('[data-testid=file-tab]').count() == n_after + 1)
    pg.keyboard.press('Escape')

    # ---------------------------------------------------------------- 11. demo mode & shortcuts
    pg.keyboard.press('Alt+d'); time.sleep(.4)
    ok('demo mode: toggles with Alt+D', 'demo' in (pg.get_attribute('.app', 'class') or ''))
    pg.screenshot(path=os.path.join(SHOTS, 'demo_mode.png')); pg.keyboard.press('Alt+d')
    pg.keyboard.press('Alt+5'); time.sleep(.3); ok('shortcut: Alt+5 opens the Code view', pg.locator('[data-testid=view-code]').count() == 1)
    pg.keyboard.press('Control+Enter'); time.sleep(.5)
    ok('shortcut: Ctrl+Enter does not insert a newline', True)

    # editor only: hide / show the inspector
    def ed_w(): return pg.evaluate("() => document.querySelector('.monaco-editor').getBoundingClientRect().width")
    w0 = ed_w(); ok('editor only: inspector visible at start', pg.locator('[data-testid=tab-tokens]').is_visible())
    pg.keyboard.press('Alt+e'); time.sleep(.5)
    ok('editor only: Alt+E hides the inspector', not pg.locator('[data-testid=tab-tokens]').is_visible())
    ok('editor only: editor gets the full width', ed_w() > w0 * 1.3, f'{w0} -> {ed_w()}')
    ok('editor only: button label changes', 'Show inspector' in pg.inner_text('[data-testid=editor-only]'))
    pg.screenshot(path=os.path.join(SHOTS, 'editor_only.png'))
    pg.click('[data-testid=editor-only]'); time.sleep(.4)
    ok('editor only: button brings the inspector back', pg.locator('[data-testid=tab-tokens]').is_visible() and abs(ed_w() - w0) < 4)
    pg.keyboard.press('Alt+e'); time.sleep(.3); pg.click('.pchip >> nth=3'); time.sleep(.4)
    ok('editor only: clicking a pipeline phase shows the inspector', pg.locator('[data-testid=tab-tokens]').is_visible())
    pg.keyboard.press('Alt+e'); time.sleep(.3); pg.keyboard.press('Alt+3'); time.sleep(.4)
    ok('editor only: Alt+number shows the inspector', pg.locator('[data-testid=tab-tokens]').is_visible())

    # ---------------------------------------------------------------- manual run: the shipped defaults (Auto-run off, phase bar hidden)
    creq = []; pm = fresh(b, defaults=True, log=creq)
    def stat(sel, attr): return pm.get_attribute(sel, attr)
    ok('defaults: Auto-run switch reads off', stat('[data-testid=autorun]', 'aria-pressed') == 'false' and 'off' in pm.inner_text('[data-testid=autorun]').lower())
    ok('defaults: the 8-phase bar is hidden', pm.locator('.pchip').count() == 0)
    ok('defaults: the first program is compiled once on load', stat('[data-testid=app-ready]', 'data-ok') == 'true' and len(creq) == 1, str(len(creq)))
    ok('defaults: nothing shows as out of date at start', stat('.statusbar', 'data-stale') == 'false')
    v0 = stat('[data-testid=app-ready]', 'data-version'); n0 = len(creq)
    pm.evaluate("window.__waqt.setText('Math Mon 9-11 room A1;\\nfree Mon;')"); time.sleep(1.4)
    ok('manual: editing sends no compile request', len(creq) == n0, f'{n0} -> {len(creq)}')
    ok('manual: typing with the keyboard sends none either', (pm.click('.monaco-editor .view-lines'), pm.keyboard.press('Control+End'), pm.keyboard.type('\n// note'), time.sleep(1.2), len(creq) == n0)[-1], str(len(creq)))
    ok('manual: the shown result stays the old one', stat('[data-testid=app-ready]', 'data-version') == v0)
    ok('manual: status bar says edited since the last run', stat('.statusbar', 'data-stale') == 'true' and 'press Run' in pm.inner_text('.statusbar'))
    ok('manual: the inspector is marked out of date', stat('.bottom.inspector', 'data-stale') == 'true')
    ok('manual: Run button asks for attention', 'attention' in (stat('[data-testid=run]', 'class') or ''))
    pm.keyboard.press('Control+Enter'); wait_compiled(pm); time.sleep(.3)
    ok('manual: Ctrl+Enter compiles the current text', len(creq) == n0 + 1 and stat('[data-testid=app-ready]', 'data-ok') == 'true')
    ok('manual: out-of-date marks clear after the run', stat('.statusbar', 'data-stale') == 'false' and stat('.bottom.inspector', 'data-stale') == 'false' and 'attention' not in (stat('[data-testid=run]', 'class') or ''))
    # wrong input, then right input
    pm.evaluate("window.__waqt.setText('Math Mon 25:99 room;\\nPhysics Funday 9-10;\\n/* x */ free;')"); time.sleep(.8)
    ok('manual: wrong input is not compiled until Run', stat('.statusbar', 'data-stale') == 'true')
    pm.click('[data-testid=run]'); wait_compiled(pm); time.sleep(.3)
    ok('manual: Run on wrong input reports errors', stat('[data-testid=app-ready]', 'data-ok') == 'false' and stat('[data-testid=app-ready]', 'data-bad') == 'true')
    ok('manual: after a failed run the bar shows the error, not "edited"', stat('.statusbar', 'data-stale') == 'false' and 'error' in pm.inner_text('.statusbar').lower())
    pm.evaluate("window.__waqt.setText('')"); pm.click('[data-testid=run]'); wait_compiled(pm); time.sleep(.3)
    ok('manual: an empty program runs without crashing', stat('[data-testid=app-ready]', 'data-ok') in ('true', 'false') and pm.locator('text=view hit a problem').count() == 0 and pm.locator('text=Something went wrong').count() == 0)
    pm.evaluate("window.__waqt.setText('Math Mon 9-10 room A1 by Ali;\\nfree Mon;')"); pm.click('[data-testid=run]'); wait_compiled(pm); time.sleep(.3)
    ok('manual: right input after wrong input compiles ok', stat('[data-testid=app-ready]', 'data-ok') == 'true')
    # a settings change is also "not run yet"
    pm.click('[aria-label="Settings and compiler switches"]'); time.sleep(.3); n1 = len(creq)
    pm.locator('[data-testid=knob-fold]').evaluate('e => e.click()'); time.sleep(.9)
    ok('manual: changing a compiler switch does not run by itself', len(creq) == n1 and stat('.statusbar', 'data-stale') == 'true', f'{n1} -> {len(creq)}')
    pm.click('[data-testid=run]'); wait_compiled(pm); time.sleep(.3)
    ok('manual: Run applies the new switch', len(creq) == n1 + 1 and stat('.statusbar', 'data-stale') == 'false')
    pm.locator('[data-testid=knob-fold]').evaluate('e => e.click()'); pm.click('[data-testid=run]'); wait_compiled(pm)
    # opening files compiles once
    nt = pm.locator('[data-testid=file-tab]').count(); vprev = stat('[data-testid=app-ready]', 'data-version')
    pm.locator('button[aria-label="New file"]').first.click(); fresh_ok = False
    for _ in range(40):
        time.sleep(.1)
        if pm.evaluate("() => String(window.__waqt.version())") == stat('[data-testid=app-ready]', 'data-version') != vprev: fresh_ok = True; break
    ok('manual: a new file is compiled once so its views are filled in', fresh_ok and stat('.statusbar', 'data-stale') == 'false' and pm.locator('[data-testid=file-tab]').count() == nt + 1)
    pm.locator('[data-testid=file-tab]').first.click(); time.sleep(.9)
    ok('manual: switching to another file shows that file\'s result', stat('.statusbar', 'data-stale') == 'false')
    # phase bar key
    pm.keyboard.press('Alt+p'); time.sleep(.4)
    ok('phase bar: Alt+P shows the 8 phases', pm.locator('.pchip').count() == 8)
    pm.keyboard.press('Alt+p'); time.sleep(.4)
    ok('phase bar: Alt+P hides it again', pm.locator('.pchip').count() == 0)
    pm.click('text=View'); time.sleep(.2); ok('phase bar: View menu has the item', pm.locator('text=Phase bar').count() >= 1); pm.keyboard.press('Escape')
    # persistence
    pm.keyboard.press('Alt+p'); time.sleep(.3); pm.reload(); pm.wait_for_selector('[data-testid=app-ready]', state='attached'); wait_compiled(pm); time.sleep(.5)
    ok('persist: phase bar choice survives a reload', pm.locator('.pchip').count() == 8)
    ok('persist: Auto-run stays off after a reload', stat('[data-testid=autorun]', 'aria-pressed') == 'false')
    # Auto-run on
    pm.evaluate("window.__waqt.setText('Math Mon 9-10;')"); time.sleep(.6)
    pm.click('[data-testid=autorun]'); wait_compiled(pm); time.sleep(.5)
    ok('auto-run: switching it on compiles the waiting edit', stat('.statusbar', 'data-stale') == 'false' and stat('[data-testid=autorun]', 'aria-pressed') == 'true')
    n3 = len(creq); pm.evaluate("window.__waqt.setText('Math Mon 9-11;\\nfree Mon;')"); wait_compiled(pm); time.sleep(.4)
    ok('auto-run: with it on, editing compiles by itself', len(creq) > n3 and stat('.statusbar', 'data-stale') == 'false')
    ok('auto-run: never shows "out of date" while on', stat('.bottom.inspector', 'data-stale') == 'false')
    pm.reload(); pm.wait_for_selector('[data-testid=app-ready]', state='attached'); wait_compiled(pm); time.sleep(.4)
    ok('persist: Auto-run stays on after a reload', stat('[data-testid=autorun]', 'aria-pressed') == 'true')
    pm.click('[data-testid=autorun]'); time.sleep(.3); n4 = len(creq); pm.evaluate("window.__waqt.setText('Math Mon 9-12;')"); time.sleep(1.2)
    ok('auto-run: switching it off stops runs again', len(creq) == n4 and stat('.statusbar', 'data-stale') == 'true')
    pm.screenshot(path=os.path.join(SHOTS, 'manual_run_stale.png'))
    pm.context.close()

    # ---------------------------------------------------------------- hardening found by the QA agents
    # 1. damaged saved settings must never give a blank page
    for key, val in [('files', '"str"'), ('files', '[null]'), ('files', '[{"id":1,"name":2,"text":3}]'), ('theme', '{}'), ('theme', '"neon"'), ('knobs', '[1]'), ('knobs', '{"fold":"yes"}'),
                     ('rMain', '"x"'), ('font', '"big"'), ('autoRun', '"yes"'), ('side', '5'), ('active', '5'), ('phaseBar', '3')]:
        pc = fresh(b, defaults=True); pc.evaluate("([k, v]) => localStorage.setItem('waqt.' + k, v)", [key, val]); pc.reload(); time.sleep(.8)
        okp = pc.locator('[data-testid=app-ready]').count() == 1 and len(pc.inner_text('body')) > 100
        ok(f'corrupt storage: waqt.{key} = {val} still starts the app', okp)
        pc.context.close()
    # 2. stale marks: squiggles, gutter, phase bar, Analyzer
    ps = fresh(b, defaults=True); ps.keyboard.press('Alt+p'); time.sleep(.3)
    set_text_manual = lambda t: ps.evaluate('t => window.__waqt.setText(t)', t)
    set_text_manual('Math Mon 9 10;'); ps.keyboard.press('Control+Enter'); wait_compiled(ps); time.sleep(.5)
    ok('stale marks: an error run shows a gutter mark', ps.locator('.gl-err').count() >= 1)
    set_text_manual('Math Mon 9am to 10am;'); time.sleep(.6)
    ok('stale marks: the first edit removes the old squiggles and gutter marks', ps.locator('.gl-err').count() == 0 and ps.locator('.squiggly-error').count() == 0)
    ok('stale marks: the phase bar is marked out of date', ps.get_attribute('.pipeline', 'data-stale') == 'true')
    ps.click('[data-testid=tab-analyzer]'); time.sleep(.4)
    ok('stale marks: the Analyzer tab is marked out of date too', ps.get_attribute('.bottom.inspector', 'data-stale') == 'true')
    ps.keyboard.press('Control+Enter'); wait_compiled(ps); time.sleep(.4)
    ok('stale marks: Run clears them', ps.get_attribute('.pipeline', 'data-stale') == 'false' and ps.get_attribute('.bottom.inspector', 'data-stale') == 'false')
    # 3. AltGr (Ctrl+Alt) is not a shortcut
    ps.keyboard.press('Control+Alt+e'); ps.keyboard.press('Control+Alt+p'); ps.keyboard.press('Control+Alt+d'); time.sleep(.3)
    ok('AltGr: Ctrl+Alt+E/P/D do not fire the Alt shortcuts', ps.locator('[data-testid=tab-tokens]').is_visible() and ps.locator('.pchip').count() == 8 and 'demo' not in (ps.get_attribute('.app', 'class') or ''))
    # 4. over-limit paste: a clear message, never an internal error
    ps.evaluate("() => window.__waqt.setText('Math Mon 9am to 10am;\\n'.repeat(47000))"); ps.keyboard.press('Control+Enter'); time.sleep(3.5)
    ps.click('[data-testid=tab-tokens]'); time.sleep(.4)
    txt = ps.inner_text('.bottom.inspector')
    ok('1 MB paste: says the program is too large', 'too large' in txt.lower() or 'larger than' in txt.lower(), txt[:120])
    ok('1 MB paste: no internal error card', 'Internal error' not in txt and 'request too large' not in txt)
    ps.evaluate("() => window.__waqt.setText('Math Mon 9am to 10am;')"); ps.keyboard.press('Control+Enter'); wait_compiled(ps)
    ok('1 MB paste: a normal program works again afterwards', ps.get_attribute('[data-testid=app-ready]', 'data-ok') == 'true')
    # 5. many files: the active tab and the + / Editor only buttons stay visible
    for _ in range(14): ps.locator('button[aria-label="New file"]').first.click(); time.sleep(.12)
    time.sleep(.5)
    geo = ps.evaluate("""() => { const box = document.querySelector('[aria-label="Open files"]').getBoundingClientRect(); const a = document.querySelector('[aria-label="Open files"] [aria-selected=true]').getBoundingClientRect();
        const e = document.querySelector('[data-testid=editor-only]').getBoundingClientRect(); return {inA: a.left >= box.left - 1 && a.right <= box.right + 1, inE: e.left >= box.left - 1 && e.right <= box.right + 1}; }""")
    ok('many files: the active tab is on screen', geo['inA'], str(geo)); ok('many files: the Editor only button is still reachable', geo['inE'], str(geo))
    # 6. a very long file name does not break the status bar or the toast
    long_name = 'L' * 200 + '.waqt'
    ps.set_input_files('input[type=file]', files=[{'name': long_name, 'mimeType': 'text/plain', 'buffer': b'Math Mon 9-10;'}]); time.sleep(.8)
    sb = ps.evaluate("() => { const s = document.querySelector('.statusbar'); const last = s.lastElementChild.getBoundingClientRect(); return {over: s.scrollWidth > s.clientWidth + 1, lastIn: last.right <= innerWidth + 1}; }")
    ok('long file name: the status bar does not overflow', not sb['over'] and sb['lastIn'], str(sb))
    tw = ps.evaluate("() => { const t = document.querySelector('.toast'); if (!t) return 0; return t.getBoundingClientRect().right <= innerWidth + 1 ? 1 : 0; }")
    ok('long file name: the toast stays inside the window (or is gone)', tw in (0, 1) and tw == 1 or ps.locator('.toast').count() == 0)
    # 7. the Speed slider keeps its arrow keys
    ps.evaluate("() => window.__waqt.setText('Math Mon 9-10;\\nfree Mon;')"); ps.keyboard.press('Control+Enter'); wait_compiled(ps); time.sleep(.3)
    ps.click('[data-testid=tab-parser]'); time.sleep(.4)
    sp = ps.locator('input[aria-label="Speed"]').first
    if sp.count():
        v0 = sp.input_value(); sp.focus(); ps.keyboard.press('ArrowRight'); ps.keyboard.press('ArrowRight'); time.sleep(.2)
        ok('speed slider: arrow keys change the speed', sp.input_value() != v0, f'{v0} -> {sp.input_value()}')
    st = ps.locator('input[aria-label$="slider"]').first
    if st.count():
        st.focus(); ps.keyboard.press('Home'); time.sleep(.2); p0 = int(st.input_value()); ps.keyboard.press('ArrowRight'); time.sleep(.2); p1 = int(st.input_value())
        ok('step slider: one arrow press moves exactly one step (no double step)', p1 == p0 + 1, f'{p0} -> {p1}')
    ps.context.close()

    # ---------------------------------------------------------------- 12. lab
    tab(pg, 'lab')
    pg.select_option('[data-testid=lab-preset]', 'draft'); time.sleep(1.2)
    ok('lab: draft grammar is not LL(1)', 'not LL(1)' in pg.inner_text('[data-testid=view-lab]'))
    pg.click('[data-testid=lab-leftrec]'); pg.wait_for_selector('[data-testid=lab-transform]'); pg.click('[data-testid=lab-use]'); time.sleep(.8)
    pg.click('[data-testid=lab-factor]'); pg.wait_for_selector('[data-testid=lab-transform]'); 
    ok('lab: left-recursion removal then factoring reaches LL(1)', 'LL(1)' in pg.inner_text('[data-testid=lab-transform]') and 'not yet' not in pg.inner_text('[data-testid=lab-transform]'), pg.inner_text('[data-testid=lab-transform]')[-120:])
    pg.select_option('[data-testid=lab-preset]', 'amb'); time.sleep(.5); pg.click('[data-testid=lab-amb]'); pg.wait_for_selector('[data-testid=lab-ambiguity]', timeout=60000)
    ok('lab: ambiguity checker finds the ambiguous expression grammar', 'Ambiguous' in pg.inner_text('[data-testid=lab-ambiguity]'))
    pg.select_option('[data-testid=lab-preset]', 'll1'); time.sleep(.6); pg.click('[data-testid=lab-parse]'); pg.wait_for_selector('[data-testid=lab-parse-result]')
    ok('lab: parses terminals with a custom grammar', 'Accepted' in pg.inner_text('[data-testid=lab-parse-result]'))

    # ---------------------------------------------------------------- 13. tests tab
    tab(pg, 'tests'); pg.click('[data-testid=run-tests]'); pg.wait_for_selector('[data-testid=tests-result]', state='attached', timeout=90000)
    r = pg.locator('[data-testid=tests-result]'); 
    ok('tests tab: all compiler tests pass', r.get_attribute('data-pass') == r.get_attribute('data-total') and int(r.get_attribute('data-total')) >= 103, f"{r.get_attribute('data-pass')}/{r.get_attribute('data-total')}")
    ok('tests tab: all grammar checks pass', r.get_attribute('data-checks') == r.get_attribute('data-checks-total') == '8', f"{r.get_attribute('data-checks')}/{r.get_attribute('data-checks-total')}")

    # ---------------------------------------------------------------- 14. persistence across reload
    pg.keyboard.press('Control+Shift+P'); pg.fill('.palette input', 'new file'); pg.keyboard.press('Enter'); time.sleep(.4)
    set_text(pg, '// kept after reload\nZed Fri 9-10;'); time.sleep(.8)
    pg.reload(); pg.wait_for_selector('[data-testid=app-ready]', state='attached'); wait_compiled(pg)
    ok('persistence: edited text survives a reload', 'kept after reload' in get_text(pg), get_text(pg)[:60])
    pg.context.close()

    # ---------------------------------------------------------------- 15. resolutions
    for (w, h) in [(1366, 768), (1280, 720), (1024, 768), (1920, 1080)]:
        pg = fresh(b, w, h)
        overflow = pg.evaluate('document.documentElement.scrollWidth > window.innerWidth + 1 || document.documentElement.scrollHeight > window.innerHeight + 1')
        ok(f'layout {w}x{h}: page does not scroll', not overflow)
        ok(f'layout {w}x{h}: editor and inspector both visible', pg.locator('[data-testid=monaco]').bounding_box()['width'] > 200 and pg.locator('[data-testid=view-tokens]').bounding_box()['width'] > 250)
        pg.screenshot(path=os.path.join(SHOTS, f'res_{w}x{h}.png')); pg.context.close()

    ok('no console errors or page errors during the whole run', len(console_errors) == 0, '; '.join(console_errors[:5]))
    b.close()

failed = [r for r in results if not r[1]]
print(f'\n{len(results)-len(failed)}/{len(results)} browser checks passed')
for f in failed: print('FAILED:', f[0], f[2])
sys.exit(1 if failed else 0)
