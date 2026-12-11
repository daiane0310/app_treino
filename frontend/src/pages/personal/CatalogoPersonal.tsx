import { useEffect, useState, type FormEvent } from 'react'
import { getCatalogoPersonal, salvarExercicioPersonal } from '../../services/exercicioService'
import type { ExercicioResponse } from '../../types/exercicio'
import { getErrorMessage } from '../../utils/getErrorMessage'
import PageLoader from '../../components/feedback/PageLoader'
import styles from './PersonalFichaPage.module.css'

export default function CatalogoPersonal() {
  const [itens, setItens] = useState<ExercicioResponse[]>()
  const [busca, setBusca] = useState('')
  const [edicao, setEdicao] = useState<ExercicioResponse | 'novo'>()
  const [salvando, setSalvando] = useState(false)
  const [erro, setErro] = useState('')
  const [mensagem, setMensagem] = useState('')

  useEffect(() => {
    let ativo = true
    getCatalogoPersonal().then(registros => { if (ativo) setItens(registros) })
      .catch(error => { if (ativo) setErro(getErrorMessage(error)) })
    return () => { ativo = false }
  }, [])

  async function salvar(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (salvando || !edicao) return
    setErro('')
    setMensagem('')
    setSalvando(true)
    const dados = new FormData(event.currentTarget)
    const original = edicao === 'novo' ? undefined : edicao
    try {
      const exercicio = await salvarExercicioPersonal(original?.id, {
        nome: String(dados.get('nome')).trim(),
        descricao: String(dados.get('descricao')).trim() || null,
        ativo: dados.get('ativo') === 'on',
      })
      setItens(registros => [...(registros ?? []).filter(item => item.id !== exercicio.id), exercicio]
        .sort((a, b) => a.nome.localeCompare(b.nome, 'pt-BR')))
      setEdicao(undefined)
      setMensagem('Exercício salvo.')
    } catch (error) {
      setErro(getErrorMessage(error))
    } finally {
      setSalvando(false)
    }
  }

  const original = edicao === 'novo' ? undefined : edicao
  const visiveis = itens?.filter(item => `${item.nome} ${item.descricao ?? ''}`.toLocaleLowerCase('pt-BR').includes(busca.trim().toLocaleLowerCase('pt-BR')))

  return <section className={styles.page}>
    <h1>Catálogo de exercícios</h1>
    <p>Consulte o catálogo geral e gerencie seus exercícios particulares.</p>
    {erro && <p className={styles.error} role="alert">{erro}</p>}
    {mensagem && <p role="status">{mensagem}</p>}
    <div className={styles.form}>
      {!edicao && <button type="button" onClick={() => { setEdicao('novo'); setMensagem(''); setErro('') }}>Novo exercício particular</button>}
      {edicao && <form onSubmit={salvar} key={original?.id ?? 'novo'}>
        <fieldset className={styles.form} disabled={salvando}>
          <legend>{original ? 'Editar exercício particular' : 'Cadastrar exercício particular'}</legend>
          <label>Nome<input name="nome" required maxLength={255} defaultValue={original?.nome} /></label>
          <label>Descrição<textarea name="descricao" rows={3} defaultValue={original?.descricao ?? ''} /></label>
          <label className={styles.status}><input name="ativo" type="checkbox" defaultChecked={original?.ativo ?? true} /> Disponível para novas fichas</label>
          <div className={styles.actions}>
            <button type="submit" className={styles.save}>{salvando ? 'Salvando…' : 'Salvar exercício'}</button>
            <button type="button" onClick={() => { setEdicao(undefined); setErro('') }}>Cancelar</button>
          </div>
        </fieldset>
      </form>}
      <label>Nome ou descrição<input type="search" value={busca} onChange={event => setBusca(event.target.value)} /></label>
      {!itens && !erro && <PageLoader />}
      {visiveis?.length === 0 && <p>Nenhum exercício encontrado.</p>}
      <ul className={styles.list}>
        {visiveis?.map(item => <li className={styles.card} key={item.id}>
          <strong>{item.nome}</strong>
          <p>{item.personalId == null ? 'Catálogo geral' : 'Seu catálogo'} · {item.ativo ? 'Ativo' : 'Inativo'}</p>
          {item.descricao && <p>{item.descricao}</p>}
          {item.personalId != null && <button type="button" aria-label={`Editar ${item.nome}`} disabled={!!edicao}
            onClick={() => { setEdicao(item); setMensagem(''); setErro('') }}>Editar</button>}
        </li>)}
      </ul>
    </div>
  </section>
}
