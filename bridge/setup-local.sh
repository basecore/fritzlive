#!/usr/bin/env bash
set -euo pipefail
if [[ $# != 1 ]]; then echo "Aufruf: bash bridge/setup-local.sh PRIVATE_PC_IPV4" >&2; exit 2; fi
IP="$1"
python3 - "$IP" <<'PY'
import ipaddress,sys
try:
    x=ipaddress.IPv4Address(sys.argv[1])
    if not any(x in ipaddress.IPv4Network(n) for n in ('10.0.0.0/8','172.16.0.0/12','192.168.0.0/16')):
        raise ValueError()
except ValueError:
    sys.exit('Private IPv4-Adresse des PCs erforderlich')
PY
umask 077
DIR="$HOME/.config/fritzlive-android"
mkdir -p "$DIR"
if [[ -e "$DIR/bridge.crt" || -e "$DIR/bridge.key" || -e "$DIR/bridge.token" ]]; then
    echo "Einrichtung existiert bereits: $DIR — nichts überschrieben."; exit 1
fi
openssl req -x509 -newkey rsa:2048 -nodes -days 365 \
    -subj '/CN=FritzLive Bridge' -addext "subjectAltName=IP:$IP" \
    -keyout "$DIR/bridge.key" -out "$DIR/bridge.crt"
openssl rand -hex 32 > "$DIR/bridge.token"
printf '\nEinrichtung bereit: %s\nNur bridge.crt aufs Handy übertragen. bridge.key bleibt auf dem PC.\n' "$DIR"
