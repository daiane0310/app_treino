import assert from 'node:assert/strict'

import { createHash } from 'node:crypto'

export function dadosSinteticos(referencia) {
  const base = 100_000_000 + createHash('sha256').update(referencia).digest().readUInt32LE() % 900_000_000
  const digitos = Array.from(String(base), Number)
  for (const tamanho of [9, 10]) {
    const soma = digitos.reduce((total, digito, i) => total + digito * (tamanho + 1 - i), 0)
    digitos.push((soma * 10) % 11 % 10)
  }
  return { cpf: digitos.join(''), nascimento: '1990-02-10' }
}

export async function obterEmail(email) {
  const origem = `http://127.0.0.1:${Number(process.env.KADY_TEST_EMAIL_PORT)}`
  for (let tentativa = 0; tentativa < 60; tentativa++) {
    const resp = await fetch(`${origem}/entrega?email=${encodeURIComponent(email)}`)
    assert(resp.ok)
    const { link } = await resp.json()
    if (link) {
      const url = new URL(link)
      assert.equal(url.origin, origem)
      const token = new URLSearchParams(url.hash.slice(1)).get('token')
      assert(/^[A-Za-z0-9_-]{43}$/.test(token))
      return { token, url }
    }
    await new Promise(resolver => setTimeout(resolver, 75))
  }
  assert.fail('Convite ou recuperação ausente no simulador')
}

export async function criarContaTeste(api, { email, nome, tipo, senha }) {
  const conta = await api('POST', '/usuarios', 201, { email, nome, tipo, ...dadosSinteticos(email) })
  const { token } = await obterEmail(email)
  await api('POST', '/auth/primeiro-acesso', 200, { token, senha, confirmacao: senha })
  return conta
}
