#!/usr/bin/env python3
"""Exercita o backend HTTP iniciado pelo script de testes, no loopback."""
import json
import os
import time
from urllib.parse import parse_qs, quote, urlsplit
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


def email_link(email):
    porta = int(os.environ["KADY_TEST_EMAIL_PORT"])
    for _ in range(60):
        entrega = request(porta, "GET", f"/entrega?email={quote(email)}", 200)
        if entrega["link"]:
            url = urlsplit(entrega["link"])
            assert url.hostname == "127.0.0.1" and url.port == porta
            return parse_qs(url.fragment)["token"][0]
        time.sleep(0.075)
    raise AssertionError("E-mail de teste não recebido")


def main(port):
    admin = {"email": "admin@example.test", "senha": "senha-ficticia-ci"}
    aluno = {"nome": "Aluno CI", "email": "aluno@example.test", "cpf": "529.982.247-25",
             "nascimento": "2001-01-31", "tipo": "ALUNO"}
    aluno_login = {"email": aluno["email"], "senha": admin["senha"]}
    senha = {"senha": admin["senha"], "confirmacao": admin["senha"]}
    request(port, "POST", "/auth/login", 401, {**admin, "senha": "senha-incorreta"})
    request(port, "POST", "/usuarios", 401, aluno)
    token = request(port, "POST", "/auth/login", 200, admin)["token"]
    created = request(port, "POST", "/usuarios", 201, aluno, token)
    assert created["status"] == "AGUARDANDO_ATIVACAO" and "senha" not in created and "cpf" not in created
    request(port, "POST", "/usuarios", 409, {**aluno, "email": "ALUNO@EXAMPLE.TEST"}, token)
    request(port, "POST", "/usuarios", 409, {**aluno, "email": "cpf-duplicado@example.test"}, token)
    request(port, "POST", "/auth/login", 401, aluno_login)
    id = created["id"]
    caminho = f"/admin/usuarios/{id}"
    antigo = email_link(aluno["email"])
    request(port, "POST", caminho + "/convite", 202, token=token)
    novo = email_link(aluno["email"])
    request(port, "POST", "/auth/primeiro-acesso", 400, {**senha, "token": antigo})
    request(port, "POST", "/auth/primeiro-acesso", 200, {**senha, "token": novo})
    request(port, "POST", "/auth/primeiro-acesso", 400, {**senha, "token": novo})
    sessao = request(port, "POST", "/auth/login", 200, aluno_login)["token"]
    request(port, "POST", "/usuarios", 403, aluno, sessao)
    request(port, "GET", caminho + "/conta", 403, token=sessao)
    perfil = request(port, "GET", "/usuarios/me", 200, token=sessao)
    assert perfil["id"] == id and "senha" not in perfil and "cpf" not in perfil
    alterado = {**aluno, "email": "aluno-renomeado@example.test", "nome": "Aluno CI Renomeado"}
    request(port, "PUT", caminho + "/conta", 200, alterado, token)
    assert request(port, "GET", "/usuarios/me", 200, token=sessao)["email"] == alterado["email"]
    resposta = request(port, "POST", "/auth/recuperacao", 202, {"email": alterado["email"]})
    assert resposta == request(port, "POST", "/auth/recuperacao", 202, {"email": "inexistente@example.test"})
    recuperacao = email_link(alterado["email"])
    request(port, "POST", "/auth/primeiro-acesso", 400, {**senha, "token": recuperacao})
    request(port, "POST", "/auth/redefinir-senha", 200, {**senha, "token": recuperacao})
    request(port, "GET", "/usuarios/me", 401, token=sessao)
    aluno_login = {**aluno_login, "email": alterado["email"]}
    sessao = request(port, "POST", "/auth/login", 200, aluno_login)["token"]
    request(port, "POST", caminho + "/senha", 200, senha, token)
    request(port, "GET", "/usuarios/me", 401, token=sessao)
    sessao = request(port, "POST", "/auth/login", 200, aluno_login)["token"]
    request(port, "POST", caminho + "/desativar", 200, token=token)
    request(port, "GET", "/usuarios/me", 401, token=sessao)
    request(port, "POST", "/auth/login", 401, aluno_login)
    request(port, "POST", caminho + "/ativar", 200, token=token)
    request(port, "POST", "/auth/login", 200, aluno_login)
    request(port, "GET", "/usuarios/me", 401, token=sessao)
    admin_id = request(port, "GET", "/usuarios/me", 200, token=token)["id"]
    request(port, "POST", f"/admin/usuarios/{admin_id}/desativar", 409, token=token)
    auditoria = request(port, "GET", caminho + "/auditoria", 200, token=token)
    assert [a["acao"] for a in auditoria] == ["REATIVACAO", "DESATIVACAO", "REDEFINICAO_ADMINISTRATIVA",
                                               "EDICAO_COM_EMAIL", "REENVIO_CONVITE", "CADASTRO"]
    print("API HTTP local: conta, convite, recuperação, revogação e permissões aprovados.")


if __name__ == "__main__":
    main(int(sys.argv[1]))
