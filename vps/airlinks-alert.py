#!/usr/bin/env python3
"""Airlinks alerts: watches the main router every 5 seconds and sends every notification to Google Firebase.
Only nginx on this machine can reach it (127.0.0.1). Python's own library, ping and openssl are enough."""
import base64, hmac, json, os, queue, socket, subprocess, tempfile, threading, time, urllib.error, urllib.parse, urllib.request
from datetime import datetime, timedelta, timezone
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

E = os.environ.get
ROUTER, KEY, DIR, PORT = E('ROUTER_IP', ''), E('ALERT_KEY', ''), E('STATE_DIRECTORY', '/var/lib/airlinks-alert'), int(E('PORT', '8095'))
EVERY, FAILS = float(E('EVERY', '5')), int(E('FAILS', '4'))          # four misses in a row = offline, after about 20 seconds
TOKEN_URL, FCM_URL = E('TOKEN_URL', 'https://oauth2.googleapis.com/token'), E('FCM_URL', 'https://fcm.googleapis.com')
OWN = E('OWN_CHECK', '1.1.1.1 8.8.8.8').split()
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
        msg = dict(message=dict(data={x: str(y) for x, y in data.items()}, android=dict(priority='HIGH', ttl='3600s', collapse_key=kind), **to))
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
    timeout = 20
    def log_message(self, *a): pass
    def out(self, code, j): d = json.dumps(j).encode(); self.send_response(code); self.send_header('Content-Type', 'application/json'); self.send_header('Content-Length', str(len(d))); self.end_headers(); self.wfile.write(d)
    def allowed(self): return bool(KEY) and hmac.compare_digest(self.headers.get('X-Alert-Key', '').encode(), KEY.encode())
    def do_GET(self):
        if not self.allowed(): return self.out(403, dict(ok=False))
        if self.path != '/state': return self.out(404, dict(ok=False))
        with lock: j = dict(S, state=S['state'] if net_ok else 'unknown', events=S['events'][:15], key=bool(load('key.json', {}).get('account')), last=last_push)
        if time.time() - S['seen'] > 120 and j['state'] == 'on': j['state'] = 'unknown'
        self.out(200, j)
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
                tok['till'] = 0; token(a); save('key.json', dict(account=a, router_topic=t)); log('Firebase key saved for', a['project_id'])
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
    threading.Thread(target=watch, daemon=True).start(); threading.Thread(target=sender, daemon=True).start()
    ThreadingHTTPServer(('127.0.0.1', PORT), H).serve_forever()
