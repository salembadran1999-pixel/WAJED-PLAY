"""Integration test: synthetic local Xtream provider and disposable database only."""
import hashlib
import json
import pathlib
import shutil
import socket
import sqlite3
import subprocess
import tempfile
import threading
import time
import urllib.error
import urllib.request
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import urlparse, parse_qs

root = pathlib.Path(__file__).resolve().parents[1]
password = 'fixture-password-never-log'
class Provider(BaseHTTPRequestHandler):
    def do_GET(self):
        accepted = parse_qs(urlparse(self.path).query).get('username') == ['allowed']
        body = b'{"user_info":{"auth":1,"status":"Active"}}' if accepted else b'<html>Forbidden</html>'
        self.send_response(200 if accepted else 403)
        self.send_header('Content-Length', str(len(body)))
        self.end_headers(); self.wfile.write(body)
    def log_message(self, *args): pass

with tempfile.TemporaryDirectory() as td:
    dest = pathlib.Path(td)
    for name in ['api', 'services', 'database']: (dest/name).mkdir()
    shutil.copyfile(root/'api/index.php', dest/'api/index.php')
    shutil.copyfile(root.parent/'2.6.6/services/StreamCompatibility.php', dest/'services/StreamCompatibility.php')
    # Stand-in for the existing activation service. No production key or DB enters CI.
    (dest/'services/ActivationService.php').write_text("""<?php
    final class ActivationService {
      public static function normalize(string $s):string{return strtoupper(trim($s));}
      public static function isValid(string $s):bool{return preg_match('/^[A-Z0-9-]{4,24}$/D',$s)===1;}
      public static function hashCode(string $s):string{return hash('sha256',$s);}
    }""")
    provider = ThreadingHTTPServer(('127.0.0.1',0),Provider)
    threading.Thread(target=provider.serve_forever,daemon=True).start()
    with socket.socket() as sock:
        sock.bind(('127.0.0.1',0)); port=sock.getsockname()[1]
    db=sqlite3.connect(dest/'database/wajed.sqlite')
    db.executescript("""
      CREATE TABLE packages(id INTEGER PRIMARY KEY,name TEXT,status TEXT,validity_days INTEGER,activated_at TEXT,expires_at TEXT,code_hash TEXT);
      CREATE TABLE hosts(id INTEGER PRIMARY KEY,name TEXT,base_url TEXT,status TEXT,priority INTEGER);
      CREATE TABLE package_hosts(package_id INTEGER,host_id INTEGER,is_primary INTEGER,priority INTEGER,is_enabled INTEGER);
      CREATE TABLE wajed_direct_host(host_id INTEGER PRIMARY KEY,enabled INTEGER);
      CREATE TABLE wajed_stream_check(host_id INTEGER PRIMARY KEY,result TEXT,checked_at INTEGER);
    """)
    for i, code, status, expiry in [(1,'VALID-CODE','active','2099-01-01'),(2,'DISABLED-CODE','inactive','2099-01-01'),(3,'EXPIRED-CODE','active','2000-01-01')]:
        db.execute('INSERT INTO packages VALUES(?,?,?,?,?,?,?)',(i, 'fixture',status,30,'2020-01-01',expiry,hashlib.sha256(code.encode()).hexdigest()))
        db.execute('INSERT INTO package_hosts VALUES(?,?,?,?,?)',(i,1,1,0,1))
    db.execute('INSERT INTO hosts VALUES(?,?,?,?,?)',(1,'fixture',f'http://127.0.0.1:{provider.server_port}','active',0))
    db.commit()
    with (dest/'php.stderr').open('w+') as stderr:
        php=subprocess.Popen(['php','-d','error_log=','-d','log_errors=1','-S',f'127.0.0.1:{port}','-t',td],stdout=subprocess.DEVNULL,stderr=stderr)
        try:
            url=f'http://127.0.0.1:{port}/api/index.php?route='
            def call(path,payload=None):
                req=urllib.request.Request(url+path,data=None if payload is None else json.dumps(payload).encode(),headers={'Content-Type':'application/json'})
                try: r=urllib.request.urlopen(req,timeout=10)
                except urllib.error.HTTPError as e: r=e
                with r:
                    assert r.headers.get('Content-Type').startswith('application/json'),r.headers
                    result=json.load(r)
                    if r.status>=400: assert result['request_id']==r.headers.get('X-WAJED-Request-ID')
                    return r.status,result
            for _ in range(100):
                try:
                    if call('health')[0]==200: break
                except (OSError,urllib.error.URLError): time.sleep(.05)
            else: raise AssertionError('PHP server failed to start')
            assert call('health')[1]['activation_hotfix']=='2.6.6-hf1'
            def resolve(code='VALID-CODE',username='denied',capability=True):
                return call('resolve',dict(activation_code=code,username=username,password=password,direct_auth_v1=capability))
            assert call('resolve',{})[0]==422
            status, data = resolve(); assert status==403 and data['error']=='xtream_http_403',(status,data)
            assert resolve(username='allowed')[1]['verification']=='panel_verified'
            db.execute('INSERT INTO wajed_direct_host VALUES(1,1)');db.commit()
            assert resolve()[1]['verification']=='client_required'
            assert resolve(capability=False)[0]==409
            assert resolve(code='INVALID-CODE')[0]==401
            assert resolve(code='DISABLED-CODE')[0]==403
            assert resolve(code='EXPIRED-CODE')[0]==403
            log=dest/'database/wajed-activation.log'
            text=log.read_text()
            assert 'http_403' in text and 'client_auth_required' not in text and 'direct_route_issued' in text
            assert password not in text and 'VALID-CODE' not in text
            db.execute('DELETE FROM wajed_direct_host');db.commit()
            log.unlink();log.mkdir()
            assert resolve()[0]==403 # unavailable diagnostics do not stop activation
            log.rmdir()
            db.execute('DROP TABLE packages');db.commit()
            assert resolve()[0]==500
            assert 'resolve_failure' in log.read_text()
            stderr.flush();stderr.seek(0)
            output=stderr.read()
            assert 'WAJED Xtream host=' not in output and 'WAJED resolve failure:' not in output and password not in output
            print('Activation HTTP integration tests OK: 403 JSON, 200 approved, direct opt-in, legacy rejection, invalid/disabled/expired packages, unwritable logs, controlled 500')
        finally:
            php.terminate(); php.wait(timeout=10)
            provider.shutdown();provider.server_close();db.close()
