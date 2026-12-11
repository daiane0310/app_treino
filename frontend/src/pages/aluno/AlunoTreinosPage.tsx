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
  const semProgramacao = treinos.filter(treino => !treino.diasSemana?.length)
  function renderTreinos(lista: TreinoResponse[], dia?: DiaSemana) {
    return <ul className={styles.scheduleList}>{lista.map(treino => <li key={treino.id}>
      <Link to={`/aluno/treinos/${treino.id}`}
        aria-label={`Abrir treino ${treino.nome}${dia ? ` — ${dias[dia]}` : ''}`}>
        {treino.nome}
      </Link>
    </li>)}</ul>
  }
  return <main className={styles.page}>
    <header><p className={styles.eyebrow}>Área do aluno</p><h1>Meus treinos</h1><p>Consulte sua prescrição e continue seu treino.</p></header>
    <section aria-labelledby="ongoing"><h2 id="ongoing">Sessões em andamento</h2>
      {!sessoes.length ? <p>Nenhuma sessão em andamento.</p> : <ul className={styles.grid}>{sessoes.map(sessao => <li key={sessao.id} className={styles.card}>
        <h3>{sessao.treinoNome}</h3><p>Início: {new Date(sessao.iniciadoEm).toLocaleString('pt-BR')}</p>
        <Link className={styles.button} to={`/aluno/execucoes/${sessao.id}`}>Continuar treino</Link>
      </li>)}</ul>}
    </section>
    <section aria-labelledby="semana"><h2 id="semana">Programação semanal</h2>
      <ol className={styles.schedule}>{(Object.keys(dias) as DiaSemana[]).map(dia => {
        const previstos = treinos.filter(treino => treino.diasSemana?.includes(dia))
        return <li key={dia} className={dia === hoje ? styles.today : undefined} aria-current={dia === hoje ? 'date' : undefined}>
          <h3>{dias[dia]}{dia === hoje && <span className={styles.active}>Hoje</span>}</h3>
          {previstos.length ? renderTreinos(previstos, dia) : <p>Descanso</p>}
        </li>
      })}</ol>
    </section>
    {!!semProgramacao.length && <section aria-labelledby="sem-dia">
      <h2 id="sem-dia">Treinos sem programação</h2>
      {renderTreinos(semProgramacao)}
    </section>}
    {!treinos.length && <EmptyState title="Nenhum treino disponível" description="Seus treinos aparecerão aqui quando forem cadastrados pelo personal." />}
  </main>
}
