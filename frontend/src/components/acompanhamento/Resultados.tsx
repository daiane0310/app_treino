import { useState, type ReactNode } from 'react'
import { Link } from 'react-router-dom'
import ErrorState from '../feedback/ErrorState'
import PageLoader from '../feedback/PageLoader'
import type { ExecucaoExercicioResponse, ExecucaoTreinoDetalheResponse, ExecucaoTreinoResumoResponse } from '../../types/execucaoTreino'
import { adicionarPeriodo, cargaBrasil, dataBrasil, formatarDuracao, statusExecucao, useConsulta, type Pagina } from './consulta'
import s from './Acompanhamento.module.css'

export function ListaSessoes({ itens, url }: {
  itens: ExecucaoTreinoResumoResponse[]; url: (id: number) => string
}) {
  if (!itens.length) return <p className={s.muted}>Nenhum treino encontrado.</p>
  return <ul className={s.list}>{itens.map(item =>
    <li className={`${s.card} ${s.row}`} key={item.id}>
      <div><strong>{item.treinoNome}</strong><br />
        <time dateTime={item.iniciadoEm}>{dataBrasil(item.iniciadoEm)}</time> · {statusExecucao[item.status]}
        {item.status === 'CONCLUIDO' && item.duracaoSegundos != null &&
          <><br />Duração: {formatarDuracao(item.duracaoSegundos)}</>}</div>
      <Link className={s.button} to={url(item.id)} aria-label={`Ver detalhes de ${item.treinoNome} em ${dataBrasil(item.iniciadoEm)}`}>Ver detalhes</Link>
    </li>)}</ul>
}

export function ResultadoExercicio({ item }: { item: ExecucaoExercicioResponse }) {
  const numeros = [...new Set([
    ...item.series.map(x => x.numeroSerie),
    ...item.seriesPrescritasSnapshot.map(x => x.numeroSerie),
  ])].sort((a, b) => a - b)
  return <article className={s.card}>
    <h3>{item.ordemPlanejada}. {item.exercicioNomeSnapshot}</h3>
    {item.formatoPrescricao === 'LEGADO' &&
      <p>Prescrição legada · {item.seriesPlanejadas ?? '—'} séries · {item.repeticoesPlanejadas ?? '—'} repetições · {cargaBrasil(item.cargaPlanejada)}</p>}
    {item.observacoesPrescricao && <p>Observações da prescrição: {item.observacoesPrescricao}</p>}
    {item.observacoesAluno && <p>Observações do aluno: {item.observacoesAluno}</p>}
    {!numeros.length && <p>Nenhuma série individual registrada.</p>}
    <ul className={s.series}>{numeros.map(numero => {
      const prescrito = item.seriesPrescritasSnapshot.find(x => x.numeroSerie === numero)
      const realizado = item.series.find(x => x.numeroSerie === numero)
      return <li key={numero}><strong>Série {numero}</strong><br />
        Prescrito: {prescrito?.repeticoesPlanejadas ?? '—'} reps · {cargaBrasil(prescrito?.cargaPlanejada ?? null)}<br />
        Realizado: {realizado?.repeticoes ?? '—'} reps · {cargaBrasil(realizado?.cargaUtilizada ?? null)}
      </li>
    })}</ul>
  </article>
}

export function ResultadosDaSessao({ execucao }: { execucao: ExecucaoTreinoDetalheResponse }) {
  return <section className={s.stack} aria-label="Resultados da sessão">
    {!execucao.exercicios.length && <p>Nenhum exercício nesta sessão.</p>}
    {execucao.exercicios.map(item => <ResultadoExercicio key={item.id} item={item} />)}
  </section>
}

export function DetalheResultado({ id, voltar, textoVoltar = 'Voltar ao histórico' }: {
  id: number; voltar: string; textoVoltar?: string
}) {
  const consulta = useConsulta<ExecucaoTreinoDetalheResponse>(`/execucoes/${id}`)
  return <main className={s.page}>
    <Link to={voltar}>{textoVoltar}</Link>
    <Consulta estado={consulta}>{execucao => <>
      <header className={s.card}><h1>{execucao.treinoNome}</h1>
        <p>{statusExecucao[execucao.status]} · {dataBrasil(execucao.iniciadoEm)}</p>
        {execucao.status === 'CONCLUIDO' && execucao.duracaoSegundos != null &&
          <p>Duração: {formatarDuracao(execucao.duracaoSegundos)}</p>}
        {execucao.observacoes && <p>{execucao.observacoes}</p>}
      </header>
      <ResultadosDaSessao execucao={execucao} />
    </>}</Consulta>
  </main>
}

export function Consulta<T>({ estado, children }: {
  estado: { dados?: T; erro?: string; atualizar: () => void }
  children: (dados: T) => ReactNode
}) {
  if (estado.erro) return <ErrorState message={estado.erro} onRetry={estado.atualizar} />
  return estado.dados === undefined ? <PageLoader /> : children(estado.dados)
}

export function Paginador({ pagina, temProxima, mudar }: {
  pagina: number; temProxima: boolean; mudar: (pagina: number) => void
}) {
  if (!pagina && !temProxima) return null
  return <nav className={s.actions} aria-label="Paginação">
    <button className={s.button} type="button" disabled={!pagina} onClick={() => mudar(pagina - 1)}>Anterior</button>
    <span>Página {pagina + 1}</span>
    <button className={s.button} type="button" disabled={!temProxima} onClick={() => mudar(pagina + 1)}>Próxima</button>
  </nav>
}

export function Periodo({ de, ate, mudarDe, mudarAte }: {
  de: string; ate: string; mudarDe: (v: string) => void; mudarAte: (v: string) => void
}) {
  return <>
    <label>De<input type="date" value={de} max={ate || undefined} onChange={e => mudarDe(e.target.value)} /></label>
    <label>Até<input type="date" value={ate} min={de || undefined} onChange={e => mudarAte(e.target.value)} /></label>
  </>
}

type Treino = { id: number; nome: string }

export function Historico({ base, url }: { base: string; url: (id: number) => string }) {
  const [pagina, mudar] = useState(0)
  const [treino, setTreino] = useState<Treino>()
  const [paginaTreinos, mudarTreinos] = useState(0)
  const [de, setDe] = useState('')
  const [ate, setAte] = useState('')
  const params = new URLSearchParams({ pagina: String(pagina) })
  adicionarPeriodo(params, de, ate)
  if (treino) params.set('treino', String(treino.id))
  const dados = useConsulta<Pagina<ExecucaoTreinoResumoResponse>>(`${base}/historico?${params}`)
  const opcoes = useConsulta<Pagina<Treino>>(`${base}/treinos?pagina=${paginaTreinos}`)

  return <>
    <div className={s.card}>
      <Consulta estado={opcoes}>{resultado => {
        const itens = !treino || resultado.itens.some(item => item.id === treino.id)
          ? resultado.itens : [treino, ...resultado.itens]
        return <>
          <div className={s.filters}>
            <label>Treino<select aria-label="Treino" value={treino?.id ?? ''} onChange={e => {
              setTreino(itens.find(item => item.id === Number(e.target.value))); mudar(0)
            }}>
              <option value="">Todos os treinos</option>
              {itens.map(item => <option key={item.id} value={item.id}>{item.nome}</option>)}
            </select></label>
            <Periodo de={de} ate={ate} mudarDe={v => { setDe(v); mudar(0) }} mudarAte={v => { setAte(v); mudar(0) }} />
          </div>
          <Paginador {...resultado} mudar={mudarTreinos} />
        </>
      }}</Consulta>
    </div>
    <Consulta estado={dados}>{resultado => <>
      <ListaSessoes itens={resultado.itens} url={url} />
      <Paginador {...resultado} mudar={mudar} />
    </>}</Consulta>
  </>
}
