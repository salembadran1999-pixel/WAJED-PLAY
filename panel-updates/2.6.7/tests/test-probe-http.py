"""Use an isolated local fixture to test the transport primitive, never a real host."""
from http.server import BaseHTTPRequestHandler,ThreadingHTTPServer
import pathlib,threading,subprocess,json
root=pathlib.Path(__file__).resolve().parents[1]
class Fixture(BaseHTTPRequestHandler):
    def do_GET(self):
        if self.path=='/player_api.php':
            self.send_response(403);body=b'Forbidden'
        elif self.path=='/redirect':
            self.send_response(302);self.send_header('Location','http://127.0.0.1:1');body=b''
        elif self.path=='/large':
            self.send_response(200);body=b'x'*40000
        else:
            self.send_response(200);body=b'{"user_info":{"auth":0}}'
        self.send_header('Content-Length',str(len(body)));self.end_headers();self.wfile.write(body)
    def log_message(self,*a):pass
server=ThreadingHTTPServer(('127.0.0.1',0),Fixture)
threading.Thread(target=server.serve_forever,daemon=True).start()
try:
    code='require $argv[1]; $m=new ReflectionMethod(HostDiagnostics::class,"request"); echo json_encode($m->invoke(null,$argv[2],"127.0.0.1"));'
    def check(path):
        result=subprocess.run(['php','-r',code,str(root/'services/HostDiagnostics.php'),f'http://127.0.0.1:{server.server_port}'+path],capture_output=True,check=True)
        return json.loads(result.stdout)
    assert check('/')['json'] is True
    assert check('/player_api.php')['state']=='http_403'
    assert check('/redirect')['http']==302
    large=check('/large');assert large['http']==200 and not large['json']
    print('Local HTTP probe tests OK: JSON, 403, redirect not followed, bounded body')
finally:
    server.shutdown();server.server_close()
