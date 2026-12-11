import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'
import { comApp } from './acompanhamento-real-support.mjs'

const png = await readFile(new URL('./fixtures/midias/exemplo.png', import.meta.url))
const mp4 = await readFile(new URL('./fixtures/midias/exemplo.mp4', import.meta.url))
const backend = `http://127.0.0.1:${Number(process.argv[2])}`

await comApp(process.argv[2], 'midias-screenshots', async ({ api, abrir, criarDados, capturar }) => {
  const { aluno, personal, treino, tokenAluno, tokenPersonal } = await criarDados('midia')
  const outro = await criarDados('midia-outro')
  const ficha = await api('GET', `/treinos/${treino.id}/ficha`, 200, tokenPersonal)
  const prescricao = ficha.exercicios[0].id
  const caminho = `/midias/treinos/${treino.id}`
  const destino = `${caminho}/arquivo`
  const materialExercicio = `${destino}?exercicio=${prescricao}`
  const { token: admin } = await api('POST', '/auth/login', 200, undefined, {
    email: 'admin@example.test', senha: 'senha-ficticia-ci',
  })

  async function chamada(method, path, status, token, body) {
    const res = await fetch(backend + path, {
      method,
      headers: { ...(token && { Authorization: `Bearer ${token}` }) },
      body,
    })
    assert.equal(res.status, status, `${method} ${path}; ${res.status}`)
    return res
  }

  function anexo(bytes, tipo, nome) {
    const corpo = new FormData()
    corpo.append('arquivo', new Blob([bytes], { type: tipo }), nome)
    return corpo
  }

  const imagem = anexo(png, 'image/png', 'exemplo.png')
  const video = anexo(mp4, 'video/mp4', 'exemplo.mp4')
  await chamada('PUT', destino, 403, outro.tokenPersonal, imagem)
  await chamada('PUT', destino, 403, tokenAluno, imagem)
  await chamada('PUT', destino, 400, tokenPersonal, anexo('<script>alert(1)</script>', 'image/png', 'invalido.png'))
  await chamada('PUT', destino, 413, tokenPersonal, anexo(Buffer.alloc(21 * 1024 * 1024), 'video/mp4', 'grande.mp4'))
  const longo = Buffer.from(mp4)
  const campo = longo.indexOf(Buffer.from('mvhd')) + 16
  longo.writeUInt32BE(longo.readUInt32BE(campo) * 61, campo + 4)
  await chamada('PUT', destino, 400, tokenPersonal, anexo(longo, 'video/mp4', 'longo.mp4'))
  await chamada('PUT', `${destino}?exercicio=${outro.exercicio.id + 100000}`, 404, tokenPersonal, video)
  await chamada('GET', destino, 404, tokenPersonal)

  const page = await abrir(personal.email, '/personal')
  const editPath = `/personal/alunos/${aluno.id}/treinos/${treino.id}/ficha`
  await page.goto(editPath)
  await page.getByLabel('Material demonstrativo da ficha').setInputFiles({
    name: 'exemplo.png', mimeType: 'image/png', buffer: png,
  })
  await page.getByRole('img', { name: 'Demonstração do treino' }).waitFor()
  await page.getByRole('button', { name: 'Enviar material' }).click()
  await page.getByRole('button', { name: 'Ver material demonstrativo' }).waitFor()

  await chamada('PUT', materialExercicio, 204, tokenPersonal, video)
  const materiais = await api('GET', caminho, 200, admin)
  assert.deepEqual(materiais.map(m => m.tipo).sort(), ['image/png', 'video/mp4'])
  const download = await chamada('GET', destino, 200, tokenPersonal)
  assert.match(download.headers.get('cache-control'), /no-store/)
  assert.match(download.headers.get('cache-control'), /private/)
  assert.equal(download.headers.get('x-content-type-options'), 'nosniff')
  assert.equal(download.headers.get('content-type'), 'image/png')
  assert((await download.arrayBuffer()).byteLength > 0)
  await chamada('GET', destino, 401)
  await chamada('GET', destino, 403, outro.tokenPersonal)
  await chamada('GET', destino, 403, tokenAluno)

  const execucao = await api('POST', `/treinos/${treino.id}/execucoes`, 201, tokenAluno)
  const detalhe = await api('GET', `/execucoes/${execucao.id}`, 200, tokenAluno)
  const midiaSessao = `/midias/execucoes/${execucao.id}`
  assert.deepEqual((await api('GET', midiaSessao, 200, tokenAluno)).map(m => m.exercicio).sort(),
    [detalhe.exercicios[0].id, null].sort())
  await chamada('GET', `${midiaSessao}/arquivo`, 403, outro.tokenAluno)
  await chamada('GET', `${midiaSessao}/arquivo?exercicio=${detalhe.exercicios[0].id + 100000}`, 404, tokenAluno)
  const resVideo = await chamada('GET', `${midiaSessao}/arquivo?exercicio=${detalhe.exercicios[0].id}`, 200, tokenAluno)
  assert.equal(resVideo.headers.get('content-type'), 'video/mp4')
  assert.equal((await resVideo.arrayBuffer()).byteLength, mp4.length)
  const alunoPage = await abrir(aluno.email, '/aluno')
  await capturar(page, [['formulario-midia', editPath, async p => {
    await p.getByRole('button', { name: 'Ver material demonstrativo' }).first().click()
    await p.getByRole('img', { name: 'Demonstração do treino' }).waitFor()
  }]])
  await capturar(alunoPage, [['demonstracao-em-execucao', `/aluno/execucoes/${execucao.id}`, async p => {
    const botoes = p.getByRole('button', { name: 'Ver material demonstrativo' })
    await botoes.first().click()
    await p.getByRole('img', { name: 'Demonstração do treino' }).waitFor()
    await botoes.first().click()
    await p.locator('video').waitFor()
  }]])
  await chamada('PUT', destino, 204, tokenPersonal, video)
  const substituido = await chamada('GET', destino, 200, tokenPersonal)
  assert.equal(substituido.headers.get('content-type'), 'video/mp4')
  await chamada('DELETE', destino, 204, tokenPersonal)
  await chamada('GET', destino, 404, tokenPersonal)
  await chamada('GET', `${midiaSessao}/arquivo`, 404, tokenAluno)
  assert.deepEqual(await api('GET', `/execucoes/${execucao.id}`, 200, tokenAluno), detalhe)
  await api('POST', `/execucoes/${execucao.id}/finalizar`, 200, tokenAluno)
  await chamada('GET', midiaSessao, 404, tokenAluno)
  console.log('Materiais privados: upload, validação, isolamento, execução, substituição, remoção e no-store aprovados.')
})
