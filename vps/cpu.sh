#!/bin/bash
# CPU of the MikroTik with and without the live program, and how the live part gets its news
set -a; . /etc/airlinks-alert.env; . /etc/airlinks-live.env; STATE_DIRECTORY=/tmp; set +a
cat > /tmp/cpu.py <<'P'
import importlib.util as u, sys, time
s = u.spec_from_file_location('a', '/usr/local/lib/airlinks-alert.py'); m = u.module_from_spec(s); s.loader.exec_module(m)
r = m.Ros(m.ROUTER, m.ROS_PORT, m.ROS_USER, m.ROS_PASS); l = []; v = ''
for _ in range(20):
    r.say('/system/resource/print', '=.proplist=cpu-load,version,uptime')
    while True:
        a, t, w = r.hear()
        if a == '!re': l.append(int(w['cpu-load'])); v = w.get('version', '')
        if a == '!done': break
    time.sleep(1.5)
print(sys.argv[1], 'CPU average %.1f%%, highest %d%%' % (sum(l) / len(l), max(l)), v)
if sys.argv[1] == 'on':
    r.k.settimeout(4); r.say('/ppp/active/listen', '=.proplist=.id,name', '.tag=l'); a = 'nothing said = it listens'
    try: a = r.hear()[::2]
    except Exception: pass
    print('listen:', a)
P
python3 /tmp/cpu.py on; systemctl stop airlinks-alert; sleep 3; python3 /tmp/cpu.py off; systemctl start airlinks-alert; systemctl is-active airlinks-alert; rm -f /tmp/cpu.py
