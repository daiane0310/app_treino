import assert from 'node:assert/strict'
import { comApp } from './acompanhamento-real-support.mjs'

await comApp(process.argv[2], 'vinculos-screenshots', async ({ api, criarDados, abrir, capturar }) => {
  const { aluno, personal, treino, tokenPersonal, registrar } = await criarDados('vinculos')
  const midias = `/midias/treinos/${treino.id}`
  await api('GET', midias, 200, tokenPersonal)
  const execucao = await registrar()
  const adm = await abrir('admin@example.test', '/admin')
  await capturar(adm, [['encerrar-vinculo', '/admin/vinculos', async page => {
    const linha = page.getByRole('listitem').filter({ hasText: aluno.nome }).first()
    await linha.getByRole('button', { name: 'Gerenciar vínculo' }).click()
    await linha.getByLabel('Motivo').fill('Encerramento de teste')
  }]])
  const linha = adm.getByRole('listitem').filter({ hasText: aluno.nome }).first()
  adm.once('dialog', dialog => dialog.accept())
  await linha.getByRole('button', { name: 'Confirmar alteração' }).click()
  await adm.getByRole('status').filter({ hasText: 'Vínculo atualizado com sucesso.' }).waitFor()
  await linha.getByText('Encerramento de teste', { exact: false }).waitFor()

  const page = await abrir(personal.email, '/personal')
  await capturar(page, [['vinculos-encerrados', '/personal/alunos', async p => {
    await p.getByRole('link', { name: 'Acompanhamento anterior' }).waitFor()
  }]])
  await page.getByRole('link', { name: 'Acompanhamento anterior' }).click()
  await page.getByText('Vínculo encerrado · Consulta de histórico').waitFor()
  assert.equal(await page.getByRole('link', { name: 'Criar treino' }).count(), 0)
  await page.getByRole('link', { name: 'Histórico de resultados' }).click()
  await page.getByRole('link', { name: /Ver detalhes/ }).waitFor()

  const login = await api('POST', '/auth/login', 200, undefined, {
    email: personal.email, senha: 'senha-ficticia-ci',
  })
  const detalhe = await api('GET', `/execucoes/${execucao.id}`, 200, login.token)
  assert.equal(detalhe.id, execucao.id)
  const { token: admin } = await api('POST', '/auth/login', 200, undefined, {
    email: 'admin@example.test', senha: 'senha-ficticia-ci',
  })
  await api('POST', `/personais/${personal.id}/alunos/${aluno.id}`, 201, admin)
  await api('GET', midias, 403, tokenPersonal)
  await api('DELETE', `${midias}/arquivo`, 403, tokenPersonal)
})
