#!/bin/bash
# Why is something not live? Shows the answers of the MikroTik API and the OLT, never the password.
set -a; . /etc/airlinks-alert.env; . /etc/airlinks-live.env; STATE_DIRECTORY=/tmp; set +a
python3 - <<'P'
import importlib.util as u, os, socket, time
s = u.spec_from_file_location('a', '/usr/local/lib/airlinks-alert.py'); m = u.module_from_spec(s); s.loader.exec_module(m)
me = socket.socket(socket.AF_INET, socket.SOCK_DGRAM); me.connect((m.ROUTER, 1)); print('this VPS is', me.getsockname()[0], 'user', m.ROS_USER)
def raw(user, pw):
    r = object.__new__(m.Ros); r.k = socket.create_connection((m.ROUTER, m.ROS_PORT), 5); r.k.settimeout(6); r.b = b''
    r.say('/login', '=name=' + user, '=password=' + pw); out = []
    try:
        for _ in range(3): a, _t, w = r.hear(); w.pop('ret', None); out.append((a, w)); 
    except Exception as e: out.append(repr(e))
    return r, out
r, o = raw(m.ROS_USER, m.ROS_PASS); print('login:', o)
print('a wrong user:', raw('nobody-here', 'x')[1])
if o and o[0][0] == '!done':
    r, o = raw(m.ROS_USER, m.ROS_PASS); r.say('/ppp/active/print', '=.proplist=name'); n = 0
    try:
        while True:
            a, _t, w = r.hear()
            if a == '!re': n += 1
            elif a != '!done' or n: print('users:', n, a, w); break
    except Exception as e: print('users:', n, repr(e))
for c in (m.COMMUNITY, 'private'):
    m.COMMUNITY = c
    try: print('OLT with', 'the saved community' if c != 'private' else 'private', m.Snmp().ask(0xA0, (1, 3, 6, 1, 2, 1, 1, 1, 0), wait=3, tries=1))
    except Exception as e: print('OLT:', e)
P
