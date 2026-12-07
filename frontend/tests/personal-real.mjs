import assert from 'node:assert/strict'
import { comApp } from './acompanhamento-real-support.mjs'

await comApp(process.argv[2], 'personal-screenshots', async ({ api, abrir, capturar, criarDados }) => {
  const { aluno, personal, treino, tokenPersonal, tokenAluno, exercicio, registrar } = await criarDados('p13')
  const antiga = await registrar({ carga: 18 })
  await registrar({ carga: 22 })
  const artigo = '/personal/alunos/' + aluno.id
  const viewTreino = `${artigo}/treinos/${treino.id}`
  const page = await abrir(personal.email, '/personal')
  const editar = p => p.getByRole('button', { name: 'Editar', exact: true }).click()
  const def = {
    inicio: p => p.getByText('Alunos com treino ativo', { exact: true }).waitFor(),
    alunos: p => p.getByRole('link', { name: 'Ver aluno', exact: true }).waitFor(),
    aluno: p => p.getByRole('heading', { name: 'Ana Martins', exact: true }).waitFor(),
    treino: p => p.getByRole('heading', { name: 'Treino de pernas', exact: true }).waitFor(),
    series: async p => {
      await editar(p)
      await p.getByLabel('Repetições prescritas série 1').waitFor()
    },
    historico: p => p.getByRole('link', { name: /Ver detalhes de Treino de pernas/ }).first().waitFor(),
    evolucao: async p => {
      await p.getByRole('combobox', { name: 'Exercício' }).selectOption(String(exercicio.id))
      await p.getByText('24 kg', { exact: true }).waitFor()
    },
  }
  await capturar(page, [
    ['inicio', '/personal', def.inicio],
    ['alunos', '/personal/alunos', def.alunos],
    ['aluno', artigo, def.aluno],
    ['prescricao', viewTreino, def.treino],
    ['programacao', viewTreino, async p => {
      await p.getByRole('button', { name: 'Editar treino', exact: true }).click()
      assert(await p.getByRole('checkbox', { name: 'Segunda-feira' }).isChecked())
      assert(await p.getByRole('checkbox', { name: 'Sexta-feira' }).isChecked())
    }],
    ['series', viewTreino, def.series],
    ['historico', `${artigo}/historico`, def.historico],
    ['evolucao', `${artigo}/evolucao`, def.evolucao],
  ])
  const resumo = await api('GET', '/personais/me/resumo', 200, tokenPersonal)
  assert.deepEqual([resumo.alunos, resumo.alunosComTreinoAtivo, resumo.treinos, resumo.atividades.length], [1, 1, 1, 2])
  await api('GET', '/personais/me/resumo', 403, tokenAluno)
  await page.goto('/personal/alunos')
  await page.getByLabel('Buscar aluno por nome').fill('Outro nome')
  await page.getByText('Nenhum aluno encontrado').waitFor()
  await page.getByLabel('Buscar aluno por nome').fill('Ana')
  await page.getByRole('link', { name: 'Ver aluno', exact: true }).click()
  await page.getByRole('link', { name: 'Histórico de resultados', exact: true }).click()
  await def.historico(page)
  await page.goto(`/personal/resultados/${antiga.id}`)
  await page.getByText('Prescrito: 12 reps', { exact: false }).waitFor()
  await page.goto(viewTreino)
  await editar(page)
  await page.getByLabel('Repetições prescritas série 1').fill('14')
  const salvo = page.waitForResponse(r => r.request().method() === 'PUT' && /\/exercicios\/\d+$/.test(new URL(r.url()).pathname))
  await page.getByRole('button', { name: 'Salvar', exact: true }).click()
  assert.equal((await salvo).status(), 200)
  await page.goto(`/personal/resultados/${antiga.id}`)
  await page.getByText('Prescrito: 12 reps', { exact: false }).waitFor()
  await page.getByText('Realizado: 11 reps', { exact: false }).waitFor()
  await page.close()
})
