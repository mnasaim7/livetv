"""Installs the app on the emulator, signs in, walks through every screen at several phone and tablet sizes and saves pictures."""
import subprocess as S, time, re, os, json, urllib.request, sys
P = 'com.airlinksnetwork.app.qa'; A = P + '/com.airlinks.app.MainActivity'; os.makedirs('shots', exist_ok=True); bad = []
def adb(*a, b=False): r = S.run(['adb', *a], capture_output=True, timeout=120); return r.stdout if b else r.stdout.decode(errors='replace') + r.stderr.decode(errors='replace')
sh = lambda c: adb('shell', c)
def ui():
    for _ in range(4):
        sh('uiautomator dump /sdcard/u.xml'); x = sh('cat /sdcard/u.xml')
        if "isn't responding" in x or 'isn&apos;t responding' in x:
            m = re.search(r'text="Wait"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', x)
            if m: a = list(map(int, m.groups())); sh('input tap %d %d' % ((a[0] + a[2]) // 2, (a[1] + a[3]) // 2)); time.sleep(2); continue
        if '<node' in x: return x
        time.sleep(1)
    return ''
def find(t, x=None):
    for m in re.finditer(r'<node [^>]*?>', x or ui()):
        n = m[0]
        if ('text="%s"' % t) in n or ('content-desc="%s"' % t) in n:
            a = list(map(int, re.findall(r'\d+', re.search(r'bounds="([^"]+)"', n)[1]))); return (a[0] + a[2]) // 2, (a[1] + a[3]) // 2
def boxes():
    out = []
    for m in re.finditer(r'<node [^>]*?class="android.widget.EditText"[^>]*?>', ui()):
        a = list(map(int, re.findall(r'\d+', re.search(r'bounds="([^"]+)"', m[0])[1]))); out.append((a[0] + (a[2] - a[0]) // 3, (a[1] + a[3]) // 2))
    return out
def fill(i, text, clear=0):
    b = boxes()
    if len(b) <= i: bad.append('no text box %d' % i); return
    sh('input tap %d %d' % b[i]); time.sleep(.8)
    if clear: sh('input keyevent 123'); sh('input keyevent ' + ' '.join(['67'] * clear))
    sh('input text ' + text); time.sleep(.5)
def tap(t, wait=1.2):
    for _ in range(6):
        p = find(t)
        if p: sh('input tap %d %d' % p); time.sleep(wait); return True
        time.sleep(1)
    bad.append('not found: ' + t); return False
def shot(n): open('shots/%s.png' % n, 'wb').write(adb('exec-out', 'screencap', '-p', b=True)); alive(n)
def alive(n):
    if not sh('pidof ' + P).strip(): bad.append('app closed at ' + n); print(sh('logcat -d -b crash | tail -60'))
def go(s, theme='light', wait=2.0): sh("am start -n %s --es go 's:%s' --es theme %s" % (A, s, theme)); time.sleep(wait)
get = lambda p: json.load(urllib.request.urlopen('http://127.0.0.1:8099' + p))
sh('settings put global hide_error_dialogs 1'); sh('am force-stop com.google.android.apps.nexuslauncher'); time.sleep(20); sh('input keyevent 3')
print(adb('install', '-r', '-g', sys.argv[1])); sh('settings put global window_animation_scale 0; settings put global transition_animation_scale 0; settings put global animator_duration_scale 0'); sh('settings put secure show_ime_with_hard_keyboard 0')
sh('wm size 1080x2340; wm density 420'); sh('logcat -c'); print(sh('am start -W -n ' + A)); time.sleep(4); shot('01_login')
for n, size, den, f in [('small_320', '640x1136', 320, 1), ('phone_360', '720x1560', 320, 1), ('land', '2340x1080', 420, 1), ('fold_600', '1200x1920', 320, 1), ('tab_1280', '2560x1600', 320, 1), ('bigtext_360', '1080x2400', 480, 1.5)]: sh('wm size %s; wm density %d; settings put system font_scale %s' % (size, den, f)); time.sleep(5); shot('01_login_' + n)
sh('settings put system font_scale 1.0; wm size 1080x2340; wm density 420'); time.sleep(4)
fill(0, 'mnasaim'); fill(1, 'wrong'); shot('02_keyboard'); sh('input keyevent 111'); time.sleep(1); tap('Log in', 3); shot('02_login_wrong')
fill(1, 'test1234', 12); sh('input keyevent 111'); time.sleep(1); tap('Log in', 6); shot('03_home')
if not find('Needs attention'): bad.append('home did not open')
sys.path.insert(0, 'ci'); import mock; DISC = next(r['ppp'] for r in mock.rows if r['acct'] == 'discontinued')
C = 'noul-sample-usman'; L = 'olakh-muhammad-sample-afzaal-hussain-dongi'
SCR = [('home', 'home'), ('customers', 'customers'), ('customer', 'customer|' + C), ('collect', 'collect|jora-test-bilal'), ('signal', 'signal|jora-test-bilal'), ('network', 'network'), ('onus', 'onus'), ('alerts', 'alerts'), ('more', 'more'), ('splash', 'splash')]
SIZES = [('small_320', '640x1136', 320, ''), ('phone_360', '720x1560', 320, ''), ('phone_411', '1080x2340', 420, ''), ('land', '2340x1080', 420, 'l'), ('fold_600', '1200x1920', 320, ''), ('tab_1280', '2560x1600', 320, ''), ('bigtext_360', '1080x2400', 480, 'f')]
for i, (n, size, den, k) in enumerate(SIZES):
    sh('wm size %s; wm density %d; settings put system font_scale %s' % (size, den, '1.5' if k == 'f' else '1.0')); time.sleep(3)
    for j, (s, g) in enumerate(SCR):
        if s == 'home': go('home')
        else: go(g, 'dark' if (i + j) % 3 == 1 else 'light', 2.6 if '|' in g else 1.8)
        shot('%s_%s' % (n, s))
sh('settings put system font_scale 1.0; wm size 1080x2340; wm density 420'); time.sleep(3)
for s, g in [('renew', 'renew|' + C), ('new', 'new'), ('edit', 'edit|' + C), ('collections', 'collections'), ('cash', 'cash'), ('staff', 'staff'), ('staffedit', 'staffedit'), ('settings', 'settings'), ('onus', 'onus'), ('alerts', 'alerts'), ('pick', 'collect'), ('portal', 'portal'), ('longname', 'customer|' + L), ('disc', 'customer|%s')]: go(g % DISC if '%s' in g else g, 'light', 3); shot('z_' + s)
# keyboard with a form
go('edit|' + C, wait=2.5); fill(1, '1'); shot('t_form_keyboard'); sh('input keyevent 111'); time.sleep(.5)
# real taps
n0 = len(get('/posts')); go('collect|jora-test-bilal', wait=2.5); tap('5'); tap('00'); shot('t_keypad'); tap('Receive Rs 500', 4); shot('t_done')
pay = [p for p in get('/posts')[n0:] if p[0] == 'pay']; print('pay', pay)
if len(pay) != 1 or pay[0][1]['paid'] != 500: bad.append('payment sent %d times' % len(pay))
if not find('received from Test Bilal'): bad.append('no receipt')
tap('Print', 2); shot('t_print'); sh('input keyevent 4'); time.sleep(1)
urllib.request.urlopen('http://127.0.0.1:8099/api.php?action=expire'); go('customer|' + C, wait=4); tap('More options', 1.5); shot('t_menu'); tap('Follow-up note', 1.5); shot('t_note')
if not [p for p in get('/posts') if p[0] == 'login'][2:]: bad.append('did not sign in again after the session ended')
sh('input keyevent 4'); time.sleep(.8); sh('input keyevent 4'); go('signal|' + C, wait=3); sh('input tap 700 1300'); time.sleep(1); shot('t_signal_touch')
go('customers', 'dark', wait=2); fill(0, 'afzaal'); time.sleep(1.5); shot('t_search')
for s, g in [('home', 'home'), ('customers', 'customers'), ('customer', 'customer|' + C), ('collect', 'collect|jora-test-bilal'), ('signal', 'signal|jora-test-bilal'), ('network', 'network'), ('onus', 'onus'), ('alerts', 'alerts'), ('more', 'more'), ('settings', 'settings'), ('staff', 'staff'), ('staffedit', 'staffedit')]: go(g, 'dark', 3); shot('k_' + s)
get('/old'); go('home', 'dark', 2); go('staffedit', 'dark', 4); tap('ONU signal only', 1.5); tap('Save', 3); shot('k_staff_old')
if 'still has the old billing files' not in ui(): bad.append('no word about old billing files')
get('/new'); tap('Save', 3); shot('k_staff_new')
x = ui()
if 'Save once more' not in x and 'Saved.' not in x and 'Add staff member' in x: bad.append('new billing files are not noticed without a new login')
go('home', 'dark', 2); go('staffedit', 'dark', 4); tap('ONU signal only', 1.5); shot('k_staff_onu'); fill(0, 'Bilal'); fill(1, 'bilal'); fill(2, 'pass12'); sh('input keyevent 111'); time.sleep(1); tap('Save', 3); us = [p[1] for p in get('/posts') if p[0] == 'user_save']; print('STAFF', us)
if not us or us[-1].get('onu_only') is not True or [k for k, v in us[-1]['perms'].items() if v] != ['onu_view', 'onu_all'] or len(us[-1]['locations']) != 6: bad.append('ONU-only account saved wrong')
go('staff', 'dark', 3); tap('Ali', 3); shot('k_ali')
sh('input swipe 540 1700 540 600 500'); time.sleep(1); shot('k_ali2')
def pick(loc, opt):                                  # the row of buttons under a location
    for _ in range(8):
        p = find(loc)
        if p and 500 < p[1] < 1500: break
        sh('input swipe 540 1400 540 %d 400' % (1000 if not p or p[1] >= 1500 else 1800)); time.sleep(1)
    p = find(loc); y = p[1]; q = [c for c in cells(opt) if c[1] > y]; q = min(q, key=lambda c: c[1]); sh('input tap %d %d' % q); time.sleep(.7)
cells = lambda t: [((b[0] + b[2]) // 2, (b[1] + b[3]) // 2) for m in re.finditer(r'<node [^>]*text="%s"[^>]*?>' % t, ui()) for b in [list(map(int, re.findall(r'\d+', re.search(r'bounds="([^"]+)"', m[0])[1])))]]
pick('Hari Ke Noul', 'Partial'); pick('Jora Basti', 'None'); shot('k_ali3'); tap('Save', 3); us = [p[1] for p in get('/posts') if p[0] == 'user_save']; print('ALI', us[-1])
if us[-1]['username'] != 'ali' or us[-1]['locations'] != ['Noul Hithar'] or us[-1]['part'] != ['Hari Ke Noul'] or us[-1].get('onu_only') or not us[-1]['perms'].get('pay') or us[-1]['perms'].get('renew'): bad.append('partial access of Ali saved wrong: %s' % us[-1])
go('onus', 'dark', 3); fill(0, 'usman'); sh('input keyevent 111'); time.sleep(1.5); shot('k_onu_search')
x = ui()
if 'hkn-sample-usman-20' not in x or 'Example Waqas' in x: bad.append('the ONU search shows nothing')
# the ONU and the OLT page
def page(t, n=12):
    for _ in range(n):
        if t in ui(): return True
        time.sleep(1)
    bad.append('page not open: ' + t); return False
go('customer|' + C, wait=5); tap('Open ONU', .3); shot('d_connecting'); page('Test ONU page'); shot('d_onu'); tap('Wireless', 2); page('Test ONU wireless'); sh('input keyevent 4'); time.sleep(1.5); page('Test ONU page'); sh('input keyevent 4'); time.sleep(1.5)
if not find('Open ONU'): bad.append('back from the ONU page does not return to the customer')
go('network', wait=3)
for _ in range(8):
    p = find('Open OLT')
    if p and p[1] < 1950: break
    sh('input swipe 540 1700 540 700 300'); time.sleep(1)
shot('d_network'); tap('Open OLT', 4); page('Device login'); fill(0, 'admin'); fill(1, 'wrong'); sh('input keyevent 111'); time.sleep(1); tap('Log in', 3); page('The device did not accept that. Try again.'); fill(0, 'admin'); fill(1, 'test'); shot('d_login'); sh('input keyevent 111'); time.sleep(1); tap('Log in', 3); page('Test OLT page'); shot('d_olt'); sh('input keyevent 4'); time.sleep(1.5)
if not find('Open OLT'): bad.append('back from the OLT page does not return to Network')
# the live map: opens signed in, back closes its panel first, a home leads to the customer, a notification opens the cut
go('network', wait=3); [(sh('input swipe 540 800 540 1700 300'), time.sleep(.6)) for _ in range(5) if not find('Live map')]; tap('Live map', 4); page('Test live map'); shot('m_map'); tap('Open panel', 1.5); page('Panel open'); sh('input keyevent 4'); time.sleep(1.5); page('Closed'); tap('Locate', 3); shot('m_locate'); print('MAP location', re.findall(r'text="(Place [^"]*)"', ui()))
tap('Profile', 3)
if not find('Open ONU') and not find('Renew'): bad.append('the map does not open the customer')
sh('input keyevent 4'); time.sleep(2); page('Test live map'); sh('input keyevent 4'); time.sleep(1.5)
if not find('Live map') or 'Test live map' in ui(): bad.append('back does not leave the map')
sh("am start -n %s --es go 'map:7'" % A); page('Test live map cut 7'); sh('input keyevent 4'); time.sleep(1)
sh("am start -n %s --es push 't=onu~k=box~on=0~link=7~a=Box_9~b=Box_10~n=18~at=2026-12-31_16:52:14'" % A); time.sleep(2); nt = sh('dumpsys notification --noredact'); print('BOX', re.findall(r'android\.title=String \((Wire[^)]*)\)', nt))
if 'Wire cut, Box_9 to Box_10' not in nt: bad.append('no notification of a cut wire')
sh('am force-stop ' + P); sh('am start -n ' + A); [(time.sleep(.5), shot('s_start%d' % i)) for i in range(6)]
# live: a user leaves and comes back, a signal and an ONU change while the page is open
def soon(t, what, n=6):
    t0 = time.time()
    while time.time() - t0 < n:
        if t in ui(): print('LIVE', what, 'within %.1f s' % (time.time() - t0)); return True
    bad.append('not live: ' + what); return False
O = next(o for o in mock.onus if o['online'] and o['ppp'] and next(r for r in mock.rows if r['ppp'] == o['ppp'])['online'] and next(r for r in mock.rows if r['ppp'] == o['ppp'])['acct'] == 'active')
go('network', wait=5); page('Live'); shot('v_net')
go('customer|' + O['ppp'], wait=6); shot('v_on'); get('/set?gone=' + O['ppp']); soon('Offline', 'user offline'); shot('v_off'); get('/set?back=' + O['ppp']); soon('Online', 'user online')
for _ in range(8):
    if find('Tell me when online or offline'): break
    sh('input swipe 540 1700 540 900 300'); time.sleep(1)
shot('v_follow'); tap('Tell me when online or offline', 4); print('WATCH', post_watch := get('/watch'))
if post_watch != [O['ppp']]: bad.append('the follow switch was not saved: %s' % post_watch)
go('onus', wait=5); get('/set?ray=' + O['mac'] + '/off'); time.sleep(3); go('network', wait=3)
# data usage graph
go('customer|' + C, wait=5)
def seek(t, n=6):
    for _ in range(n):
        p = find(t)
        if p and p[1] < 1700: return p
        sh('input swipe 540 1700 540 1050 400'); time.sleep(1)
    bad.append('not reached: ' + t)
seek('Data usage graph'); time.sleep(1); shot('u_history'); g = find('Data usage graph')
if g: sh('input tap 800 %d' % g[1]); time.sleep(1); shot('u_month_picked')
sh('input swipe 540 1500 540 1150 400'); time.sleep(1); x = ui(); m = re.search(r'text="(See the days of [^"]+)"', x)
if m: tap(m[1], 2.5); shot('u_days'); g = find('Data usage graph'); sh('input tap 400 %d' % g[1]); time.sleep(1); sh('input swipe 540 1500 540 1150 400'); time.sleep(1); m = re.search(r'text="(See the hours of [^"]+)"', ui())
if m: tap(m[1], 2.5); shot('u_hours')
else: bad.append('usage does not open')
for _ in range(6):
    p = find('This period')
    if p and p[1] > 500: break
    sh('input swipe 540 900 540 1300 400'); time.sleep(1)
for t, n in (('This period', 'u_period'), ('Today', 'u_today'), ('15 min', 'u_live')): tap(t, 1.5); shot(n)
sh('wm size 640x1136; wm density 320'); time.sleep(4); shot('u_small'); sh('wm size 1080x2340; wm density 420'); time.sleep(3)
# notifications with the app closed: router off and on, one for every suspended customer
def notes(): return re.findall(r'android\.title=String \((.*?)\)\n', sh('dumpsys notification --noredact').replace('\r', ''))
def wait_note(*want, n=30):
    for _ in range(n):
        l = notes()
        if all(w in l for w in want): return True
        time.sleep(6)
    bad.append('no notification: %s, only %s' % (want, l)); return False
go('settings', wait=2); shot('n_settings'); sh('input swipe 540 1700 540 500 300'); time.sleep(1); shot('n_settings2'); sh('input keyevent 3'); time.sleep(2); print('NOTES before', notes())
R = [r for r in mock.rows if r['acct'] == 'active' and r['zstate'] == 'active' and not r['zblocked']]; three = R[10:13]
get('/set?router=off'); t0 = time.time(); wait_note('Router is offline'); print('router off after %d s' % (time.time() - t0))
get('/set?live=0'); time.sleep(65); get('/set?live=1&' + '&'.join('susp=' + r['ppp'] for r in three)); wait_note(*[r['name'] + ' is suspended' for r in three], '3 customers suspended')
get('/set?router=on'); wait_note('Router is back online'); sh('cmd statusbar expand-notifications'); time.sleep(3); shot('n_shade'); print('NOTES', notes()); sh('cmd statusbar collapse')
get('/set?router=off'); time.sleep(1); get('/set?router=on&open=' + three[0]['ppp']); wait_note('Router went offline'); time.sleep(8); l = notes(); print('NOTES short', l)
if three[0]['name'] + ' is suspended' in l: bad.append('the note stays after the customer is open again')
if sum(' is suspended' in t for t in l) != 2: bad.append('wrong number of suspended notes: %s' % l)
def push(d): sh("am start -n %s --es push '%s'" % (A, d)); time.sleep(5); sh('input keyevent 3')
push('t=test'); T = lambda m: (mock.NOW() - mock.D.timedelta(minutes=m)).strftime('%Y-%m-%d %H:%M:%S')
if 'Instant notifications work' not in notes(): bad.append('the test push does not show')
push('t=router~r={"state":"off","seen_at":"%s","events":[]}' % T(0)); print('NOTES push', notes())
go('settings', wait=2); sh('input swipe 540 1700 540 500 300'); time.sleep(1); shot('n_push')
if 'Within a minute' not in ui(): bad.append('push is not on in the app')
push('t=ppp~p=%s~on=0~at=%s' % (O['ppp'], T(0))); push('t=onu~k=cut~pon=2~n=9~at=%s' % T(0)); push('t=onu~k=olt~on=0~at=%s' % T(0)); push('t=onu~k=sig~m=%s~rx=-28.4~pon=%d~no=%d' % (O['mac'], O['pon'], O['onu'])); l = notes(); print('NOTES live', l)
for w in (' is offline', '9 ONUs offline on PON 2', 'OLT is not answering', 'Signal dropped to'):
    if not any(w in x for x in l): bad.append('no notification: ' + w)
sh('cmd statusbar expand-notifications'); time.sleep(2); shot('n_shade2'); sh('cmd statusbar collapse')
get('/set?router=on'); go('alerts', wait=3); shot('n_list')
# update from inside the app: first without the permission, then for real
sh('appops set %s REQUEST_INSTALL_PACKAGES default' % P); go('home', wait=3); shot('v_home'); go('update', wait=3); shot('v_found'); tap('Download update', 5); shot('v_downloading'); time.sleep(16); shot('v_ready'); tap('Install', 3); shot('v_allow')
sh('appops set %s REQUEST_INSTALL_PACKAGES allow' % P); sh('input keyevent 4'); time.sleep(5); shot('v_confirm'); tap('Update', 14)
v = re.search(r'versionCode=(\d+)', sh('dumpsys package ' + P)); print('version after update', v and v[1])
if not v or v[1] != '9001': bad.append('the update was not installed')
sh('am start -W -n ' + A); time.sleep(7); shot('v_after')
if not find('Needs attention'): bad.append('not signed in after the update')
sh('svc wifi disable; svc data disable'); time.sleep(3); sh('am force-stop ' + P); sh('am start -W -n ' + A); time.sleep(7); shot('t_offline')
if not find('Needs attention'): bad.append('no saved data offline')
sh('svc wifi enable; svc data enable'); time.sleep(8)
# an account that sees ONU signals only
go('more', 'dark', 4); [(sh('input swipe 540 1600 540 600 300'), time.sleep(.6)) for _ in range(3)]; tap('Log out', 2); shot('o_ask'); b = [m for m in re.finditer(r'<node [^>]*text="Log out"[^>]*?>', ui())]; a = list(map(int, re.findall(r'\d+', re.search(r'bounds="([^"]+)"', b[-1][0])[1]))); sh('input tap %d %d' % ((a[0] + a[2]) // 2, (a[1] + a[3]) // 2)); time.sleep(4); shot('o_login')
fill(0, 'line', 12); fill(1, 'test1234', 12); sh('input keyevent 111'); time.sleep(1); tap('Log in', 7); shot('o_solo')
if not find('Network status'): bad.append('the ONU-only account does not see the usual home page')
if not find('No access'): bad.append('closed amounts are not marked')
go('customers', 'dark', 3); shot('o_customers'); go('customer|' + C, 'dark', 4); shot('o_customer'); go('collections', 'dark', 2); shot('o_closed')
if not find('No access'): bad.append('Collections is open for the ONU-only account')
go('onus', 'dark', 3); shot('o_onus'); go('signal|' + C, 'dark', 4); shot('o_signal'); go('settings', 'dark', 2)
def leave(name):
    go('more', 'dark', 4); shot(name + '_more'); [(sh('input swipe 540 1600 540 600 300'), time.sleep(.6)) for _ in range(3)]; tap('Log out', 2); sh('input tap %d %d' % cells('Log out')[-1]); time.sleep(4)
leave('o'); fill(0, 'ali', 12); fill(1, 'test1234', 12); sh('input keyevent 111'); time.sleep(1); tap('Log in', 7); shot('p_home')
go('customers', 'dark', 3); shot('p_customers'); go('customer|jora-test-bilal', 'dark', 5); shot('p_customer'); x = ui()
if 'Rs ' in x or 'No access' not in x: bad.append('a partial customer shows money')
tap('More options', 2); shot('p_menu'); sh('input keyevent 4'); time.sleep(1); tap('Collect payment', 2); shot('p_collect')
if not find('No access'): bad.append('collecting from a partial customer is open')
go('customer|jora-test-bilal', 'dark', 4); tap('Open ONU', 6); shot('p_onu')
if 'ali device_link' not in get('/asked') or find('Open ONU'): bad.append('Open ONU does not work for a partial customer')
go('customer|jora-test-bilal', 'dark', 4)
for n in range(3): sh('input swipe 540 1500 540 500 400'); time.sleep(1); shot('p_customer%d' % (n + 2))
go('customer|' + next(r for r in ['noul-sample-usman']), 'dark', 5); shot('p_full')
if 'Rs ' not in ui(): bad.append('a full customer shows no bill')
go('network', 'dark', 3); shot('p_network'); go('collect', 'dark', 3); shot('p_pick'); go('renew', 'dark', 3); shot('p_renew')
w = get('/asked'); print('ASKED', w)
if {x for x in w if x.startswith('line ')} - {'line ' + x for x in ('me', 'router', 'onus', 'onu', 'live_link', 'push_info', 'logout')} or any(x.startswith('ali ledger') and 'noul-' not in x for x in w): bad.append('asked for closed data: %s' % w)
c = sh('logcat -d -b crash'); print('CRASH LOG:', c[-6000:]); print('PROBLEMS:', bad); open('shots/result.json', 'w').write(json.dumps(dict(bad=bad, crash=c[-6000:]))); sys.exit(1 if bad or P in c else 0)
