"""Test server with invented customers. Same answers as api.php, nothing real."""
import json, random, re, datetime as D
from http.server import ThreadingHTTPServer, BaseHTTPRequestHandler
from urllib.parse import urlparse, parse_qs
random.seed(7)
NOW = lambda: D.datetime.utcnow() + D.timedelta(hours=5)
F = lambda t: t.strftime('%Y-%m-%d %H:%M:%S')
LOC = [('Noul Hithar', 'noul-'), ('Jora Basti', 'jora-'), ('Hari Ke Noul', 'hkn-'), ('Joian Hithar', 'joian-'), ('Olakh Hithar', 'olakh-'), ('Other', '')]
A = 'Usman Bilal Irfan Kashif Naeem Tahir Riasat Buta Waqas Hamza Adnan Farhan Sajid Imran Rizwan Zahid Asif Nadeem Akram Salman'.split(); B = 'Sample Test Demo Example Trial'.split()
PERMS = {'pay': 'Record payments', 'discount': 'Give discounts', 'extra': 'Add extra charges / extend service', 'edit_payment': 'Edit or delete payments', 'renew': 'Renew connections', 'renew_reverse': 'Undo a renewal', 'block': 'Block / unblock connections', 'add_customer': 'Add new customers', 'edit_customer': 'Edit customers (name, PPP, package)', 'reset_mac': 'Reset MAC address', 'devices': 'Open customer ONU / router pages', 'onu_view': 'See ONU signal and history', 'onu_all': 'ONUs of all locations', 'discontinue': 'Discontinue / reactivate', 'see_amounts': 'See totals (collections, pending)', 'collections': 'Collections page and reports', 'export': 'Export to Excel/CSV', 'staff_cash': 'Receive cash from staff', 'users': 'Manage staff accounts'}
SESS, POSTS, rows, onus = {}, [], [], []
NET = dict(state='on', down=None, ev=[], live=True)
def build():
    now = NOW(); mac = lambda i, j: 'B4:54:59:%02X:%02X:%02X' % (i // 256, i % 256, j)
    for i in range(205):
        l, p = LOC[i % 6]; n = '%s %s' % (B[i % 5], A[i % 20]) if i != 4 else 'Muhammad Sample Afzaal Hussain Dongi'; ppp = p + n.lower().replace(' ', '-') + ('' if i < 20 else '-%d' % i)
        price = [1000, 1500, 2000, 1700, 3000][i % 5]; months = 0 if i % 3 == 0 else 2 + i % 2 if i % 16 == 5 else 1; due = now + D.timedelta(days=(i * 7) % 29 - 2); start = due - D.timedelta(days=30); tot = price * months
        online = not (i % 9 == 0 or (i % 4 == 3 and i % 3 == 1)); st = 'suspended' if i % 41 == 4 else 'active'
        pays = [[1000 + i, price, ['mnasaim', 'ali', 'sajid'][i % 3], F(now - D.timedelta(hours=i % 60, minutes=i)), 'cash' if i % 2 else '']] if months == 0 else []
        rows.append(dict(ppp=ppp, name=n, phone='+92300%07d' % (i * 7919 % 10**7) if i != 9 else '', package='%d Mbps' % (3 + i % 6), expiry=due.strftime('%Y-%m-%d'), loc=l, in_panel=True, acct='active' if i < 199 else 'discontinued', disc_at=F(now) if i >= 199 else None, disc_by='ali', disc_reason='Moved house', fu_note='Will pay after salary' if i == 5 else '', fu_date=now.strftime('%Y-%m-%d') if i == 5 else None, fu_by='ali', last_by='ali', pays=pays, online=online or i == 4, zstate=st, zdays=5, zblocked=i == 50, uptime='3d 4h', created='2025-04-06T11:28:29.000Z', mac=mac(i, 2), onu_mac=mac(i, 1), use_day='1.2 GB', use_month='61 GB', bill_sms=i % 7 != 0, price=price, status='paid' if months == 0 else 'unpaid', current_due=price, current_balance=price if months else 0, current_paid=0, carry_forward=price * max(0, months - 1), grand_total=tot, frozen_balance=price, months_pending=months, oldest_unpaid='', advance=0, last_paid_at=F(now - D.timedelta(days=20)), last_paid_amount=price, start_month='2026-03', cycle_day=due.day, cycle_from=start.strftime('%Y-%m-%d'), cycle_to=due.strftime('%Y-%m-%d'), oldest_from='', days_overdue=0, bills=[[(start - D.timedelta(days=30 * k)).strftime('%Y-%m-%d'), (due - D.timedelta(days=30 * k)).strftime('%Y-%m-%d'), price] for k in range(months)]))
        pon = 1 + i % 4; cut = pon == 4 and i % 3 == 1
        onus.append(dict(mac=mac(i, 1), pon=pon, onu=1 + i // 4, online=online and not cut, rx=[-19.4, -21.3, -23.8, -25.6, -21.9, -20.2][i % 6] if i % 37 != 4 else -28.6, tx=2.1, temp=38.2, signal_at=F(now), distance=400 + i * 13, ports='', on_since=F(now - D.timedelta(hours=30)), off_since=F(now - D.timedelta(hours=1, minutes=10 + i % 3)) if cut else F(now - D.timedelta(hours=5 + i)), ppp=ppp if i % 20 != 19 else None, name=n if i % 20 != 19 else '', loc=l, manual=False, seen_at=F(now)))
WATCH, LIVE = [], []
build(); EV0 = [dict(down_at=F(NOW() - D.timedelta(hours=14, minutes=14)), up_at=F(NOW() - D.timedelta(hours=14)))]
def ledger(ppp):
    r = next(x for x in rows if x['ppp'] == ppp); now = NOW()
    tx = [dict(id=k + 1, billing_month='2026-12', price=r['price'], discount=100 if k == 2 else 0, paid_amount=r['price'], outstanding=0, extended=False, comment='JazzCash' if k % 2 else '', submitted_by='ali', edited_by='', date=F(now - D.timedelta(days=30 * k + 20)), archived=False) for k in range(8)]
    return dict(account=dict(ppp=ppp, acct=r['acct'], opening_balance=0), summary={}, months=[], transactions=tx, log=[dict(action='renewed', note='Renewed until 27 Jan 2027', frozen_balance=0, done_by='ali', created_at=F(now)), dict(action='bill_sms_off', note=None, frozen_balance=0, done_by='mnasaim', created_at=F(now))])
def hist():
    now = NOW(); off = [now - D.timedelta(hours=15), now - D.timedelta(hours=1)]
    h = [[F(now - D.timedelta(hours=k)), (-24.9 if k > 100 else -21.4) + (k % 3) * .1] for k in range(24 * 20, 0, -1) if not 1 < k < 15.2] + [[F(now - D.timedelta(minutes=50)), -30.97], [F(now), -30.9]]
    return h, [[F(now - D.timedelta(hours=200)), F(now - D.timedelta(hours=199, minutes=40))], [F(off[0]), F(off[1])]]
def ser(t, n, step, size, f='%Y-%m-%d %H:%M:%S'):
    return [[(t + D.timedelta(minutes=step * i)).strftime(f), round(size * .12 * random.random()), round(size * random.random())] for i in range(n)]
def usage(f, t):
    a, b = (D.datetime.strptime(x, '%Y-%m-%d %H:%M') for x in (f, t)); d = (b - a).total_seconds() / 3600; now = NOW()
    if d > 24 * 32:
        p = []; x = a.replace(day=1)
        while x <= b: p.append([x.strftime('%Y-%m-01 00:00:00'), 6e9 * random.random(), 70e9 * (.4 + random.random())]); x = (x + D.timedelta(days=32)).replace(day=1)
    elif d > 25: p = [r for r in ser(a, round(d / 24), 1440, 3e9) if r[0] <= F(now)]
    elif d > 2: p = ser(a, 24, 60, 4e8)
    else: p = ser(a, 12, 5, 4e7)
    return dict(points=p, up=sum(r[1] for r in p), down=sum(r[2] for r in p))
LINE = dict(username='line', name='Bilal, line man', role='standard', locations=[l for l, _ in LOC], perms={k: k in ('onu_view', 'onu_all') for k in PERMS}, onu_only=True); ASKED = []; OLD = []
ALI = dict(username='ali', name='Ali', role='standard', locations=['Noul Hithar'], part=['Jora Basti'], perms={k: k in ('pay', 'see_amounts') for k in PERMS})
KEEP = 'ppp name phone package expiry loc in_panel acct online zstate zdays zblocked uptime created mac onu_mac use_day use_month'.split()
def seen(who, q):
    if who != 'ali': return rows
    return [r if r['loc'] in ALI['locations'] else dict({k: r[k] for k in KEEP}, part=True, pays=[], bills=[]) for r in rows if r['loc'] in ALI['locations'] or r['loc'] in ALI['part'] and 'parts' in q]
def answer(a, q, b, who='mnasaim'):
    now = NOW(); ppp = (q.get('ppp') or [''])[0] or b.get('ppp', '')
    user = dict(username='mnasaim', name='Administrator', role='superadmin', locations=['all'], perms={k: True for k in PERMS})
    if who in ('line', 'ali'): ASKED.append(who + ' ' + a + (' ' + ppp if a == 'ledger' else ''))
    if a == 'me': return dict(user=LINE if who == 'line' else ALI if who == 'ali' else dict(user, part=[]) if not OLD else user, locations=[l for l, _ in LOC], perm_list={k: v for k, v in PERMS.items() if not (OLD and k.startswith('onu_'))})
    if a == 'dashboard': return dict(month=now.strftime('%Y-%m'), today=now.strftime('%Y-%m-%d'), generated_at=F(now), warning='', rows=seen(who, q), trend=[], last_month_got=61000, users=[user, dict(username='ali', name='Ali'), dict(username='sajid', name='Sajid')], net_live=NET['live'])
    if a == 'router': return dict(state=NET['state'], age=24, seen_at=F(NET['down'] or now), since=F(now), fast=True, name='main', uptime='3w2d04:05:06', cpu='7', version='7', connected=183, events=NET['ev'] + EV0)
    if a == 'onus': return dict(onus=[o for o in onus if o['loc'] in ALI['locations'] + ALI['part']] if who == 'ali' else onus, at=F(now - D.timedelta(minutes=2)), stale=False)
    if a == 'onu': h, o = hist(); return dict(onu=dict(next((x for x in onus if x['ppp'] == ppp), onus[0]), rx=-30.9), hist=h, off=o, at=F(now), stale=False)
    if a == 'netinfo': r = next(x for x in rows if x['ppp'] == ppp); return dict(live=True, found=True, info=dict(online=r['online'], zstate=r['zstate'], blocked=False, uptime='24m 18s', plan='8 Mbps', plan_id='p1', ip='10.5.5.52', mac=r['mac'], disconnected_at='2026-12-24T18:42:28.000Z', q=dict(day_total=1.2e9, month_total=61.4e9)), usage=dict(period=ser(now - D.timedelta(days=22), 23, 1440, 2.6e9, '%Y-%m-%d 00:00:00'), today=ser(now.replace(hour=0, minute=0), max(70, now.hour * 12), 5, 9e6), live=ser(now - D.timedelta(minutes=15), 15, 1, 2e6)))
    if a == 'usage_range': return usage((q['from'])[0], (q['to'])[0])
    if a == 'ledger': return ledger(ppp)
    if a == 'device_link':
        import time; time.sleep(1.5)
        return dict(url='http://10.0.2.2:8099/_open?ip=' + b['ip'], expires=0) if b['ip'].startswith('10.') else dict(url='')
    if a == 'push_info': return dict(on=True, cfg=dict(apiKey='AIzaSyA0000000000000000000000000000000000', appId='1:1234567890:android:abcdef0123456789', projectId='test-only', senderId='1234567890'), topics=['router_x', 'susp_x_all', 'pay_x_all', 'cut_x', 'signal_x'] + ['ppp_x_' + p for p in WATCH], watch=WATCH)
    if a == 'ppp_watch': (WATCH.append if b['on'] else WATCH.remove)(b['ppp']); return dict(message='You will hear when this customer goes online or offline.' if b['on'] else 'Switched off for this customer.')
    if a == 'live_link': return dict(url='http://10.0.2.2:8099/live/', q='e=1&l=all&d=1&s=x')
    if a == 'plans': return dict(plans=[dict(id='p1', name='3 Mbps', price=1000), dict(id='p2', name='5 Mbps', price=1500), dict(id='p3', name='8 Mbps', price=2000)])
    if a == 'staff_cash': return dict(staff=[dict(username='ali', name='Ali', month=96000, collected=400000, handed=386000, in_hand=14000, last_handover=F(now)), dict(username='sajid', name='Sajid', month=41000, collected=41000, handed=41000, in_hand=0, last_handover=F(now))], history=[dict(id=1, username='ali', amount=20000, note='office', received_by='mnasaim', created_at=F(now))], can_receive=True)
    if a == 'users': return dict(users=[user, ALI, LINE, dict(username='sajid', name='Sajid', role='admin', locations=['all'], perms={k: True for k in PERMS})])
    if a == 'renew_last': return dict(last=dict(id=3, months=1, old_end='2026-12-27', created_at=F(now), done_by='ali', payment_id=1, paid=2000))
    if a == 'pay': return dict(message='Payment recorded.', id=9, sms='sent', net=dict(status='renewed', message='Renewed until 27 Jan 2027.'))
    if a == 'net_create': return dict(message='Connection created.', ppp=b['ppp'], activated=True)
    if a == 'bill_sms': next(x for x in rows if x['ppp'] == ppp)['bill_sms'] = b['on']; return dict(on=b['on'], message='Monthly bill SMS is ' + ('on.' if b['on'] else 'off.'))
    return dict(message='Saved.')
class H(BaseHTTPRequestHandler):
    def log_message(self, *a): pass
    def out(self, code, body, ct='application/json', ck=''):
        d = body if isinstance(body, bytes) else json.dumps(body).encode(); self.send_response(code); self.send_header('Content-Type', ct); self.send_header('Content-Length', str(len(d)))
        if ck: self.send_header('Set-Cookie', ck)
        self.end_headers(); self.wfile.write(d)
    def do_GET(self):
        u = urlparse(self.path); q = parse_qs(u.query)
        if u.path == '/live/onu': o = next(x for x in onus if x['mac'] == q['m'][0]); return self.out(200, dict(ok=True, onu=dict(on=1 if o['online'] else 0, rx=o['rx'])))
        if u.path == '/live/stream':
            import time
            self.send_response(200); self.send_header('Content-Type', 'text/event-stream'); self.end_headers(); n = len(LIVE); t = 0
            j = dict(t='all', router=dict(state=NET['state'], seen_at=F(NET['down'] or NOW()), events=NET['ev'] + EV0), ppp=[r['ppp'] for r in rows if r['online']], onu={o['mac']: [1 if o['online'] else 0, o['rx']] for o in onus})
            try:
                while True:
                    if j: self.wfile.write(b'data: ' + json.dumps(j).encode() + b'\n\n'); self.wfile.flush(); j = None
                    if len(LIVE) > n: j = LIVE[n]; n += 1; continue
                    time.sleep(.1); t += 1
                    if t % 100 == 0: self.wfile.write(b':\n\n'); self.wfile.flush()
            except OSError: self.close_connection = True; return
        if u.path == '/set':
            for k in ('gone', 'back'):
                for p in q.get(k, []): next(x for x in rows if x['ppp'] == p)['online'] = k == 'back'; LIVE.append(dict(t='ppp', n=p, on=1 if k == 'back' else 0, ip='', at=F(NOW())))
            for p in q.get('ray', []): m, v = p.split('/'); o = next(x for x in onus if x['mac'] == m); o['online'] = v != 'off'; o['rx'] = o['rx'] if v == 'off' else float(v); LIVE.append(dict(t='onu', m=m, on=1 if o['online'] else 0, rx=o['rx'], at=F(NOW())))
            if 'router' in q:
                NET['state'] = q['router'][0]
                if NET['state'] == 'off': NET['down'] = NOW() - D.timedelta(minutes=4)
                elif NET['down']: NET['ev'].insert(0, dict(down_at=F(NET['down']), up_at=F(NOW()))); NET['down'] = None
            if 'live' in q: NET['live'] = q['live'][0] == '1'
            for p in q.get('susp', []): next(x for x in rows if x['ppp'] == p)['zstate'] = 'suspended'
            for p in q.get('open', []): next(x for x in rows if x['ppp'] == p)['zstate'] = 'active'
            return self.out(200, dict(ok=1))
        if u.path == '/portal': return self.out(200, b'<meta name=viewport content="width=device-width"><body style="font-family:sans-serif;margin:40px"><h2>Portal test page</h2><input placeholder="Username"><p><button>Log in</button>', 'text/html')
        if u.path == '/update/version.json':
            import hashlib; b = open('out/qa-next.apk', 'rb').read(); return self.out(200, dict(code=9001, name='1.0.9001', size=len(b), sha256=hashlib.sha256(b).hexdigest(), notes=['Data usage graph for every customer', 'Update the app from inside the app']))
        if u.path == '/update/Airlinks.apk':
            import time; b = open('out/qa-next.apk', 'rb').read(); self.send_response(200); self.send_header('Content-Length', str(len(b))); self.end_headers()
            for i in range(0, len(b), 60000): self.wfile.write(b[i:i + 60000]); time.sleep(.35)
            return
        if u.path == '/livemap.php':
            ok = re.search(r'ALBILL=(\w+)', self.headers.get('Cookie') or ''); ok = ok and ok[1] in SESS; cut = (q.get('cut') or [''])[0]
            return self.out(200, ('<!doctype html><meta name=viewport content="width=device-width"><body style="font-family:sans-serif;margin:30px;background:#cde"><h2>%s</h2><p id=p>Closed</p><button onclick="o=1;p.textContent=\'Panel open\'">Open panel</button><p><button onclick="navigator.geolocation.getCurrentPosition(function(){p.textContent=\'Place found\'},function(e){p.textContent=\'Place \'+e.code})">Locate</button><p><a href="airlinks://customer?ppp=noul-sample-usman">Profile</a><script>var o=0,p=document.getElementById("p");window.goBack=function(){if(o){o=0;p.textContent="Closed";return true}return false}</script>' % (('Test live map' + (' cut ' + cut if cut else '')) if ok else 'Not signed in')).encode(), 'text/html')
        if u.path == '/_open': return self.out(200, b'<meta name=viewport content="width=device-width"><h2>Connecting</h2><script>setTimeout(function(){location.href="/dev%s"},600)</script>' % (b'/olt' if '10.20.30.200' in u.query else b''), 'text/html')
        if u.path == '/dev': return self.out(200, b'<meta name=viewport content="width=device-width"><body style="font-family:sans-serif;margin:40px"><h2>Test ONU page</h2><a href="/dev/wifi">Wireless</a>', 'text/html')
        if u.path == '/dev/wifi': return self.out(200, b'<meta name=viewport content="width=device-width"><h2>Test ONU wireless</h2>', 'text/html')
        if u.path == '/dev/olt':
            if self.headers.get('Authorization') == 'Basic YWRtaW46dGVzdA==': return self.out(200, b'<meta name=viewport content="width=device-width"><h2>Test OLT page</h2>', 'text/html')
            self.send_response(401); self.send_header('WWW-Authenticate', 'Basic realm="OLT"'); self.send_header('Content-Length', '0'); self.end_headers(); return
        if u.path == '/watch': return self.out(200, WATCH)
        if u.path in ('/old', '/new'): OLD[:] = [1] if u.path == '/old' else []; return self.out(200, {})
        if u.path == '/asked': return self.out(200, sorted(set(ASKED)))
        if u.path == '/posts': return self.out(200, POSTS)
        self.api(q, {})
    def do_POST(self):
        b = json.loads(self.rfile.read(int(self.headers.get('Content-Length', 0))) or b'{}'); self.api(parse_qs(urlparse(self.path).query), b)
    def api(self, q, b):
        a = (q.get('action') or [''])[0]
        if self.command == 'POST':
            if self.headers.get('X-Requested-With') != 'airlinks': return self.out(403, dict(success=False, message='Bad request origin.'))
            POSTS.append([a, {k: ('***' if k in ('password', 'old', 'new') else v) for k, v in b.items()}])
        if a == 'login':
            if b.get('password') != 'test1234': return self.out(401, dict(success=False, message='Username or password is incorrect.'))
            s = '%030x' % random.getrandbits(120); SESS[s] = b.get('username'); return self.out(200, dict(success=True, user=dict(username='mnasaim')), ck='ALBILL=' + s + '; path=/; HttpOnly')
        m = re.search(r'ALBILL=(\w+)', self.headers.get('Cookie') or '')
        if a == 'expire': SESS.clear(); return self.out(200, dict(success=True))
        if not m or m[1] not in SESS: return self.out(401, dict(success=False, message='Session expired. Please sign in again.', auth=False))
        self.out(200, dict(success=True, **answer(a, q, b, SESS[m[1]])))
if __name__ == '__main__': ThreadingHTTPServer(('0.0.0.0', 8099), H).serve_forever()
