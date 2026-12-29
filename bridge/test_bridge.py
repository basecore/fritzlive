import csv
import http.client
from pathlib import Path
import shutil
import ssl
import subprocess
import tempfile
import threading
import unittest
from fritzlive_bridge import Server, Handler, read_names, rules_from, snapshot

class BridgeTests(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.dir = Path(self.tmp.name)
        self.csv = self.dir/'dns.csv'
        self.source = self.dir/'fritzlive.py'
        self.names = self.dir/'namen.txt'
        self.source.write_text("CATS = [('Netflix', r'netflix\\.com', 'Streaming'), ('VPN/DoH',r'dns\\.google','Umgehung')]\nraise Exception('not executed')\n")
        self.names.write_text('AA:BB:CC:DD:EE:FF,Handy\n192.168.178.4,IP-Fallback\n')
        self.csv.write_text('zeit,ip,mac,name,domain\n1,2001:db8::1,aa:bb:cc:dd:ee:ff,www.netflix.com\n2,192.168.178.4,11:22:33:44:55:66,,_demo.local\n3,192.168.178.9,22:22:33:44:55:66,PC,dns.google\n4,192.168.178.7,a,b,incomplete')
        self.rules = rules_from(self.source)

    def test_formats_and_categories(self):
        data = snapshot(self.csv,read_names(self.names),self.rules)
        self.assertEqual(len(data['events']),3)
        self.assertEqual([(e['name'], e['kategorie']) for e in data['events']], [('Handy','Streaming'),('IP-Fallback','Lokal'),('PC','VPN/DoH-Hinweis')])

    def test_event_limit(self):
        with self.csv.open('w',newline='') as f:
            w=csv.writer(f)
            for i in range(650): w.writerow([i,'192.168.178.4','11:22:33:44:55:66','example.org'])
        data=snapshot(self.csv,{},self.rules)
        self.assertEqual(len(data['events']),600)
        self.assertEqual(data['events'][0]['zeit'],'50')
        self.assertEqual(data['events'][-1]['zeit'],'649')

    @unittest.skipUnless(shutil.which('openssl'),'openssl fehlt')
    def test_https_access_and_export(self):
        cert,key=self.dir/'test.crt',self.dir/'test.key'
        subprocess.run(['openssl','req','-x509','-newkey','rsa:2048','-nodes','-days','1','-subj','/CN=localhost','-addext','subjectAltName=IP:127.0.0.1','-keyout',str(key),'-out',str(cert)],check=True,capture_output=True)
        with Server(('127.0.0.1',0),Handler) as server:
            server.tls=ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER)
            server.tls.load_cert_chain(cert,key)
            server.token=b'a'*64
            server.rules=self.rules;server.csv_path=self.csv;server.names=self.names
            bg=threading.Thread(target=server.serve_forever,daemon=True);bg.start()
            try:
                for path, headers, expected in [('/v1/live',{},401),('/v1/live',{'Authorization':'Bearer '+'a'*64},200),('/v1/log',{'Authorization':'Bearer '+'a'*64},200)]:
                    ctx=ssl.create_default_context(cafile=str(cert))
                    conn=http.client.HTTPSConnection('127.0.0.1',server.server_port,context=ctx,timeout=4)
                    try:
                        conn.request('GET',path,headers=headers)
                        response=conn.getresponse();data=response.read()
                        self.assertEqual(response.status,expected)
                        if path=='/v1/log': self.assertEqual(data,self.csv.read_bytes())
                        elif expected==200: self.assertIn(b'netflix.com',data)
                    finally: conn.close()
            finally: server.shutdown();bg.join()
