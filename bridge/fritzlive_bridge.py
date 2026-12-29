#!/usr/bin/env python3
import argparse
import ast
import csv
import hmac
import io
import ipaddress
import json
import os
from pathlib import Path
import re
import ssl
from datetime import datetime
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from threading import BoundedSemaphore

RFC1918 = tuple(map(ipaddress.IPv4Network, ('10.0.0.0/8','172.16.0.0/12','192.168.0.0/16')))
HEADER = ['zeit','ip','mac','name','domain','kategorie','dienst']
MAX_BYTES, MAX_EVENTS = 512 * 1024, 600


def rules_from(source):
    for node in ast.parse(source.read_text(encoding='utf-8')).body:
        if isinstance(node, ast.Assign) and any(isinstance(t, ast.Name) and t.id == 'CATS' for t in node.targets):
            return [(name, re.compile(pattern, re.I), category) for name, pattern, category in ast.literal_eval(node.value)]
    raise ValueError('Keine CATS-Liste in fritzlive.py gefunden')


def read_names(path):
    try:
        with path.open(encoding='utf-8-sig', newline='') as f:
            return {k.strip().lower(): v.strip() for row in csv.reader(f)
                    if len(row) == 2 for k, v in [row] if k.strip() and not k.lstrip().startswith('#')}
    except FileNotFoundError:
        return {}


def snapshot(path, names, rules):
    with path.open('rb') as f:
        info = os.fstat(f.fileno())
        start = max(0, info.st_size - MAX_BYTES)
        f.seek(start)
        raw = f.read(info.st_size - start)
    if start:
        raw = raw.partition(b'\n')[2]
    raw = raw[:raw.rfind(b'\n')+1]
    rows = csv.reader(io.StringIO(raw.decode('utf-8', errors='replace')))
    events = []
    for row in rows:
        if len(row) == 4:
            t, ip, mac, dom = row
            label = ''
        elif len(row) == 5:
            t, ip, mac, label, dom = row
        else:
            continue
        try:
            ipaddress.ip_address(ip)
        except ValueError:
            continue
        if not dom.strip() or max(map(len,row)) > 1024:
            continue
        label = names.get(mac.lower()) or (label if label not in (ip,mac) else '') or names.get(ip.lower()) or label or ip
        dom = dom.strip()
        service, kind = next(((n, c) for n, rx, c in rules if rx.search(dom)), ('','Unklassifiziert'))
        if kind == 'Umgehung':
            kind = 'VPN/DoH-Hinweis'
        if dom.lower().rstrip('.').endswith('.local'):
            kind, service = 'Lokal', ''
        events.append(dict(zip(HEADER, (t,ip,mac,label,dom,kind,service))))
    return {'events': events[-MAX_EVENTS:], 'limit': MAX_EVENTS,
            'modified': datetime.fromtimestamp(info.st_mtime).astimezone().isoformat(timespec='seconds')}


class Server(ThreadingHTTPServer):
    daemon_threads = True
    slots = BoundedSemaphore(6)

    def get_request(self):
        sock, addr = super().get_request()
        try:
            sock.settimeout(4)
            return self.tls.wrap_socket(sock, server_side=True), addr
        except OSError:
            sock.close()
            raise

    def process_request(self, request, address):
        if not self.slots.acquire(blocking=False):
            self.shutdown_request(request)
            return
        try:
            super().process_request(request, address)
        except BaseException:
            self.slots.release()
            raise

    def process_request_thread(self, request, address):
        try:
            super().process_request_thread(request, address)
        finally:
            self.slots.release()


class Handler(BaseHTTPRequestHandler):
    def log_message(self, *_):
        pass

    def headers_for(self, kind, size):
        self.send_response(200)
        self.send_header('Content-Type', kind)
        self.send_header('Content-Length', str(size))
        self.send_header('Cache-Control', 'no-store')
        self.send_header('X-Content-Type-Options', 'nosniff')
        self.end_headers()

    def do_GET(self):
        expected = b'Bearer ' + self.server.token
        actual = self.headers.get('Authorization','').encode('latin1',errors='replace')
        if not hmac.compare_digest(expected, actual):
            self.send_error(401, 'Unauthorized')
            return
        try:
            if self.path == '/v1/live':
                payload = snapshot(self.server.csv_path, read_names(self.server.names), self.server.rules)
                data = json.dumps(payload, ensure_ascii=False).encode('utf-8')
                self.headers_for('application/json; charset=utf-8', len(data))
                self.wfile.write(data)
            elif self.path == '/v1/log':
                with self.server.csv_path.open('rb') as f:
                    remaining = os.fstat(f.fileno()).st_size
                    self.headers_for('text/csv; charset=utf-8', remaining)
                    while remaining:
                        chunk = f.read(min(65536,remaining))
                        if not chunk:
                            break
                        self.wfile.write(chunk)
                        remaining -= len(chunk)
            else:
                self.send_error(404)
        except FileNotFoundError:
            self.send_error(404, 'CSV not found')
        except (BrokenPipeError, ConnectionResetError, TimeoutError, ssl.SSLError):
            pass
        except OSError:
            self.send_error(500, 'CSV not readable')


def main():
    p = argparse.ArgumentParser(description='HTTPS-Lesezugriff auf fritzlive.py-CSV im eigenen LAN')
    p.add_argument('--bind',type=ipaddress.IPv4Address,required=True)
    p.add_argument('--port',type=int,default=8765)
    p.add_argument('--project',type=Path,default=Path.home()/'fritzlive')
    p.add_argument('--csv',type=Path)
    p.add_argument('--cert',type=Path,required=True)
    p.add_argument('--key',type=Path,required=True)
    p.add_argument('--token-file',type=Path,required=True)
    args = p.parse_args()
    if not any(args.bind in net for net in RFC1918):
        p.error('--bind muss die private IPv4-Adresse des Linux-Rechners sein')
    for private_file in (args.key,args.token_file):
        if private_file.stat().st_mode & 0o077:
            p.error(f'Datei muss privat sein: chmod 600 {private_file}')
    token = args.token_file.read_bytes().strip()
    if not re.fullmatch(rb'[A-Fa-f0-9]{64}',token):
        p.error('Token-Datei: 64 Hex-Zeichen erwartet (openssl rand -hex 32)')
    tls = ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER)
    tls.minimum_version = ssl.TLSVersion.TLSv1_2
    tls.load_cert_chain(args.cert,args.key)
    rules = rules_from(args.project/'fritzlive.py')
    with Server((str(args.bind),args.port),Handler) as server:
        server.tls, server.rules, server.token = tls, rules, token
        server.csv_path = args.csv or args.project/'fritzlive_out/dns.csv'
        server.names = args.project/'namen.txt'
        print(f'FritzLive-Bridge: https://{args.bind}:{args.port} | CSV: {server.csv_path}',flush=True)
        try:
            server.serve_forever()
        except KeyboardInterrupt:
            pass


if __name__ == '__main__':
    main()
