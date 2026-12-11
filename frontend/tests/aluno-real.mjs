import assert from 'node:assert/strict'
import { comApp } from './acompanhamento-real-support.mjs'

await comApp(process.argv[2], 'aluno-screenshots', async ({ api, abrir, capturar, criarDados }) => {
  const { aluno, treino, tokenAluno, exercicio, registrar } = await criarDados('p12')
  const anterior = await registrar({ carga: 18 })
  await registrar({ carga: 22 })
  const emAndamento = await registrar({ finalizar: false })
  const page = await abrir(aluno.email, '/aluno')
  const el = {
    inicio: p => p.getByRole('heading', { name: 'Olá, Ana Martins' }).waitFor(),
    treinos: async p => {
      await p.getByText('Descanso', { exact: true }).first().waitFor()
      await p.getByRole('link', { name: 'Abrir treino Treino de pernas — Sexta-feira' }).waitFor()
    },
    execucao: p => p.getByLabel('Repetições realizadas série 1').waitFor(),
    finalizacao: async p => {
      await p.getByRole('button', { name: 'Finalizar treino', exact: true }).click()
      await p.getByRole('dialog').getByText('Realizado: 11 reps', { exact: false }).waitFor()
    },
    historico: async p => {
      await p.getByRole('link', { name: /Ver detalhes de Treino de pernas/ }).first().waitFor()
      await p.getByText(/Duração: \d+:\d+:\d+/).first().waitFor()
    },
    detalhe: p => p.getByText('Realizado: 11 reps', { exact: false }).waitFor(),
    evolucao: async p => {
      await p.getByRole('combobox', { name: 'Exercício' }).selectOption(String(exercicio.id))
      await p.getByRole('heading', { name: 'Carga por sessão' }).waitFor()
      await p.getByText('24 kg', { exact: true }).waitFor()
    },
  }
  await capturar(page, [
    ['inicio', '/aluno', el.inicio],
    ['treinos', '/aluno/treinos', el.treinos],
    ['execucao', `/aluno/execucoes/${emAndamento.id}`, el.execucao],
    ['finalizacao', `/aluno/execucoes/${emAndamento.id}`, el.finalizacao],
    ['historico', '/aluno/historico', el.historico],
    ['detalhe', `/aluno/historico/${anterior.id}`, el.detalhe],
    ['evolucao', '/aluno/evolucao', el.evolucao],
  ])

  await page.goto('/aluno')
  await page.getByRole('link', { name: 'Continuar treino', exact: true }).click()
  const reps = page.getByLabel('Repetições realizadas série 1')
  await reps.fill('10')
  await page.getByRole('button', { name: 'Salvar séries' }).click()
  await page.getByText('Séries salvas com sucesso.').waitFor()
  await page.reload()
  await reps.waitFor()
  assert.equal(await reps.inputValue(), '10')

  let envios = 0
  await page.route(`**/api/execucoes/${emAndamento.id}/finalizar`, async route => {
    envios++
    const resposta = await route.fetch()
    assert.equal(resposta.status(), 200)
    await route.abort()
  })
  await page.getByRole('button', { name: 'Finalizar treino', exact: true }).click()
  const confirmar = page.getByRole('button', { name: 'Confirmar e finalizar' })
  await confirmar.click()
  await page.getByText('Treino concluído com sucesso.').waitFor()
  assert.equal(envios, 1)
  assert.equal(await reps.count(), 0)

  await page.goto('/aluno/historico')
  await page.getByRole('combobox', { name: 'Treino' }).selectOption(String(treino.id))
  await page.getByRole('link', { name: /Ver detalhes de Treino de pernas/ }).first().waitFor()
  await page.getByLabel('De', { exact: true }).fill('2099-01-01')
  await page.getByText('Nenhum treino encontrado.').waitFor()
  const evolucao = await api('GET', `/alunos/me/acompanhamento/evolucao?exercicio=${exercicio.id}`, 200, tokenAluno)
  assert.equal(evolucao.concluidos, 3)
  assert.equal(evolucao.resultados.itens.length, 3)
  const outraSessao = await registrar({ finalizar: false })
  const inicio = Date.parse(outraSessao.iniciadoEm)
  await page.clock.setFixedTime(new Date(inicio + 65_000))
  await page.goto(`/aluno/execucoes/${outraSessao.id}`)
  const cronometro = page.getByRole('timer', { name: 'Tempo de treino' })
  await cronometro.waitFor()
  assert.equal(await cronometro.textContent(), '00:01:05')
  await page.getByRole('link', { name: 'Sair e continuar depois' }).click()
  await page.getByRole('link', { name: 'Continuar treino', exact: true }).click()
  await page.clock.setFixedTime(new Date(inicio + 3_661_000))
  await page.reload()
  await cronometro.waitFor()
  assert.equal(await cronometro.textContent(), '01:01:01')
  await page.getByRole('button', { name: 'Descartar treino', exact: true }).click()
  const descarte = page.getByRole('dialog', { name: 'Descartar esta sessão?' })
  await descarte.getByRole('button', { name: 'Voltar' }).click()
  await cronometro.waitFor()
  await capturar(page, [['descarte', `/aluno/execucoes/${outraSessao.id}`, async p => {
    await p.getByRole('button', { name: 'Descartar treino', exact: true }).click()
    await descarte.waitFor()
  }]])
  await descarte.getByRole('button', { name: 'Confirmar descarte' }).click()
  await page.getByText('Treino descartado. Você pode iniciar uma nova sessão.').waitFor()
  assert.equal(await cronometro.count(), 0)
  const depois = await api('GET', `/alunos/me/acompanhamento/evolucao?exercicio=${exercicio.id}`, 200, tokenAluno)
  assert.deepEqual(depois, evolucao)
  await page.getByRole('link', { name: 'Voltar ao treino' }).click()
  await page.getByRole('button', { name: 'Iniciar treino' }).click()
  await cronometro.waitFor()
  await page.close()
})
