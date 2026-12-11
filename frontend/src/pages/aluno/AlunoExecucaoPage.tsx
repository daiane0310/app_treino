import { useEffect, useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import ErrorState from '../../components/feedback/ErrorState'
import PageLoader from '../../components/feedback/PageLoader'
import { getExecucao } from '../../services/execucaoTreinoService'
import type { ExecucaoTreinoDetalheResponse } from '../../types/execucaoTreino'
import { alunoError, parseAlunoResourceId } from './alunoUtils'
import { ResultadosDaSessao } from '../../components/acompanhamento/Resultados'
import { formatarDuracao, statusExecucao } from '../../components/acompanhamento/consulta'
import CronometroTreino from './CronometroTreino'
import ConfirmarFinalizacao from './ConfirmarFinalizacao'
import ExecucaoSeriesForm from './ExecucaoSeriesForm'
import { MaterialVisual } from '../../components/midias/Midias'
import { useMateriais } from '../../components/midias/useMateriais'
import styles from './Aluno.module.css'

export default function AlunoExecucaoPage() {
  const { execucaoId } = useParams()
  const id = parseAlunoResourceId(execucaoId)
  const [data, setData] = useState<ExecucaoTreinoDetalheResponse | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [reload, setReload] = useState(0)
  const midias = useMateriais('execucoes', data?.status === 'EM_ANDAMENTO' ? data.id : undefined)
  const [conclusao, setConclusao] = useState<number>()
  useEffect(() => {
    let active = true
    setData(null)
    setError(null)
    if (id !== null) getExecucao(id).then(result => { if (active) setData(result) })
      .catch((err: unknown) => { if (active) setError(alunoError(err)) })
    return () => { active = false }
  }, [id, reload])
  if (id === null) return <ErrorState message="O identificador da execução é inválido." />
  if (error) return <ErrorState message={error} onRetry={() => setReload(value => value + 1)} />
  if (!data || data.id !== id) return <PageLoader />
  const materialGeral = midias.materiais.find(midia => midia.exercicio === null)
  return <main className={styles.page}>
    <Link to={`/aluno/treinos/${data.treinoId}`}>Voltar ao treino</Link>
    <header className={styles.card}>
      <p className={styles.eyebrow}>Sessão de treino</p><h1>{data.treinoNome}</h1>
      <span className={data.status === 'CANCELADO' ? styles.inactive : styles.active}>{statusExecucao[data.status]}</span>
      <p>Início: <time dateTime={data.iniciadoEm}>{new Date(data.iniciadoEm).toLocaleString('pt-BR')}</time></p>
      {data.status === 'EM_ANDAMENTO'
        ? <p>Salve as séries realizadas antes de sair para retomá-las depois.</p>
        : <Link to="/aluno/historico">Abrir histórico</Link>}
      {data.status === 'CONCLUIDO' && data.duracaoSegundos != null &&
        <p>Duração: {formatarDuracao(data.duracaoSegundos)}</p>}
      {data.status === 'CANCELADO' && <p role="status">Treino descartado. Você pode iniciar uma nova sessão.</p>}
      {materialGeral && <MaterialVisual key={data.id} alvo={{ destino: 'execucoes', id: data.id }} material={materialGeral} />}
      {midias.erro && <p role="alert">Os materiais demonstrativos estão indisponíveis.</p>}
      {conclusao === id && data.status === 'CONCLUIDO' && <p role="status">Treino concluído com sucesso.</p>}
    </header>
    {data.status === 'EM_ANDAMENTO' && <CronometroTreino key={id} iniciadoEm={data.iniciadoEm} />}
    {data.status !== 'EM_ANDAMENTO' ? <ResultadosDaSessao execucao={data} /> :
    <section aria-labelledby="session-exercises"><h2 id="session-exercises">Exercícios da sessão</h2>
      {!data.exercicios.length && <p>Nenhum exercício nesta sessão.</p>}
      <div className={styles.list}>{[...data.exercicios].sort((a, b) => a.ordemPlanejada - b.ordemPlanejada).map(item => {
        const material = midias.materiais.find(midia => midia.exercicio === item.id)
        return <div key={`${data.id}-${item.id}`}>
          {material && <MaterialVisual alvo={{ destino: 'execucoes', id: data.id }} material={material} />}
          <ExecucaoSeriesForm item={item} execucaoId={data.id} editable={data.status === 'EM_ANDAMENTO'} />
        </div>
      })}</div>
      <ConfirmarFinalizacao key={data.id} id={data.id} concluido={sessao => {
        if (sessao.status === 'CONCLUIDO') setConclusao(sessao.id)
        setData(atual => atual?.id === sessao.id ? { ...atual, ...sessao } : atual)
        setReload(v => v + 1)
      }} />
    </section>}
  </main>
}
