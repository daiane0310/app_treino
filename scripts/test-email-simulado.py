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

    def corpo(self):
        limite = 8192
        if self.headers.get("Transfer-Encoding", "").lower() == "chunked":
            resultado = bytearray()
            while True:
                tamanho = int(self.rfile.readline(80).split(b";", 1)[0], 16)
                if tamanho == 0:
                    return bytes(resultado)
                if tamanho < 0 or len(resultado) + tamanho > limite:
                    raise ValueError("Tamanho inválido")
                resultado.extend(self.rfile.read(tamanho))
                if self.rfile.read(2) != b"\r\n":
                    raise ValueError("Chunk incompleto")
        tamanho = int(self.headers.get("Content-Length", "0"))
        if not 1 <= tamanho <= limite:
            raise ValueError("Tamanho inválido")
        return self.rfile.read(tamanho)

    def do_POST(self):
        if self.path != "/emails":
            self.send_error(404)
            return
        try:
            dados = json.loads(self.corpo())
        except ValueError:
            self.send_error(400)
            return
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
