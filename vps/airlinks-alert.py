#!/usr/bin/env python3
"""Airlinks alerts: watches the main router every 5 seconds, its connected users and the ONUs, shows them live in the app
and sends every notification to Google Firebase. It only reads: nothing on the MikroTik or the OLT is ever changed.
Only nginx on this machine can reach it (127.0.0.1). Python's own library, ping and openssl are enough."""
import base64, collections, hashlib, hmac, json, os, queue, socket, struct, subprocess, tempfile, threading, time, urllib.error, urllib.parse, urllib.request
from datetime import datetime, timedelta, timezone
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

E = os.environ.get
ROUTER, KEY, DIR, PORT = E('ROUTER_IP', ''), E('ALERT_KEY', ''), E('STATE_DIRECTORY', '/var/lib/airlinks-alert'), int(E('PORT', '8095'))
EVERY, FAILS = float(E('EVERY', '5')), int(E('FAILS', '4'))          # four misses in a row = offline, after about 20 seconds
TOKEN_URL, FCM_URL = E('TOKEN_URL', 'https://oauth2.googleapis.com/token'), E('FCM_URL', 'https://fcm.googleapis.com')
OWN = E('OWN_CHECK', '1.1.1.1 8.8.8.8').split()
ROS_USER, ROS_PASS, ROS_PORT = E('ROS_USER', ''), E('ROS_PASS', ''), int(E('ROS_PORT', '8728'))
OLT, OLT_PORT, COMMUNITY = E('OLT_IP', ''), int(E('OLT_PORT', '161')), E('OLT_COMMUNITY', '')
PK = timezone(timedelta(hours=5)); T = lambda t: datetime.fromtimestamp(t, PK).strftime('%Y-%m-%d %H:%M:%S')
lock, jobs = threading.RLock(), queue.Queue(maxsize=200)
log = lambda *a: print(*a, flush=True)

def load(name, other):
    try: return json.load(open(os.path.join(DIR, name)))
    except Exception: return other
def save(name, v):
    f = tempfile.NamedTemporaryFile('w', dir=DIR, delete=False); json.dump(v, f); f.close(); os.chmod(f.name, 0o600); os.replace(f.name, os.path.join(DIR, name))

S = load('state.json', dict(state='', since=0, seen=0, events=[]))
net_ok = True; last_push = ''

# ---------- router ----------
def ping(ip, wait=2):
    try: return subprocess.run(['ping', '-n', '-c1', '-W%d' % wait, ip], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL, timeout=wait + 2).returncode == 0
    except Exception: return False
def alive(ip):
    if ping(ip): return True
    try: socket.create_connection((ip, 8728), 1.5).close(); return True      # ping may be closed in a firewall: a port that answers or refuses is alive too
    except ConnectionRefusedError: return True
    except OSError: return False

def tell(state, down, up=0):
    ev = [dict(down_at=T(d), up_at=T(u)) for d, u in S['events'][:3]]
    r = dict(state=state, seen_at=T(down if state == 'off' else up), events=ev)
    hub('router', dict(t='router', r=r))
    k = load('key.json', {})
    if k.get('router_topic'): put([k['router_topic']], dict(t='router', r=json.dumps(r)), 'router')
def step(ok, fails, oks, now):
    """One look at the router; returns the new (fails, oks)"""
    global net_ok
    with lock:
        if ok:
            fails, oks, net_ok = 0, oks + 1, True
            if S['state'] == 'off' and oks < 2: return fails, oks               # one lucky answer is not yet "back"
            was, S['seen'] = S['state'], int(now); S.setdefault('from', int(now))
            if was != 'on':
                down = S['since']; S.update(state='on', since=int(now))
                if was == 'off': S['events'].insert(0, [down, int(now)]); del S['events'][30:]; log('router is back after %d s' % (now - down)); tell('on', down, now)
                save('state.json', S)
        else:
            if not net_ok: net_ok = any(ping(x) for x in OWN); return 0, 0       # our own internet was down: count from the start once it is back
            fails, oks = fails + 1, 0
            if fails >= FAILS and S['state'] != 'off':
                net_ok = any(ping(x) for x in OWN)                               # is it our own internet?
                if not net_ok: return 0, 0                                       # then this proves nothing: count again
                if S['seen']: S.update(state='off', since=S['seen']); save('state.json', S); log('router is offline since', T(S['since'])); tell('off', S['since'])
        return fails, oks
def watch():
    f = o = 0; t = time.monotonic(); n = 0
    while True:
        try: f, o = step(alive(ROUTER), f, o, time.time())
        except Exception as e: log('watch:', e)
        n += 1
        if n % 60 == 0:
            with lock: save('state.json', S)
        t = max(t + EVERY, time.monotonic()); time.sleep(max(0, t - time.monotonic()) if t > time.monotonic() else .2)

# ---------- live data for the open app ----------
clients, clock_ = [], threading.Lock()
PPP = dict(ok=False, on={}, at=0)                     # who is connected: name in small letters -> [name, address, since]
ONU = dict(ok=False, on={}, at=0)                     # mac -> [pon, no, online, rx, since]
PLACES = (('noul', 'Noul Hithar'), ('jora', 'Jora Basti'), ('hkn', 'Hari Ke Noul'), ('joian', 'Joian Hithar'), ('olakh', 'Olakh Hithar'))
def place(n):
    n = n.lower(); return hashlib.md5(next((v for k, v in PLACES if k in n), 'Other').encode()).hexdigest()[:8]
def hub(kind, j, name=''):
    with clock_: l = list(clients)
    for c in l:
        if kind == 'ppp' and 'all' not in c['l'] and place(name) not in c['l'] or kind == 'onu' and not c['d']: continue
        try: c['q'].put_nowait(j)
        except queue.Full: c['full'] = True                                     # too slow: it is closed and starts again with everything
def snapshot(l, d):
    with lock: r = dict(state=S['state'] if net_ok else 'unknown', seen_at=T(S['seen']) if S['seen'] else '', events=[dict(down_at=T(a), up_at=T(b)) for a, b in S['events'][:15]])
    j = dict(t='all', router=r, ppp=[v[0] for v in list(PPP['on'].values()) if 'all' in l or place(v[0]) in l] if PPP['ok'] else None)
    if d: j['onu'] = {m: [1 if v[2] else 0, v[3]] for m, v in list(ONU['on'].items())} if ONU['ok'] else None
    return j
def signed(q):
    """The billing server signs who may see what, for a few hours"""
    e, l, d, s = (q.get(x, [''])[0] for x in 'elds')
    if not e.isdigit() or int(e) < time.time() or not KEY or not hmac.compare_digest(hmac.new(KEY.encode(), ('live|%s|%s|%s' % (e, l, d)).encode(), hashlib.sha256).hexdigest().encode(), s.encode()): return None
    return l.split(','), d == '1'

# ---------- connected users, from the MikroTik API ----------
class Ros:
    """The few words of the RouterOS API that are needed; the user behind it may only read"""
    def __init__(s, ip, port, user, pw):
        s.k = socket.create_connection((ip, port), 10); s.k.settimeout(20); s.b = b''
        s.say('/login', '=name=' + user, '=password=' + pw); a, _, w = s.hear()
        if a != '!done': raise PermissionError('login: ' + w.get('message', a))
        if 'ret' in w: raise PermissionError('login: this RouterOS is too old')
    def say(s, *w):
        o = b''
        for x in w: x = x.encode(); n = len(x); o += (bytes([n]) if n < 0x80 else struct.pack('>H', n | 0x8000)) + x
        s.k.sendall(o + b'\0')
    def take(s, n):
        while len(s.b) < n:
            d = s.k.recv(65536)
            if not d: raise OSError('closed')
            s.b += d
        r, s.b = s.b[:n], s.b[n:]; return r
    def hear(s):
        w = []
        while True:
            n = s.take(1)[0]
            if n >= 0xF0: n = int.from_bytes(s.take(4), 'big')
            elif n >= 0xE0: n = (n & 0x1F) << 24 | int.from_bytes(s.take(3), 'big')
            elif n >= 0xC0: n = (n & 0x3F) << 16 | int.from_bytes(s.take(2), 'big')
            elif n >= 0x80: n = (n & 0x7F) << 8 | s.take(1)[0]
            if n: w.append(s.take(n).decode('utf-8', 'replace')); continue
            if not w: continue
            return w[0], next((x[5:] for x in w if x.startswith('.tag=')), ''), dict(x[1:].split('=', 1) for x in w[1:] if x.startswith('=') and '=' in x[1:])
def user_event(k, v, on, quiet=False):
    """Someone connected or left"""
    if on: PPP['on'][k] = v
    else: v = PPP['on'].pop(k, v)
    if not quiet: hub('ppp', dict(t='ppp', n=v[0], on=1 if on else 0, ip=v[1] if on else '', at=T(time.time())), v[0]); watched(k, v[0], on)
def users_now(new, first):
    old = PPP['on']
    for k in [k for k in old if k not in new]: user_event(k, old[k], False, first)
    for k, v in new.items():
        if k not in old: user_event(k, v, True, first)
        elif old[k][1] != v[1]: old[k][1] = v[1]
def users():
    P = '=.proplist=.id,name,address'; said_u = ''
    while True:
        c = None
        try:
            c = Ros(ROUTER, ROS_PORT, ROS_USER, ROS_PASS); ids, got, listen, asked = {}, {}, True, 0; c.k.settimeout(3)
            c.say('/ppp/active/print', P, '.tag=p'); asked = time.monotonic(); c.say('/ppp/active/listen', P, '.tag=l'); every = 60
            while True:
                if asked and time.monotonic() - asked > 25: raise OSError('no answer')
                if not asked and time.monotonic() - last > every: got = {}; c.say('/ppp/active/print', P, '.tag=p'); asked = time.monotonic()
                try: a, tag, w = c.hear()
                except (socket.timeout, TimeoutError): continue
                if a == '!fatal': raise OSError('fatal')
                if tag == 'l':
                    if a == '!trap' or a == '!done': every = 4; continue            # this RouterOS cannot listen here: ask every 4 seconds
                    if a != '!re': continue
                    i = w.get('.id', '')
                    if w.get('.dead') in ('yes', 'true'):
                        k = ids.pop(i, None)
                        if asked and k: got.pop(k, None)
                        if k and k not in ids.values() and k in PPP['on']: user_event(k, PPP['on'][k], False, not PPP['ok'])
                    elif w.get('name'):
                        k = w['name'].lower(); v = [w['name'], w.get('address', ''), int(time.time())]; ids[i] = k
                        if asked: got[k] = v
                        if k not in PPP['on']: user_event(k, v, True, not PPP['ok'])
                        elif v[1]: PPP['on'][k][1] = v[1]
                elif tag == 'p':
                    if a == '!re' and w.get('name'): k = w['name'].lower(); got[k] = [w['name'], w.get('address', ''), int(time.time())]; ids[w.get('.id', '')] = k
                    elif a == '!trap': raise PermissionError(w.get('message', 'trap'))
                    elif a == '!done':
                        first = not PPP['at']; users_now(got, first); was = PPP['ok']; PPP.update(ok=True, at=int(time.time())); asked = 0; last = time.monotonic()
                        if not was: said_u = ''; log('users: %d connected' % len(got)); again()
        except Exception as e:
            if str(e) != said_u: said_u = str(e); log('users:', type(e).__name__, e)
            PPP['ok'] = False
            try: c and c.k.close()
            except Exception: pass
            time.sleep(60 if isinstance(e, PermissionError) else 3)
def again():
    """Everything anew for every open app, after a gap"""
    with clock_: l = list(clients)
    for c in l:
        try: c['q'].put_nowait(snapshot(c['l'], c['d']))
        except queue.Full: c['full'] = True

# ---------- customers somebody wants to hear about ----------
WAIT = float(E('LEAVE_WAIT', '10')); told, leaving = {}, {}
def watched(k, name, on):
    w = load('watch.json', {}).get(k)
    if not w: return
    with lock:
        if on:
            if leaving.pop(k, None): return                                       # back within ten seconds: not worth a message
            if told.pop(k, None): put([w], dict(t='ppp', p=name, on=1, at=T(time.time())), 'ppp' + k[:40])
        elif S['state'] == 'on' and time.time() - S['since'] > 120: leaving[k] = (time.time(), name, w)
def leavers():
    while True:
        time.sleep(1)
        with lock:
            for k in [k for k, v in leaving.items() if time.time() - v[0] >= WAIT]:
                t, name, w = leaving.pop(k)
                if S['state'] == 'on' and PPP['ok']: told[k] = 1; put([w], dict(t='ppp', p=name, on=0, at=T(t)), 'ppp' + k[:40])

# ---------- ONUs, from the OLT by SNMP (read only) ----------
BASE = (1, 3, 6, 1, 4, 1, 37950, 1, 1, 5, 12); ST, MAC, RX = BASE + (1, 25, 1, 4), BASE + (1, 25, 1, 5), BASE + (2, 1, 8, 1, 7)
def tlv(t, b): n = len(b); return bytes([t]) + (bytes([n]) if n < 128 else bytes([0x82, n >> 8, n & 255])) + b
def num(n): return tlv(2, n.to_bytes(n.bit_length() // 8 + 1, 'big'))
def oid(o):
    b = bytes([o[0] * 40 + o[1]])
    for x in o[2:]:
        p = [x & 127]; x >>= 7
        while x: p.insert(0, x & 127 | 128); x >>= 7
        b += bytes(p)
    return tlv(6, b)
def untlv(b, i=0):
    t, n = b[i], b[i + 1]; i += 2
    if n & 128: m = n & 127; n = int.from_bytes(b[i:i + m], 'big'); i += m
    return t, b[i:i + n], i + n
def unoid(b):
    o, x = [b[0] // 40, b[0] % 40], 0
    for c in b[1:]:
        x = x << 7 | c & 127
        if not c & 128: o.append(x); x = 0
    return tuple(o)
class Snmp:
    def __init__(s): s.k = socket.socket(socket.AF_INET, socket.SOCK_DGRAM); s.k.connect((OLT, OLT_PORT)); s.n = int(time.time()) & 0xFFFFFF
    def ask(s, pdu, o, a=0, b=0, wait=2.5, tries=2):
        for _ in range(tries):
            s.n += 1; s.k.send(tlv(48, num(1) + tlv(4, COMMUNITY.encode()) + tlv(pdu, num(s.n) + num(a) + num(b) + tlv(48, tlv(48, oid(o) + b'\5\0')))))
            end = time.monotonic() + wait
            while (left := end - time.monotonic()) > 0:
                s.k.settimeout(left)
                try: d = s.k.recv(65535)
                except OSError: break
                try:
                    _, m, _ = untlv(d); _, _, i = untlv(m); _, _, i = untlv(m, i); _, p, _ = untlv(m, i); _, q, i = untlv(p)
                    if int.from_bytes(q, 'big') != s.n: continue
                    _, _, i = untlv(p, i); _, _, i = untlv(p, i); _, l, _ = untlv(p, i); out, i = [], 0
                    while i < len(l): _, v, i = untlv(l, i); _, x, j = untlv(v); t, y, _ = untlv(v, j); out.append((unoid(x), t, y))
                    return out
                except IndexError: continue
        raise OSError('the OLT does not answer')
    def walk(s, root):
        o, out = root, []
        while True:
            l = s.ask(0xA5, o, 0, 25)
            for x, t, v in l:
                if x[:len(root)] != root or t in (0x80, 0x81, 0x82) or x <= o: return out
                out.append((x[len(root):], t, v)); o = x
            if not l: return out
val = lambda t, v: int.from_bytes(v, 'big', signed=True) if t == 2 else int.from_bytes(v, 'big') if t in (0x41, 0x42, 0x43) else v.decode('latin1').strip('\0 ')
def mac_of(t, v): h = v.hex() if len(v) == 6 else ''.join(c for c in v.decode('latin1') if c in '0123456789abcdefABCDEF'); return ':'.join(h.upper()[i:i + 2] for i in range(0, 12, 2)) if len(h) == 12 else ''
def dbm(t, v):
    """0.00 mW (-25.09 dBm)"""
    s = str(val(t, v)); s = s.split('(')[-1].split('dBm')[0] if 'dBm' in s else ''
    try: x = round(float(s), 2); return x if -50 < x < 15 else None
    except ValueError: return None
slot, base_rx, low = {}, {}, {}; went = collections.deque(maxlen=400); said = {}
def onu_topic(kind, data):
    t = load('key.json', {}).get(kind + '_topic')
    if t: put([t], dict(t='onu', **data), kind)
def onus():
    m = Snmp(); macs = 0; rx_at = 0; bad = 0; dead = False
    while True:
        t0 = time.monotonic()
        try:
            if time.monotonic() - macs > 600 or not slot:
                n = {x[-2:]: mac_of(t, v) for x, t, v in m.walk(MAC)}; slot.clear(); slot.update({k: v for k, v in n.items() if v}); macs = time.monotonic()
            st = {x[-2:]: str(val(t, v)) == '1' for x, t, v in m.walk(ST)}
            if not st: raise OSError('no ONU in the answer')
            now, first = int(time.time()), not ONU['at']
            if any(k not in slot for k in st): macs = 0
            seen = {}
            for k, on in st.items():
                a = slot.get(k)
                if a and (a not in seen or on): seen[a] = (k, on)                 # the same ONU on two slots: the live one counts
            for a, (k, on) in seen.items():
                o = ONU['on'].get(a)
                if not o: ONU['on'][a] = [k[0], k[1], on, None, now]; continue
                o[0], o[1] = k
                if o[2] != on:
                    o[2], o[4] = on, now; hub('onu', dict(t='onu', m=a, on=1 if on else 0, rx=o[3], at=T(now)))
                    if not on: went.append((now, k[0], a))
            for a in [a for a in ONU['on'] if a not in seen]: ONU['on'].pop(a)
            was = ONU['ok']; ONU.update(ok=True, at=now); bad = 0
            if not was: log('ONUs: %d of %d online' % (sum(1 for v in ONU['on'].values() if v[2]), len(ONU['on']))); again()
            if dead: dead = False; onu_topic('cut', dict(k='olt', on=1, at=T(now)))
            for p in {x[1] for x in went}:
                l = {x[2] for x in went if x[1] == p and now - x[0] <= 90 and not ONU['on'].get(x[2], [0, 0, True])[2]}
                if len(l) >= 5 and now - said.get(p, 0) > 600: said[p] = now; log('PON', p, len(l), 'off'); onu_topic('cut', dict(k='cut', pon=p, n=len(l), at=T(now)))
            if time.monotonic() - rx_at > 60:
                rx_at = time.monotonic()
                for a, o in list(ONU['on'].items()):
                    if o[2]: signal(m, a, o); time.sleep(.03)
        except Exception as e:
            bad += 1
            if bad == 1: log('ONUs:', e)
            if bad >= 3:
                ONU['ok'] = False
                if not dead and ONU['at'] and S['state'] == 'on' and net_ok and time.time() - S['since'] > 120: dead = True; onu_topic('cut', dict(k='olt', on=0, at=T(ONU['at'])))
        time.sleep(max(3, 15 - (time.monotonic() - t0)))
def signal(m, a, o, tries=1):
    try: l = m.ask(0xA0, RX + (o[0], o[1]), wait=2.5, tries=tries)
    except OSError: return None
    x = dbm(*l[0][1:]) if l else None
    if x is None: return None
    if o[3] is None or abs(o[3] - x) >= .1: o[3] = x; hub('onu', dict(t='onu', m=a, on=1, rx=x))
    b = base_rx.get(a)
    if b is None: base_rx[a] = x
    elif b - x >= 3 and x < -25:
        low[a] = low.get(a, 0) + 1
        if low[a] == 2: base_rx[a] = x; low.pop(a); log('signal', a, b, x); onu_topic('signal', dict(k='sig', m=a, rx=x, pon=o[0], no=o[1]))      # two readings in a row
    else: low.pop(a, None); base_rx[a] = x if x > b else b - .02
    return x
one, one_lock, one_at = [None], threading.Lock(), {}
def look(a):
    """The signal of one ONU right now, for the customer page that is open"""
    o = ONU['on'].get(a)
    if not o or not ONU['ok']: return None
    if o[2] and time.time() - one_at.get(a, 0) > 2:
        with one_lock:
            if time.time() - one_at.get(a, 0) > 2: one[0] = one[0] or Snmp(); signal(one[0], a, o); one_at[a] = time.time()
    return dict(on=1 if o[2] else 0, rx=o[3])

# ---------- Google Firebase ----------
tok = dict(v='', till=0, who='')
b64 = lambda b: base64.urlsafe_b64encode(b).rstrip(b'=')
def http(url, data, head):
    try:
        with urllib.request.urlopen(urllib.request.Request(url, data, head), timeout=8) as r: return r.status, json.loads(r.read() or b'{}')
    except urllib.error.HTTPError as e:
        try: j = json.loads(e.read())
        except Exception: j = {}
        return e.code, j
def why(j, code): x = j.get('error'); return (x.get('message') if isinstance(x, dict) else j.get('error_description') or x) or 'HTTP %d' % code
def token(a):
    if tok['who'] == a['client_email'] and tok['till'] > time.time() + 120: return tok['v']
    n = int(time.time()); m = b64(json.dumps(dict(alg='RS256', typ='JWT')).encode()) + b'.' + b64(json.dumps(dict(iss=a['client_email'], scope='https://www.googleapis.com/auth/firebase.messaging', aud='https://oauth2.googleapis.com/token', iat=n, exp=n + 3600)).encode())
    r, w = os.pipe(); os.write(w, a['private_key'].encode()); os.close(w)      # the key goes through a pipe, never through a file or the command line
    try: p = subprocess.run(['openssl', 'dgst', '-sha256', '-sign', '/dev/fd/%d' % r], input=m, capture_output=True, pass_fds=(r,), timeout=10)
    finally: os.close(r)
    if p.returncode: raise ValueError('The private key could not be read.')
    c, j = http(TOKEN_URL, urllib.parse.urlencode(dict(grant_type='urn:ietf:params:oauth:grant-type:jwt-bearer', assertion=(m + b'.' + b64(p.stdout)).decode())).encode(), {'Content-Type': 'application/x-www-form-urlencoded'})
    if c != 200 or not j.get('access_token'): raise ValueError(why(j, c))
    tok.update(v=j['access_token'], till=n + int(j.get('expires_in', 3600)), who=a['client_email']); return tok['v']
def send(topics, data, kind):
    k = load('key.json', {}); a = k.get('account')
    if not a: raise ValueError('Firebase is not connected.')
    for i in range(0, len(topics), 5):                                          # Google allows five topics in one message
        part = topics[i:i + 5]; to = dict(topic=part[0]) if len(part) == 1 else dict(condition=' || '.join("'%s' in topics" % x for x in part))
        msg = dict(message=dict(data={x: str(y) for x, y in data.items()}, android=dict(dict(priority='HIGH', ttl='3600s'), **({} if kind.startswith('ppp') else dict(collapse_key=kind))), **to))
        c, j = http(FCM_URL + '/v1/projects/%s/messages:send' % a['project_id'], json.dumps(msg).encode(), {'Content-Type': 'application/json', 'Authorization': 'Bearer ' + token(a)})
        if c == 401: tok['till'] = 0
        if c != 200: raise ValueError(why(j, c))
def put(topics, data, kind):
    try: jobs.put_nowait((topics, data, kind, time.time()))
    except queue.Full: log('too many messages waiting')
def sender():
    global last_push
    while True:
        topics, data, kind, t = jobs.get()
        for wait in (1, 3, 8, 20, 40, 0):
            try: send(topics, data, kind); last_push = 'sent ' + T(time.time()); log('sent', kind, 'after %.1f s' % (time.time() - t)); break
            except Exception as e:
                last_push = str(e)[:200]; log('not sent:', last_push)
                if 'not connected' in last_push or time.time() - t > 300: break
                time.sleep(wait)

# ---------- requests from the billing server ----------
GOOD = lambda t: isinstance(t, list) and 0 < len(t) <= 20 and all(isinstance(x, str) and x and all(c.isalnum() or c == '_' for c in x) for x in t)
class H(BaseHTTPRequestHandler):
    timeout = 30
    def log_message(self, *a): pass
    def out(self, code, j): d = json.dumps(j).encode(); self.send_response(code); self.send_header('Content-Type', 'application/json'); self.send_header('Content-Length', str(len(d))); self.end_headers(); self.wfile.write(d)
    def allowed(self): return bool(KEY) and hmac.compare_digest(self.headers.get('X-Alert-Key', '').encode(), KEY.encode())
    def do_GET(self):
        u = urllib.parse.urlsplit(self.path)
        if u.path.startswith('/live/'): return self.live(u.path[6:], urllib.parse.parse_qs(u.query))
        if not self.allowed(): return self.out(403, dict(ok=False))
        if self.path != '/state': return self.out(404, dict(ok=False))
        with lock: j = dict(S, state=S['state'] if net_ok else 'unknown', events=S['events'][:15], key=bool(load('key.json', {}).get('account')), last=last_push, users=len(PPP['on']) if PPP['ok'] else None, onus=len(ONU['on']) if ONU['ok'] else None, live=len(clients))
        if time.time() - S['seen'] > 120 and j['state'] == 'on': j['state'] = 'unknown'
        self.out(200, j)
    def live(self, what, q):
        a = signed(q)
        if not a: return self.out(403, dict(ok=False))
        l, d = a
        if what == 'onu': return self.out(200, dict(ok=True, onu=look(q.get('m', [''])[0].upper()) if d else None))
        if what != 'stream': return self.out(404, dict(ok=False))
        c = dict(q=queue.Queue(maxsize=400), l=l, d=d, full=False)
        with clock_:
            if len(clients) >= 60: return self.out(503, dict(ok=False))
            clients.append(c)
        try:
            self.send_response(200); self.send_header('Content-Type', 'text/event-stream'); self.send_header('Cache-Control', 'no-store'); self.send_header('X-Accel-Buffering', 'no'); self.end_headers()
            j, end = snapshot(l, d), time.time() + 6 * 3600
            while not c['full'] and time.time() < end:
                self.wfile.write(b':\n\n' if j is None else b'data: ' + json.dumps(j).encode() + b'\n\n'); self.wfile.flush()
                try: j = c['q'].get(timeout=15)
                except queue.Empty: j = None
        except OSError: pass
        finally:
            self.close_connection = True
            with clock_: clients.remove(c)
    def do_POST(self):
        if not self.allowed(): return self.out(403, dict(ok=False))
        n = int(self.headers.get('Content-Length') or 0)
        if not 0 < n <= 65536: return self.out(413, dict(ok=False))
        try: b = json.loads(self.rfile.read(n))
        except ValueError: return self.out(400, dict(ok=False))
        try:
            if self.path == '/key':
                a, t = b['account'], b['router_topic']
                if not a.get('private_key') or not a.get('client_email') or not a.get('project_id') or not GOOD([t]): raise ValueError('The key is not complete.')
                tok['till'] = 0; token(a); save('key.json', dict(load('key.json', {}), account=a, router_topic=t)); log('Firebase key saved for', a['project_id'])
            elif self.path == '/watch':                                          # topics for ONU news, and the customers somebody wants to hear about
                w, t = b['ppp'], b['topics']
                if not isinstance(w, dict) or len(w) > 2000 or not GOOD(list(t.values())) or any(k not in ('cut', 'signal') for k in t) or w and not all(GOOD([x]) for x in w.values()): raise ValueError('Bad request.')
                save('watch.json', {k.lower(): v for k, v in w.items()}); save('key.json', dict(load('key.json', {}), **{k + '_topic': v for k, v in t.items()}))
            elif self.path in ('/send', '/test'):
                if not GOOD(b.get('topics')) or not isinstance(b.get('data'), dict): raise ValueError('Bad request.')
                if self.path == '/test': send(b['topics'], b['data'], 'test')
                else: put(b['topics'], b['data'], str(b['data'].get('k', 'look'))[:20])
            else: return self.out(404, dict(ok=False))
            self.out(200, dict(ok=True))
        except Exception as e: self.out(200, dict(ok=False, message=str(e)[:200]))

if __name__ == '__main__':
    if not ROUTER or not KEY: raise SystemExit('ROUTER_IP and ALERT_KEY are needed')
    log('watching', ROUTER, 'every', EVERY, 's')
    if ROS_USER and ROS_PASS: threading.Thread(target=users, daemon=True).start(); threading.Thread(target=leavers, daemon=True).start()
    if OLT and COMMUNITY: threading.Thread(target=onus, daemon=True).start()
    threading.Thread(target=watch, daemon=True).start(); threading.Thread(target=sender, daemon=True).start()
    ThreadingHTTPServer(('127.0.0.1', PORT), H).serve_forever()
