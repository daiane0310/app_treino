import assert from 'node:assert/strict'
import { comApp } from './acompanhamento-real-support.mjs'

await comApp(process.argv[2], 'fichas-screenshots', async ({ api, abrir, capturar, criarDados }) => {
  const { aluno, personal, tokenAluno, tokenPersonal, exercicio, treino, registrar } = await criarDados('fichas')
  const { token: admin } = await api('POST', '/auth/login', 200, undefined, {
    email: 'admin@example.test', senha: 'senha-ficticia-ci',
  })
  const criarExercicio = nome => api('POST', '/exercicios', 201, admin, { nome, ativo: true })
  const flexora = await criarExercicio('Mesa flexora')
  const stiff = await criarExercicio('Stiff')
  const elevacao = await criarExercicio('Elevação pélvica')
  const abdutora = await criarExercicio('Cadeira abdutora')
  const antigo = await registrar()
  const historico = await api('GET', `/execucoes/${antigo.id}`, 200, tokenAluno)
  const legado = await api('POST', `/alunos/${aluno.id}/treinos`, 201, tokenPersonal, { nome: 'Treino sem dia', ativo: true })
  const path = `/alunos/${aluno.id}/fichas`
  const dados = {
    nome: 'Ficha inválida', diasSemana: ['TUESDAY'],
    exercicios: [
      { exercicioId: exercicio.id, seriesPrescritas: [{ numeroSerie: 1, repeticoes: 10, carga: 20 }] },
      { exercicioId: flexora.id, seriesPrescritas: [{ numeroSerie: 2, repeticoes: 10, carga: 20 }] },
    ],
  }
  await api('POST', path, 400, tokenPersonal, dados)
  assert(!(await api('GET', `/alunos/${aluno.id}/treinos`, 200, tokenPersonal)).some(t => t.nome === dados.nome))

  const page = await abrir(personal.email, '/personal')
  const alunoPath = `/personal/alunos/${aluno.id}`
  await page.goto(alunoPath)
  await page.getByRole('link', { name: 'Criar treino' }).click()
  await page.getByLabel('Nome do treino').fill('Posterior e glúteo')
  await page.getByRole('checkbox', { name: 'Terça-feira' }).check()
  await page.getByRole('checkbox', { name: 'Quinta-feira' }).check()
  await page.getByLabel('Descrição geral (opcional)').fill('Força e controle.')
  const exercicioNaTela = nome => page.getByRole('listitem', { name: nome, exact: true })
  async function adicionar(item, repeticoes, carga) {
    await page.getByLabel('Exercício do catálogo').selectOption(String(item.id))
    await page.getByRole('button', { name: 'Adicionar exercício' }).click()
    await exercicioNaTela(item.nome).getByLabel('Repetições prescritas série 1').fill(repeticoes)
    await exercicioNaTela(item.nome).getByLabel('Carga prescrita série 1').fill(carga)
  }
  await adicionar(abdutora, '14', '21')
  await adicionar(flexora, '12', '20')
  await adicionar(stiff, '8', '35')
  await adicionar(elevacao, '10', '25')
  await exercicioNaTela(stiff.nome).getByLabel('Orientações').fill('Controle a descida.')
  await page.getByRole('button', { name: 'Salvar treino completo' }).click()
  await page.waitForURL(new RegExp(`${alunoPath}/treinos/\\d+$`))
  const id = Number(new URL(page.url()).pathname.split('/').at(-1))
  const ficha = `/treinos/${id}/ficha`
  const inicial = await api('GET', ficha, 200, tokenPersonal)
  assert.deepEqual(inicial.treino.diasSemana, ['TUESDAY', 'THURSDAY'])
  assert.deepEqual(inicial.exercicios.map(item => item.exercicioNome), [abdutora.nome, flexora.nome, stiff.nome, elevacao.nome])
  assert.deepEqual(inicial.exercicios.map(item => item.seriesPrescritas[0].repeticoes), [14, 12, 8, 10])
  await api('GET', ficha, 200, admin)
  await api('GET', ficha, 403, tokenAluno)

  const alunoPage = await abrir(aluno.email, '/aluno')
  await alunoPage.goto('/aluno/treinos')
  await alunoPage.getByRole('link', { name: 'Abrir treino Posterior e glúteo — Terça-feira' }).click()
  await alunoPage.getByRole('button', { name: 'Iniciar treino' }).click()
  await alunoPage.waitForURL(/\/aluno\/execucoes\/\d+$/)
  const sessao = Number(new URL(alunoPage.url()).pathname.split('/').at(-1))
  const antes = await api('GET', `/execucoes/${sessao}`, 200, tokenAluno)

  await page.getByRole('link', { name: 'Editar ficha' }).click()
  await page.getByRole('button', { name: 'Subir Stiff' }).click()
  await page.getByRole('button', { name: 'Remover Mesa flexora' }).click()
  await exercicioNaTela(stiff.nome).locator('summary').click()
  await exercicioNaTela(stiff.nome).getByLabel('Carga prescrita série 1').fill('40')
  await page.getByRole('button', { name: 'Salvar treino completo' }).click()
  await page.waitForURL(new RegExp(`/treinos/${id}$`))
  const atual = await api('GET', ficha, 200, tokenPersonal)
  assert.deepEqual(atual.exercicios.map(item => item.exercicioNome), [abdutora.nome, stiff.nome, elevacao.nome])
  assert.equal(atual.exercicios[1].seriesPrescritas[0].carga, 40)
  const desatualizada = {
    nome: inicial.treino.nome, diasSemana: inicial.treino.diasSemana, versao: inicial.versao,
    exercicios: inicial.exercicios.map(({ id, exercicioId, seriesPrescritas }) => ({ id, exercicioId, seriesPrescritas })),
  }
  await api('PUT', ficha, 409, tokenPersonal, desatualizada)
  await api('PUT', ficha, 403, tokenAluno, desatualizada)
  const semVersao = {
    nome: 'Renomeação inválida', diasSemana: atual.treino.diasSemana,
    exercicios: atual.exercicios.map(({ id, exercicioId, observacoes, seriesPrescritas }) => ({
      id, exercicioId, observacoes, seriesPrescritas,
    })),
  }
  await api('PUT', ficha, 400, tokenPersonal, semVersao)
  await api('PUT', ficha, 400, tokenPersonal, {
    ...semVersao, versao: atual.versao,
    exercicios: [...semVersao.exercicios.slice(1), dados.exercicios[1]],
  })
  assert.deepEqual(await api('GET', ficha, 200, tokenPersonal), atual)
  assert.deepEqual(await api('GET', `/execucoes/${sessao}`, 200, tokenAluno), antes)
  assert.deepEqual(await api('GET', `/execucoes/${antigo.id}`, 200, tokenAluno), historico)
  assert.equal(antes.exercicios.length, 4)
  const resultado = alunoPage.getByRole('textbox', { name: 'Repetições realizadas série 1' }).first()
  await resultado.fill('13')
  await alunoPage.getByRole('button', { name: 'Salvar séries' }).first().click()
  await alunoPage.getByText('Séries salvas com sucesso.').waitFor()
  await alunoPage.reload()
  await resultado.waitFor()
  assert.equal(await resultado.inputValue(), '13')

  await capturar(page, [['editar-ficha', `${alunoPath}/treinos/${id}/ficha`, async p => {
    await p.getByRole('heading', { name: 'Editar ficha de treino' }).waitFor()
    assert.equal(await p.getByLabel('Nome do treino').inputValue(), 'Posterior e glúteo')
    assert(await p.getByRole('checkbox', { name: 'Terça-feira' }).isChecked())
    const stiff = p.getByRole('listitem', { name: 'Stiff', exact: true })
    await stiff.locator('summary').click()
    assert.equal(await stiff.getByLabel('Carga prescrita série 1').inputValue(), '40')
  }]])
  await capturar(alunoPage, [
    ['programacao', '/aluno/treinos', async p => {
      await p.getByRole('link', { name: 'Abrir treino Posterior e glúteo — Quinta-feira' }).waitFor()
      assert.equal(await p.getByText('Descanso', { exact: true }).count(), 3)
      assert.equal(await p.locator('[aria-current="date"]').count(), 1)
      assert.deepEqual(await p.getByRole('region', { name: 'Programação semanal' }).getByRole('heading', { level: 3 }).allTextContents(),
        ['Segunda-feira', 'Terça-feira', 'Quarta-feira', 'Quinta-feira', 'Sexta-feira', 'Sábado', 'Domingo'].map((nome, index) =>
          index === (new Date().getDay() + 6) % 7 ? nome + 'Hoje' : nome))
      assert.match(await p.getByRole('link', { name: 'Abrir treino Treino sem dia' }).getAttribute('href'), new RegExp(`/${legado.id}$`))
    }],
    ['ficha-aluno', `/aluno/treinos/${id}`, async p => {
      await p.getByRole('heading', { name: 'Posterior e glúteo' }).waitFor()
      const prescricao = p.getByRole('region', { name: 'Prescrição' })
      assert.deepEqual(await prescricao.getByRole('heading', { level: 3 }).allTextContents(),
        [abdutora.nome, stiff.nome, elevacao.nome].map((nome, i) => `${i + 1}. ${nome}`))
    }],
  ])
  const outraFicha = `/treinos/${treino.id}/ficha`
  const outra = await api('GET', outraFicha, 200, tokenPersonal)
  const status = await Promise.all(
    ['Primeira edição', 'Segunda edição'].map(nome => api('PUT', outraFicha, [200, 409], tokenPersonal, {
      nome, diasSemana: outra.treino.diasSemana, versao: outra.versao,
      exercicios: outra.exercicios.map(({ id, exercicioId, observacoes, seriesPrescritas }) => ({
        id, exercicioId, observacoes, seriesPrescritas,
      })),
    })))
  assert.deepEqual(status.sort(), [200, 409])
  assert.deepEqual(await api('GET', `/execucoes/${antigo.id}`, 200, tokenAluno), historico)
  console.log('Ficha completa: criação atômica, reordenação, conflitos, calendário, snapshots e resultados aprovados.')
})
