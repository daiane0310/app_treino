import { criarContaTeste } from './contas-real-support.mjs'
import assert from 'node:assert/strict'
import { mkdir } from 'node:fs/promises'
import { resolve } from 'node:path'
import { chromium } from 'playwright'
import { createServer } from 'vite'

export async function comApp(porta, pasta, teste) {
  const port = Number(porta)
  assert(Number.isInteger(port) && port > 1024 && port <= 65535)
  const backend = `http://127.0.0.1:${port}`
  const senha = 'senha-ficticia-ci'
  const servidor = await createServer({ envFile: false, server: { host: '127.0.0.1', port: 0, proxy: {
    '/api': { target: backend, rewrite: url => url.slice(4) || '/' },
  } } })
  servidor.config.env.VITE_API_URL = '/api'
  let browser
  try {
    await servidor.listen()
    browser = await chromium.launch({ executablePath: process.env.PLAYWRIGHT_CHROMIUM_EXECUTABLE || undefined })
    const baseURL = servidor.resolvedUrls.local[0]
    const destino = resolve('..', 'target', pasta)
    await mkdir(destino, { recursive: true })

    async function api(method, path, status, token, body) {
      const res = await fetch(backend + path, {
        method,
        headers: { 'Content-Type': 'application/json', ...(token && { Authorization: `Bearer ${token}` }) },
        body: body === undefined ? undefined : JSON.stringify(body),
      })
      if (Array.isArray(status)) {
        assert(status.includes(res.status), `${method} ${path}: HTTP ${res.status}`)
        return res.status
      }
      assert.equal(res.status, status, `${method} ${path}`)
      return res.json()
    }

    async function login(email) {
      return (await api('POST', '/auth/login', 200, undefined, { email, senha })).token
    }

    const criarConta = (admin, dados) => criarContaTeste((method, path, status, body) => api(method, path, status, admin, body), dados)

    async function criarDados(prefixo) {
      const admin = await login('admin@example.test')
      const criar = (nome, sufixo, tipo) => criarConta(admin, {
        nome, tipo, senha, email: `${prefixo}-${sufixo}@example.test`,
      })
      const aluno = await criar('Ana Martins', 'aluna', 'ALUNO')
      const personal = await criar('Gabriel Costa', 'personal', 'PERSONAL')
      await api('POST', `/personais/${personal.id}/alunos/${aluno.id}`, 201, admin)
      const catalogo = await api('GET', '/exercicios', 200, admin)
      let exercicio = catalogo.find(item => item.nome === 'Agachamento livre')
      if (!exercicio) {
        exercicio = await api('POST', '/exercicios', 201, admin, {
          nome: 'Agachamento livre', descricao: 'Movimento com barra', ativo: true,
        })
      }
      const tokenPersonal = await login(personal.email)
      const tokenAluno = await login(aluno.email)
      const treino = await api('POST', `/alunos/${aluno.id}/treinos`, 201, tokenPersonal, {
        nome: 'Treino de pernas', descricao: 'Força e controle', ativo: true, diasSemana: ['MONDAY', 'FRIDAY'],
      })
      await api('POST', `/treinos/${treino.id}/exercicios`, 201, tokenPersonal, {
        exercicioId: exercicio.id, ordem: 1, observacoes: 'Controle a descida.',
        seriesPrescritas: [{ numeroSerie: 1, repeticoes: 12, carga: 20 }, { numeroSerie: 2, repeticoes: 10, carga: 22 }],
      })
      async function registrar({ carga = 20, finalizar = true } = {}) {
        const exec = await api('POST', `/treinos/${treino.id}/execucoes`, 201, tokenAluno)
        const detalhe = await api('GET', `/execucoes/${exec.id}`, 200, tokenAluno)
        await api('PUT', `/execucoes/${exec.id}/exercicios/${detalhe.exercicios[0].id}`, 200, tokenAluno, {
          versaoEsperada: 0, series: [
            { numeroSerie: 1, repeticoes: 11, cargaUtilizada: carga, concluida: true },
            { numeroSerie: 2, repeticoes: 9, cargaUtilizada: carga + 2, concluida: true },
          ],
        })
        if (finalizar) await api('POST', `/execucoes/${exec.id}/finalizar`, 200, tokenAluno)
        return exec
      }
      return { aluno, personal, treino, exercicio, tokenAluno, tokenPersonal, registrar }
    }

    async function abrir(email, caminho) {
      const page = await browser.newPage({ baseURL })
      page.setDefaultTimeout(12_000)
      await page.goto('/login')
      await page.locator('#email').fill(email)
      await page.locator('#senha').fill(senha)
      await page.getByRole('button', { name: 'Entrar', exact: true }).click()
      await page.waitForURL(url => url.pathname === caminho)
      return page
    }

    async function capturar(page, telas) {
      for (const [width, height, nome] of [[360, 800, 'mobile'], [768, 1024, 'tablet'], [1440, 900, 'desktop']]) {
        await page.setViewportSize({ width, height })
        for (const [arquivo, caminho, preparar] of telas) {
          await page.goto(caminho)
          await preparar(page)
          assert.equal(await page.evaluate(() => document.documentElement.scrollWidth), width, `${caminho} a ${width}px`)
          if (nome !== 'tablet' || ['fichas-screenshots', 'catalogo-screenshots', 'vinculos-screenshots', 'midias-screenshots'].includes(pasta)) {
            await page.evaluate(() => window.scrollTo(0, 0))
            await page.screenshot({ path: resolve(destino, `${arquivo}-${nome}.png`), fullPage: true })
          }
        }
        console.log(`${pasta} verificada em ${width}×${height}`)
      }
    }

    await teste({ api, criarConta, criarDados, abrir, capturar })
  } finally {
    await browser?.close()
    await servidor.close()
  }
}
