#!/bin/bash
# Installs the Airlinks alert program on the VPS. Run:  sudo bash install.sh        Remove:  sudo bash install.sh remove
# It adds one service and one nginx location. The device pages keep working as before.
set -euo pipefail
[ "$(id -u)" = 0 ] || { echo "Run it with sudo."; exit 1; }
LOC=/etc/nginx/snippets/onu-locations.conf; HERE=https://raw.githubusercontent.com/mnasaim7/livetv/airlinks-app/vps
strip() { sed -i '/# airlinks-alert start/,/# airlinks-alert end/d' "$LOC"; }
if [ "${1:-}" = remove ]; then
  systemctl disable --now airlinks-alert 2>/dev/null || true; rm -f /etc/systemd/system/airlinks-alert.service /etc/airlinks-alert.env /etc/airlinks-live.env /usr/local/lib/airlinks-alert.py; strip; nginx -t && systemctl reload nginx; systemctl daemon-reload; echo "Removed."; exit
fi
[ -f "$LOC" ] || { echo "$LOC was not found. Nothing was changed."; exit 1; }
# the secret that the billing server and this machine already share
SECRET=$(grep -rhoP 'secure_link_md5\s+"[^"]*\s\K[^"\s]+(?=")' /etc/nginx/ | sort -u); [ -n "$SECRET" ] && [ "$(wc -l <<<"$SECRET")" = 1 ] || { echo "The shared secret was not found in nginx. Nothing was changed."; exit 1; }
# the router is the gateway of the device network
ROUTER=${ROUTER_IP:-$(ip -4 route show 10.5.5.0/24 | grep -oP 'via \K[0-9.]+' | head -1)}; [ -n "$ROUTER" ] || { echo "The way to the router was not found (is ZeroTier on?). Nothing was changed."; exit 1; }
command -v ping >/dev/null || apt-get install -y -q iputils-ping; command -v openssl >/dev/null || apt-get install -y -q openssl
T=$(mktemp); if [ -f "$(dirname "$0")/airlinks-alert.py" ]; then cp "$(dirname "$0")/airlinks-alert.py" "$T"; else curl -fsSL "$HERE/airlinks-alert.py" -o "$T"; fi
python3 -m py_compile "$T"; install -m 755 "$T" /usr/local/lib/airlinks-alert.py; rm -f "$T"
L=/etc/airlinks-live.env
[ -f "$L" ] || ( umask 077; printf 'ROS_USER=airlinks-live\nROS_PASS=%s\nOLT_IP=10.20.30.200\nOLT_COMMUNITY=%s\n' "$(openssl rand -hex 16)" "${OLT_COMMUNITY:-public}" > "$L" )
( umask 077; printf 'ROUTER_IP=%s\nALERT_KEY=%s\n' "$ROUTER" "$(printf 'alert|%s' "$SECRET" | sha256sum | cut -d' ' -f1)" > /etc/airlinks-alert.env )
cat > /etc/systemd/system/airlinks-alert.service <<'U'
[Unit]
Description=Airlinks router watch and notifications
After=network-online.target zerotier-one.service
Wants=network-online.target
[Service]
EnvironmentFile=/etc/airlinks-alert.env
EnvironmentFile=-/etc/airlinks-live.env
ExecStart=/usr/bin/python3 -u /usr/local/lib/airlinks-alert.py
DynamicUser=yes
StateDirectory=airlinks-alert
StateDirectoryMode=0700
AmbientCapabilities=CAP_NET_RAW
CapabilityBoundingSet=CAP_NET_RAW
ProtectSystem=strict
ProtectHome=yes
MemoryMax=120M
Restart=always
RestartSec=3
[Install]
WantedBy=multi-user.target
U
B=$(mktemp); cp "$LOC" "$B"; strip
cat >> "$LOC" <<'N'
# airlinks-alert start
location ^~ /_alert/ {
    client_max_body_size 64k;
    proxy_pass http://127.0.0.1:8095/;
    proxy_http_version 1.1;
    proxy_set_header Connection "";
    proxy_connect_timeout 3s;
    proxy_read_timeout 60s;
    access_log off;
}
location ^~ /_live/ {
    proxy_pass http://127.0.0.1:8095/live/;
    proxy_http_version 1.1;
    proxy_set_header Connection "";
    proxy_buffering off;
    gzip off;
    proxy_connect_timeout 3s;
    proxy_read_timeout 60s;
    access_log off;
}
# airlinks-alert end
N
if ! nginx -t 2>/tmp/ngx; then cat /tmp/ngx; cp "$B" "$LOC"; echo "nginx did not accept the change; it was put back."; exit 1; fi
systemctl daemon-reload; systemctl enable -q airlinks-alert; systemctl restart airlinks-alert; systemctl reload nginx; sleep 12
. /etc/airlinks-alert.env
echo "Router $ROUTER: $(curl -s -H "X-Alert-Key: $ALERT_KEY" http://127.0.0.1:8095/state | grep -oP '"state": *"\K[a-z]+' || echo "no answer yet")"
systemctl is-active airlinks-alert && echo "Installed."
