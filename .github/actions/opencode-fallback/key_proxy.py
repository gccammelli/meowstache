#!/usr/bin/env python3
"""Hold the OpenCode key and forward model requests, so the agent never sees the key.

Reads the key from stdin, listens on 127.0.0.1 and prints the port. Only /v1/... paths are forwarded,
only to the OpenCode Go endpoint, and whatever credential the caller sent is replaced.
"""
import http.client
import re
import sys
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

UPSTREAM_HOST = 'opencode.ai'
UPSTREAM_PREFIX = '/inference/go/openai/v1'
PATH = re.compile(r'/v1(/[A-Za-z0-9_-]+)+(\?[A-Za-z0-9_=&.-]*)?')
DROP = {'host', 'authorization', 'x-api-key', 'content-length', 'connection', 'accept-encoding', 'transfer-encoding',
        'proxy-authorization', 'cookie'}
MAX_BODY = 32 * 1024 * 1024
KEY = sys.stdin.readline().strip()


class Handler(BaseHTTPRequestHandler):
    protocol_version = 'HTTP/1.1'
    timeout = 120  # a caller that stalls mid-request is dropped

    def forward(self):
        self.close_connection = True
        length = self.headers.get('Content-Length') or '0'
        if (not PATH.fullmatch(self.path) or 'chunked' in self.headers.get('Transfer-Encoding', '').lower()
                or not length.isdigit() or int(length) > MAX_BODY):
            self.send_error(404)
            return
        body = self.rfile.read(int(length))
        headers = {k: v for k, v in self.headers.items() if k.lower() not in DROP}
        headers.update({'Authorization': 'Bearer ' + KEY, 'Content-Length': str(len(body)), 'Accept-Encoding': 'identity'})
        upstream = http.client.HTTPSConnection(UPSTREAM_HOST, timeout=900)
        try:
            upstream.request(self.command, UPSTREAM_PREFIX + self.path[3:], body, headers)
            reply = upstream.getresponse()
            self.send_response(reply.status)
            for name, value in reply.getheaders():
                if name.lower() not in ('transfer-encoding', 'connection', 'content-length', 'set-cookie'):
                    self.send_header(name, value)
            self.send_header('Connection', 'close')
            self.end_headers()
            while chunk := reply.read1(65536):
                self.wfile.write(chunk)
                self.wfile.flush()
        except OSError:
            pass
        finally:
            upstream.close()

    do_GET = do_POST = forward

    def log_message(self, *args):
        pass


if __name__ == '__main__':
    if not KEY:
        sys.exit('No key on stdin')
    server = ThreadingHTTPServer(('127.0.0.1', 0), Handler)
    print(server.server_address[1], flush=True)
    server.serve_forever()
