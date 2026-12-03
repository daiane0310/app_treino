#!/usr/bin/env python3
"""Exercita o backend HTTP iniciado pelo script de testes, no loopback."""
import json
import sys
from urllib.error import HTTPError
from urllib.request import Request, urlopen


def request(port, method, path, expected, body=None, token=None):
    headers = {"Content-Type": "application/json"}
    if token:
        headers["Authorization"] = f"Bearer {token}"
    payload = json.dumps(body).encode() if body is not None else None
    url = f"http://127.0.0.1:{port}{path}"
    try:
        response = urlopen(Request(url, headers=headers, data=payload, method=method), timeout=5)
    except HTTPError as error:
        response = error
    with response:
        assert response.code == expected, f"{method} {path}: HTTP {response.code}, esperado {expected}"
        return json.load(response)


def main(port):
    admin = {"email": "admin@example.test", "senha": "senha-ficticia-ci"}
    aluno = {"nome": "Aluno CI", "email": "aluno@example.test", "senha": admin["senha"], "tipo": "ALUNO"}
    request(port, "POST", "/auth/login", 401, {**admin, "senha": "senha-incorreta"})
    request(port, "POST", "/usuarios", 401, aluno)
    login = request(port, "POST", "/auth/login", 200, admin)
    assert "senha" not in login
    created = request(port, "POST", "/usuarios", 201, aluno, login["token"])
    assert created["tipo"] == "ALUNO" and "senha" not in created
    request(port, "POST", "/usuarios", 409, aluno, login["token"])
    session = request(port, "POST", "/auth/login", 200, aluno)
    request(port, "POST", "/usuarios", 403, aluno, session["token"])
    profile = request(port, "GET", "/usuarios/me", 200, token=session["token"])
    assert profile["id"] == created["id"] and "senha" not in profile
    print("API HTTP local: login, cadastro, conflito e permissões aprovados.")


if __name__ == "__main__":
    main(int(sys.argv[1]))
