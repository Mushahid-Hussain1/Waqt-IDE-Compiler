"""offline guarantee + backend restart recovery.  usage: python3 extra_tests.py <url> <command-to-restart-server-as-string>"""
import sys, time, subprocess, os, signal, re
HERE = os.path.dirname(os.path.abspath(__file__))
from urllib.parse import urlparse
BASE = sys.argv[1]; RESTART = sys.argv[2]
sys.argv = ['x', BASE]
exec(open(os.path.join(HERE, 'browser_tests.py')).read().split("with sync_playwright() as p:")[0])
host = urlparse(BASE).hostname; port = urlparse(BASE).port
with sync_playwright() as p:
    b = p.chromium.launch(executable_path=CHROME, args=['--no-sandbox'])
    ctx = b.new_context(viewport={'width': 1366, 'height': 768}); ctx.add_init_script(PRESET); pg = ctx.new_page(); reqs = []
    pg.on('request', lambda r: reqs.append(r.url)); pg.on('console', lambda m: console_errors.append(m.text) if m.type == 'error' else None)
    pg.goto(BASE); pg.wait_for_selector('[data-testid=app-ready]', state='attached'); wait_compiled(pg)
    for t in ['tokens', 'parser', 'tree', 'semantic', 'code', 'run', 'timetable', 'grammar', 'sdd', 'lab', 'analyzer', 'tests']: tab(pg, t)
    hosts = {urlparse(u).hostname for u in reqs if u.startswith('http')}
    ok(f'offline: every request ({len(reqs)}) goes to {host}', hosts <= {host, None}, str(hosts))
    ok('offline: fonts and Monaco workers come from the jar', any('.woff2' in u for u in reqs) and any('worker' in u for u in reqs))
    ok('offline: no web worker or font errors', not console_errors, str(console_errors[:3]))
    # kill the backend
    out = subprocess.run(['pkill', '-f', f'^java .*Waqt.*--port {port}'], capture_output=True); time.sleep(1.5)
    set_text_err = None
    try:
        pg.evaluate("window.__waqt.setText('Math Mon 9-11;')"); time.sleep(1.2)
    except Exception as e: set_text_err = e
    pg.wait_for_selector('.banner.bad', timeout=15000)
    ok('recovery: banner appears when the Java backend stops', pg.locator('.banner.bad').count() == 1)
    ok('recovery: status bar says backend not reachable', 'not reachable' in pg.inner_text('.statusbar'))
    ok('recovery: the editor still works while offline', 'Math Mon 9-11;' in get_text(pg))
    subprocess.Popen(RESTART, shell=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL, start_new_session=True); time.sleep(4)
    pg.wait_for_selector('.banner.bad', state='detached', timeout=20000); time.sleep(1.5); wait_compiled(pg, 20000)
    ok('recovery: the page reconnects by itself and recompiles', pg.get_attribute('[data-testid=app-ready]', 'data-ok') == 'true')
    b.close()
bad = [r for r in results if not r[1]]; print(f'{len(results)-len(bad)}/{len(results)} extra checks passed'); sys.exit(1 if bad else 0)
