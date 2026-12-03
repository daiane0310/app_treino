import assert from 'node:assert/strict'
import { mkdir } from 'node:fs/promises'
import { resolve } from 'node:path'
import { chromium } from 'playwright'
import { createServer } from 'vite'

const port = Number(process.argv[2])
assert(Number.isInteger(port) && port > 1024 && port <= 65535, 'Informe a porta do backend descartável')
const backend = `http://127.0.0.1:${port}`
const senha = 'senha-ficticia-ci'
const screenshots = resolve('../target/admin-screenshots')
const perfis = [
  ['Camila Duarte', 'camila', 'PERSONAL'],
  ['Rafael Lima', 'rafael', 'PERSONAL'],
  ['Lívia Martins', 'livia', 'ALUNO'],
  ['Marina Costa', 'marina', 'ALUNO'],
  ['Pedro Alves', 'pedro', 'ALUNO'],
]
let adminToken

async function api(method, path, expected, body) {
  const response = await fetch(backend + path, {
    method, headers: { 'Content-Type': 'application/json', ...(adminToken && { Authorization: `Bearer ${adminToken}` }) },
    body: body === undefined ? undefined : JSON.stringify(body),
  })
  assert.equal(response.status, expected, `${method} ${path}`)
  return response.json()
}

async function login(page, email, route) {
  await page.goto('/login')
  await page.locator('#email').fill(email)
  await page.locator('#senha').fill(senha)
  await page.getByRole('button', { name: 'Entrar', exact: true }).click()
  await page.waitForURL(url => url.pathname === route)
}

const server = await createServer({
  envFile: false,
  server: { host: '127.0.0.1', port: 0, proxy: {
    '/api': { target: backend, rewrite: url => url.slice(4) || '/' },
  } },
})
server.config.env.VITE_API_URL = '/api'
let browser
try {
  await server.listen()
  await mkdir(screenshots, { recursive: true })
  const admin = await api('POST', '/auth/login', 200, { email: 'admin@example.test', senha })
  adminToken = admin.token
  const usuarios = []
  for (const [nome, conta, tipo] of perfis) {
    usuarios.push(await api('POST', '/usuarios', 201, { nome, email: `${conta}@example.test`, senha, tipo }))
  }
  await api('POST', `/personais/${usuarios[0].id}/alunos/${usuarios[2].id}`, 201)
  for (const [nome, descricao, ativo] of [
    ['Agachamento livre', 'Exercício de membros inferiores com barra.', true],
    ['Puxada frontal', 'Puxada na polia alta para dorsais.', true],
    ['Supino com halteres', 'Exercício de peitoral no banco reto.', true],
    ['Elevação lateral', 'Exercício de ombros aguardando revisão.', false],
  ]) {
    await api('POST', '/exercicios', 201, { nome, descricao, ativo })
  }
  browser = await chromium.launch({ executablePath: process.env.PLAYWRIGHT_CHROMIUM_EXECUTABLE || undefined })
  const baseURL = server.resolvedUrls.local[0]
  const page = await browser.newPage({ baseURL, viewport: { width: 1440, height: 900 } })
  await login(page, 'admin@example.test', '/admin')
  await page.getByRole('heading', { name: 'Área Administrativa' }).waitFor()
  const contagens = await api('GET', '/admin/resumo', 200)
  assert.equal(contagens.vinculos, 1)
  await page.getByText('Alunos cadastrados').waitFor()
  assert.equal(await page.locator('main dl dd').first().textContent(), String(contagens.alunos))

  await page.route('**/api/admin/resumo', route => route.abort())
  await page.reload()
  await page.getByText('Sem conexão com o servidor. Tente novamente.').waitFor()
  await page.unroute('**/api/admin/resumo')
  await page.getByRole('button', { name: 'Tentar novamente' }).click()
  await page.getByText('Alunos cadastrados').waitFor()

  const menu = page.getByRole('navigation', { name: 'Menu administrativo' })
  await menu.getByRole('link', { name: 'Usuários' }).click()
  await page.getByLabel('Nome ou e-mail').fill('Camila')
  await page.getByRole('button', { name: 'Buscar', exact: true }).click()
  await page.getByRole('link', { name: 'Ver detalhes de Camila Duarte' }).click()
  await page.getByRole('heading', { name: 'Detalhes do usuário' }).waitFor()
  await page.getByText('camila@example.test', { exact: true }).waitFor()
  await page.getByRole('link', { name: 'Voltar aos usuários' }).click()
  await page.getByLabel('Perfil', { exact: true }).selectOption('PERSONAL')
  await page.getByText('Rafael Lima', { exact: true }).waitFor()
  assert.equal(await page.getByText('Lívia Martins', { exact: true }).count(), 0)

  await page.getByRole('link', { name: 'Cadastrar usuário' }).click()
  await page.getByLabel('Nome', { exact: true }).fill('Joana Ribeiro')
  await page.getByLabel('E-mail', { exact: true }).fill('camila@example.test')
  await page.getByLabel('Senha', { exact: true }).fill(senha)
  await page.getByLabel('Confirmar senha', { exact: true }).fill('outra-senha')
  await page.getByRole('button', { name: 'Salvar usuário' }).click()
  await page.getByText('As senhas precisam coincidir.').waitFor()
  await page.getByLabel('Confirmar senha', { exact: true }).fill(senha)
  await page.getByRole('button', { name: 'Salvar usuário' }).click()
  await page.getByText('E-mail já cadastrado').waitFor()
  await page.getByLabel('E-mail', { exact: true }).fill('joana@example.test')
  await page.getByLabel('Perfil', { exact: true }).selectOption('PERSONAL')
  await page.getByRole('button', { name: 'Salvar usuário' }).click()
  await page.getByText('Usuário cadastrado com sucesso.').waitFor()

  await menu.getByRole('link', { name: 'Vínculos' }).click()
  await page.getByRole('button', { name: 'Novo vínculo' }).click()
  await page.getByRole('radio', { name: /Camila Duarte/ }).check()
  await page.getByRole('radio', { name: /Marina Costa/ }).check()
  assert.equal(await page.getByRole('radio', { name: /Lívia Martins/ }).count(), 0)
  await page.getByRole('button', { name: 'Revisar vínculo' }).click()
  await page.getByRole('button', { name: 'Confirmar vínculo' }).click()
  await page.getByText('Vínculo criado com sucesso.').waitFor()
  await page.getByText('Marina Costa', { exact: true }).waitFor()

  await menu.getByRole('link', { name: 'Exercícios' }).click()
  await page.getByRole('button', { name: 'Novo exercício' }).click()
  await page.getByLabel('Nome', { exact: true }).fill('Remada unilateral')
  await page.getByLabel('Descrição', { exact: true }).fill('Remada apoiada com halter.')
  await page.getByRole('button', { name: 'Salvar exercício' }).click()
  await page.getByText('Exercício cadastrado com sucesso.').waitFor()
  await page.getByRole('button', { name: 'Editar Remada unilateral' }).click()
  await page.getByLabel('Disponível para novas prescrições').uncheck()
  await page.getByRole('button', { name: 'Salvar exercício' }).click()
  await page.getByText('Exercício atualizado com sucesso.').waitFor()
  await page.getByLabel('Status', { exact: true }).selectOption('false')
  await page.getByRole('button', { name: 'Editar Remada unilateral' }).waitFor()
  assert.equal(await page.getByRole('button', { name: 'Editar Agachamento livre' }).count(), 0)

  const telas = [
    ['painel', '/admin', 'Área Administrativa', page.getByText('Alunos cadastrados')],
    ['usuarios', '/admin/usuarios', 'Usuários', page.getByText('Camila Duarte', { exact: true })],
    ['cadastro', '/admin/usuarios/novo', 'Cadastrar usuário', page.getByLabel('Confirmar senha')],
    ['vinculos', '/admin/vinculos', 'Vínculos', page.getByText('Marina Costa', { exact: true })],
    ['catalogo', '/admin/exercicios', 'Catálogo de exercícios', page.getByText('Elevação lateral', { exact: true })],
  ]
  for (const [width, height, nome] of [[360, 800, 'mobile'], [768, 1024, 'tablet'], [1440, 900, 'desktop']]) {
    await page.setViewportSize({ width, height })
    for (const [arquivo, url, titulo, conteudo] of telas) {
      await page.goto(url)
      await page.getByRole('heading', { name: titulo, exact: true }).waitFor()
      await conteudo.waitFor()
      assert.equal(await page.evaluate(() => document.documentElement.scrollWidth), width, `${url} em ${width}px`)
      if (nome !== 'tablet') await page.screenshot({ path: resolve(screenshots, `${arquivo}-${nome}.png`), fullPage: true })
    }
    console.log(`Telas administrativas verificadas em ${width}×${height}`)
  }
  await page.getByRole('button', { name: 'Sair', exact: true }).click()
  await page.waitForURL(url => url.pathname === '/login')
  const personal = await browser.newPage({ baseURL })
  await login(personal, 'camila@example.test', '/personal')
  await personal.goto('/personal/alunos')
  const livia = personal.getByRole('listitem').filter({ hasText: 'Lívia Martins' })
  await livia.getByRole('link', { name: 'Ver aluno' }).click()
  await personal.getByRole('button', { name: 'Criar treino' }).click()
  await personal.getByLabel('Nome do treino *', { exact: true }).fill('Treino de integração')
  await personal.getByLabel('Treino ativo').check()
  await personal.locator('form').getByRole('button', { name: 'Criar treino', exact: true }).click()
  await personal.getByRole('listitem').filter({ hasText: 'Treino de integração' }).getByRole('link', { name: 'Ver treino' }).click()
  await personal.getByRole('button', { name: 'Adicionar exercício', exact: true }).click()
  const catalogo = personal.getByLabel('Exercício *', { exact: true })
  await catalogo.selectOption({ label: 'Agachamento livre' })
  assert.equal(await catalogo.getByRole('option', { name: 'Remada unilateral' }).count(), 0)
  await personal.getByLabel('Ordem *', { exact: true }).fill('1')
  await personal.getByLabel('Quantidade de séries').fill('2')
  await personal.getByLabel('Repetições prescritas série 1').fill('10')
  await personal.getByLabel('Carga prescrita série 1').fill('20')
  await personal.getByLabel('Repetições prescritas série 2').fill('8')
  await personal.getByLabel('Carga prescrita série 2').fill('22')
  await personal.getByRole('button', { name: 'Adicionar', exact: true }).click()
  await personal.getByText('Série 2: 8 reps', { exact: false }).waitFor()
  await personal.goto('/admin/usuarios')
  await personal.waitForURL(url => url.pathname === '/403')
  await personal.close()

  const aluno = await browser.newPage({ baseURL })
  await login(aluno, 'livia@example.test', '/aluno')
  await aluno.getByRole('navigation', { name: 'Navegação do aluno' }).getByRole('link', { name: 'Treinos', exact: true }).click()
  await aluno.getByRole('link', { name: /Abrir treino.*Treino de integração/ }).click()
  await aluno.getByRole('button', { name: 'Iniciar treino' }).click()
  await aluno.getByLabel('Repetições realizadas série 1').fill('9')
  await aluno.getByLabel('Carga utilizada série 1').fill('20')
  const salvamento = aluno.waitForResponse(r => r.request().method() === 'PUT' && /\/execucoes\/\d+\/exercicios\/\d+$/.test(new URL(r.url()).pathname))
  await aluno.getByRole('button', { name: 'Salvar séries' }).click()
  assert.equal((await salvamento).status(), 200)
  await aluno.reload()
  const resultado = aluno.getByLabel('Repetições realizadas série 1')
  await resultado.waitFor()
  assert.equal(await resultado.inputValue(), '9')
  await aluno.goto('/admin/usuarios')
  await aluno.waitForURL(url => url.pathname === '/403')
  await aluno.close()
  console.log('Fluxos administrativos reais aprovados em Chromium com PostgreSQL descartável.')
} finally {
  await browser?.close()
  await server.close()
}
