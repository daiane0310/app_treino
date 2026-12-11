import assert from 'node:assert/strict'
import { chromium } from 'playwright'
import { preview } from 'vite'

const servidor = await preview({
  preview: { host: '127.0.0.1', port: 0 },
  plugins: [{
    name: 'kady-api-privada-ficticia',
    configurePreviewServer(servidor) {
      servidor.middlewares.use('/__teste_api_privada', (req, res) => {
        if (req.headers.authorization !== 'Bearer token-ficticio-pwa') {
          res.statusCode = 401
          res.end()
          return
        }
        res.setHeader('Content-Type', 'application/json')
        res.setHeader('Cache-Control', 'private, no-store')
        res.end(JSON.stringify({ treino: 'Treino privado fictício' }))
      })
    },
  }],
})
let browser
try {
  browser = await chromium.launch({ executablePath: process.env.PLAYWRIGHT_CHROMIUM_EXECUTABLE || undefined })
  const contexto = await browser.newContext({ baseURL: servidor.resolvedUrls.local[0] })
  const pagina = await contexto.newPage()
  await pagina.goto('/login')
  assert.equal(await pagina.title(), 'Kady')
  await pagina.evaluate(() => navigator.serviceWorker.ready.then(() => true))
  await pagina.reload()
  await pagina.waitForFunction(() => Boolean(navigator.serviceWorker.controller))
  const dadosPrivados = () => pagina.evaluate(async () => {
    const resposta = await fetch('/__teste_api_privada', {
      headers: { Authorization: 'Bearer token-ficticio-pwa' },
    })
    return resposta.json()
  })
  assert.deepEqual(await dadosPrivados(), { treino: 'Treino privado fictício' })
  const manifesto = await (await contexto.request.get('/manifest.webmanifest')).json()
  assert.equal(manifesto.display, 'standalone')
  for (const item of manifesto.icons) assert((await contexto.request.get(item.src)).ok())
  for (const [width, height, nome] of [[360, 800, 'mobile'], [768, 1024, 'tablet'], [1440, 900, 'desktop']]) {
    await pagina.setViewportSize({ width, height })
    await pagina.screenshot({ path: `../target/kady-pwa/login-${nome}.png`, fullPage: true })
  }
  await contexto.setOffline(true)
  await assert.rejects(dadosPrivados, /Failed to fetch/)
  await pagina.goto('/aluno/treinos')
  assert.equal(await pagina.title(), 'Kady · Sem conexão')
  const cache = await pagina.evaluate(async () => {
    const nomes = await caches.keys()
    return (await Promise.all(nomes.map(async chave => (await (await caches.open(chave)).keys()).map(
      item => new URL(item.url).pathname,
    )))).flat()
  })
  assert.deepEqual(cache, ['/sem-conexao.html'])
  await pagina.screenshot({ path: '../target/kady-pwa/sem-conexao.png' })
  console.log('Manifesto, ícones, identidade, service worker e cache restrito aprovados.')
} finally {
  await browser?.close()
  await new Promise(resolve => servidor.httpServer.close(resolve))
}
