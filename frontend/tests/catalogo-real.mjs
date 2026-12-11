import assert from 'node:assert/strict'
import { comApp } from './acompanhamento-real-support.mjs'

await comApp(process.argv[2], 'catalogo-screenshots', async ({ api, abrir, capturar, criarDados, criarConta }) => {
  const a = await criarDados('catalogo-a')
  const b = await criarDados('catalogo-b')
  const { token: admin } = await api('POST', '/auth/login', 200, undefined, {
    email: 'admin@example.test', senha: 'senha-ficticia-ci',
  })
  const pagina = await abrir(a.personal.email, '/personal')
  await pagina.goto('/personal/exercicios')
  await pagina.getByRole('button', { name: 'Novo exercício particular' }).click()
  await pagina.getByLabel('Nome', { exact: true }).fill('Hip thrust com pausa')
  await pagina.getByLabel('Descrição', { exact: true }).fill('Pause no topo por um segundo.')
  await pagina.getByRole('button', { name: 'Salvar exercício' }).click()
  await pagina.getByText('Exercício salvo.').waitFor()
  await pagina.getByLabel('Nome ou descrição').fill('hip thrust')
  await pagina.getByRole('button', { name: 'Editar Hip thrust com pausa' }).waitFor()
  assert.equal(await pagina.getByText(a.exercicio.nome, { exact: true }).count(), 0)
  const privados = '/personais/me/exercicios'
  const proprio = (await api('GET', privados, 200, a.tokenPersonal)).find(item => item.nome === 'Hip thrust com pausa')
  assert.equal(proprio.personalId, a.personal.id)
  assert((await api('GET', '/admin/exercicios', 200, admin)).itens.some(item => item.id === proprio.id))
  assert(!(await api('GET', '/exercicios', 200, b.tokenPersonal)).some(item => item.id === proprio.id))
  assert(!(await api('GET', privados, 200, b.tokenPersonal)).some(item => item.id === proprio.id))
  await api('GET', privados, 403, a.tokenAluno)
  await api('PUT', `${privados}/${proprio.id}`, 404, b.tokenPersonal, proprio)
  await api('PUT', `${privados}/${a.exercicio.id}`, 404, a.tokenPersonal, proprio)
  await api('PUT', `/exercicios/${proprio.id}`, 404, admin, proprio)
  await api('POST', privados, 409, a.tokenPersonal, { ...proprio, nome: proprio.nome.toUpperCase() })
  const seriesPrescritas = [{ numeroSerie: 1, repeticoes: 10, carga: 20 }]
  await api('POST', `/treinos/${b.treino.id}/exercicios`, 404, b.tokenPersonal, {
    exercicioId: proprio.id, ordem: 2, seriesPrescritas,
  })
  const modelos = '/modelos-ficha'
  const geral = await api('POST', modelos, 201, admin, {
    nome: 'Modelo geral', diasSemana: ['MONDAY'], exercicios: [{ exercicioId: a.exercicio.id, seriesPrescritas }],
  })
  assert((await api('GET', modelos, 200, a.tokenPersonal)).some(m => m.id === geral.id && !m.editavel))
  await api('PUT', `${modelos}/${geral.id}`, 404, a.tokenPersonal, geral)
  await api('GET', modelos, 403, a.tokenAluno)
  await api('POST', modelos, 400, b.tokenPersonal, {
    nome: 'Modelo inválido', diasSemana: [], exercicios: [{ exercicioId: proprio.id, seriesPrescritas }],
  })

  await pagina.goto('/personal/modelos')
  await pagina.getByRole('link', { name: 'Novo modelo' }).click()
  await pagina.getByLabel('Nome do modelo').fill('Glúteo e pernas')
  await pagina.getByRole('checkbox', { name: 'Terça-feira' }).check()
  await pagina.getByLabel('Exercício do catálogo').selectOption(String(proprio.id))
  await pagina.getByRole('button', { name: 'Adicionar exercício' }).click()
  await pagina.getByLabel('Repetições prescritas série 1').fill('12')
  await pagina.getByLabel('Carga prescrita série 1').fill('35')
  await pagina.getByLabel('Orientações').fill('Controle a descida.')
  await pagina.getByRole('button', { name: 'Salvar modelo' }).click()
  await pagina.waitForURL(url => url.pathname === '/personal/modelos')
  const original = (await api('GET', modelos, 200, a.tokenPersonal)).find(m => m.nome === 'Glúteo e pernas')
  assert(original?.editavel)
  assert.deepEqual(original.diasSemana, ['TUESDAY'])
  assert(!(await api('GET', modelos, 200, b.tokenPersonal)).some(m => m.id === original.id))
  await api('PUT', `${modelos}/${original.id}`, 404, b.tokenPersonal, original)

  const fichaNova = `/personal/alunos/${a.aluno.id}/treinos/novo`
  await pagina.goto(fichaNova)
  await pagina.getByRole('button', { name: 'Usar modelo' }).click()
  await pagina.getByLabel('Modelo de ficha').selectOption(String(original.id))
  await pagina.getByRole('button', { name: 'Copiar para esta ficha' }).click()
  assert.equal(await pagina.getByLabel('Nome do treino').inputValue(), original.nome)
  await pagina.getByLabel('Nome do treino').fill('Treino particular de Ana')
  await pagina.getByRole('button', { name: 'Salvar treino completo' }).click()
  await pagina.waitForURL(/\/treinos\/\d+$/)
  const ficha = `/treinos/${pagina.url().split('/').at(-1)}/ficha`
  const anterior = await api('GET', ficha, 200, a.tokenPersonal)
  assert.equal(anterior.exercicios[0].seriesPrescritas[0].carga, 35)

  const conta = {
    nome: 'Marina Freitas', email: 'catalogo-segunda@example.test', senha: 'senha-ficticia-ci', tipo: 'ALUNO',
  }
  const segundaAluna = criarConta
    ? await criarConta(admin, conta)
    : await api('POST', '/usuarios', 201, admin, conta)
  await api('POST', `/personais/${a.personal.id}/alunos/${segundaAluna.id}`, 201, admin)
  await pagina.goto(`/personal/alunos/${segundaAluna.id}/treinos/novo`)
  await pagina.getByRole('button', { name: 'Usar modelo' }).click()
  await pagina.getByLabel('Modelo de ficha').selectOption(String(original.id))
  await pagina.getByRole('button', { name: 'Copiar para esta ficha' }).click()
  await pagina.getByLabel('Carga prescrita série 1').fill('28')
  await pagina.getByRole('button', { name: 'Salvar treino completo' }).click()
  await pagina.waitForURL(/\/treinos\/\d+$/)
  const fichaSegunda = `/treinos/${pagina.url().split('/').at(-1)}/ficha`
  const segunda = await api('GET', fichaSegunda, 200, a.tokenPersonal)
  assert.equal(segunda.exercicios[0].seriesPrescritas[0].carga, 28)
  assert.notEqual(segunda.exercicios[0].id, anterior.exercicios[0].id)

  const atualizado = await api('PUT', `${modelos}/${original.id}`, 200, a.tokenPersonal, {
    ...original, nome: 'Modelo revisado', exercicios: [{ exercicioId: proprio.id, seriesPrescritas }],
  })
  await api('PUT', `${modelos}/${original.id}`, 409, a.tokenPersonal, original)
  assert.deepEqual(await api('GET', ficha, 200, a.tokenPersonal), anterior)
  assert.deepEqual(await api('GET', fichaSegunda, 200, a.tokenPersonal), segunda)

  await capturar(pagina, [
    ['catalogo', '/personal/exercicios', async p => {
      await p.getByRole('button', { name: 'Editar Hip thrust com pausa' }).waitFor()
    }],
    ['modelos', '/personal/modelos', async p => {
      await p.getByRole('link', { name: 'Editar modelo Modelo revisado' }).waitFor()
    }],
    ['editar-modelo', `/personal/modelos/${atualizado.id}`, async p => {
      await p.getByRole('heading', { name: 'Editar modelo de ficha' }).waitFor()
    }],
  ])
  await api('PUT', `${privados}/${proprio.id}`, 200, a.tokenPersonal, { ...proprio, ativo: false })
  assert(!(await api('GET', '/exercicios', 200, a.tokenPersonal)).some(item => item.id === proprio.id))
  assert.deepEqual(await api('GET', ficha, 200, a.tokenPersonal), anterior)
  await pagina.close()
  console.log('Catálogo particular, modelos e cópia independente aprovados.')
})
