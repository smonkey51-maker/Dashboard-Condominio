import http.server, functools
class S(http.server.SimpleHTTPRequestHandler):
    def do_POST(self):
        self.rfile.read(int(self.headers.get('Content-Length') or 0))
        self.send_response(200); self.send_header('Content-Length', '2'); self.end_headers(); self.wfile.write(b'{}')
http.server.ThreadingHTTPServer(('', 8000), functools.partial(S, directory='.prova/www')).serve_forever()
