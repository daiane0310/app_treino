#!/usr/bin/env python3
"""Recebe, apenas no loopback descartável, e-mails sintéticos dos testes."""
import collections
import json
import sys
import threading
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import parse_qs, urlsplit

caixa = collections.defaultdict(collections.deque)
trava = threading.Lock()


class Simulador(BaseHTTPRequestHandler):
    def log_message(self, *_):
        pass

    def do_POST(self):
        tamanho = int(self.headers.get("Content-Length", "0"))
        if self.path != "/emails" or not 1 <= tamanho <= 8192:
            self.send_error(400)
            return
        dados = json.loads(self.rfile.read(tamanho))
        endereco = dados["to"][0]
        if not endereco.endswith("@example.test"):
            self.send_error(400)
            return
        with trava:
            caixa[endereco].append(dados["text"].splitlines()[-1])
        self.send_response(202)
        self.end_headers()

    def do_GET(self):
        pedido = urlsplit(self.path)
        if pedido.path != "/entrega":
            self.send_error(404)
            return
        endereco = parse_qs(pedido.query).get("email", [""])[0]
        with trava:
            entregas = caixa.get(endereco)
            link = entregas.popleft() if entregas else None
            if entregas is not None and not entregas:
                del caixa[endereco]
        self.send_response(200)
        self.send_header("Content-Type", "application/json")
        self.end_headers()
        self.wfile.write(json.dumps({"link": link}).encode())


with ThreadingHTTPServer(("127.0.0.1", 0), Simulador) as servidor:
    with open(sys.argv[1], "w", encoding="utf-8") as arquivo:
        arquivo.write(str(servidor.server_port))
    servidor.serve_forever()
