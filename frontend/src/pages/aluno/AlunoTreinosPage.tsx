import { dias } from '../../components/treinos/dias'
import type { DiaSemana } from '../../types/treino'
import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import EmptyState from '../../components/feedback/EmptyState'
import ErrorState from '../../components/feedback/ErrorState'
import PageLoader from '../../components/feedback/PageLoader'
import { getMeusTreinos } from '../../services/treinoService'
import { getSessoesEmAndamento } from '../../services/execucaoTreinoService'
import type { ExecucaoTreinoResumoResponse } from '../../types/execucaoTreino'
import type { TreinoResponse } from '../../types/treino'
import { alunoError } from './alunoUtils'
import styles from './Aluno.module.css'

export default function AlunoTreinosPage() {
  const [dia, setDia] = useState<DiaSemana | ''>('')
  const [treinos, setTreinos] = useState<TreinoResponse[] | null>(null)
  const [sessoes, setSessoes] = useState<ExecucaoTreinoResumoResponse[]>([])
  const [error, setError] = useState<string | null>(null)
  const [reload, setReload] = useState(0)
  useEffect(() => {
    let active = true
    setTreinos(null)
    setError(null)
    Promise.all([getMeusTreinos(), getSessoesEmAndamento()]).then(([data, execucoes]) => {
      if (active) {
        setTreinos(data.filter(treino => treino.ativo))
        setSessoes(execucoes.filter(execucao => execucao.status === 'EM_ANDAMENTO'))
      }
    })
      .catch((err: unknown) => { if (active) setError(alunoError(err)) })
    return () => { active = false }
  }, [reload])
  if (error) return <ErrorState message={error} onRetry={() => setReload(value => value + 1)} />
  if (!treinos) return <PageLoader />
  const hoje = (Object.keys(dias) as DiaSemana[])[(new Date().getDay() + 6) % 7]
  const visiveis = dia ? treinos.filter(t => t.diasSemana?.includes(dia)) : treinos
  return <main className={styles.page}>
    <header><p className={styles.eyebrow}>Área do aluno</p><h1>Meus treinos</h1><p>Consulte sua prescrição e continue seu treino.</p></header>
    <section aria-labelledby="ongoing"><h2 id="ongoing">Sessões em andamento</h2>
      {!sessoes.length ? <p>Nenhuma sessão em andamento.</p> : <ul className={styles.grid}>{sessoes.map(sessao => <li key={sessao.id} className={styles.card}>
        <h3>{sessao.treinoNome}</h3><p>Início: {new Date(sessao.iniciadoEm).toLocaleString('pt-BR')}</p>
        <Link className={styles.button} to={`/aluno/execucoes/${sessao.id}`}>Continuar treino</Link>
      </li>)}</ul>}
    </section>
    <h2>Programação semanal</h2>
    <label>Dia da semana <select aria-label="Dia da semana" value={dia} onChange={e => setDia(e.target.value as DiaSemana | '')}>
      <option value="">Todos os dias</option>
      {Object.entries(dias).map(([id, nome]) => <option key={id} value={id}>{nome}{id === hoje ? ' · Hoje' : ''}</option>)}
    </select></label>
    {!visiveis.length ? <EmptyState title="Nenhum treino disponível" description="Seus treinos aparecerão aqui quando forem cadastrados pelo personal." /> :
      <ul className={styles.grid}>{visiveis.map(treino => <li className={styles.card} key={treino.id}>
        <span className={treino.ativo ? styles.active : styles.inactive}>{treino.ativo ? 'Ativo' : 'Inativo'}</span>
        <h2>{treino.nome}</h2>
        {treino.diasSemana?.includes(hoje) && <strong>Previsto para hoje</strong>}
        <p>{treino.diasSemana?.length ? treino.diasSemana.map(d => dias[d]).join(', ') : 'Sem dias definidos'}</p>
        {treino.descricao && <p className={styles.text}>{treino.descricao}</p>}
        <Link className={styles.button} to={`/aluno/treinos/${treino.id}`} aria-label={`Abrir treino ${treino.nome}`}>Abrir treino</Link>
      </li>)}</ul>}
  </main>
}
