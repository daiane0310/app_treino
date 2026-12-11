import { useState } from 'react'
import { Consulta, Paginador, Periodo } from './Resultados'
import { adicionarPeriodo, cargaBrasil, dataBrasil, useConsulta, type Pagina } from './consulta'
import s from './Acompanhamento.module.css'

type Exercicio = { id: number; nome: string }
type Ponto = { execucaoId: number; iniciadoEm: string; carga: number | null; repeticoes: number | null }
type EvolucaoResponse = { concluidos: number; resultados: Pagina<Ponto> }

function Grafico({ titulo, pontos, campo }: {
  titulo: string; pontos: Ponto[]; campo: 'carga' | 'repeticoes'
}) {
  const validos = pontos.filter(p => p[campo] !== null)
  const teto = Math.max(1, ...validos.map(p => p[campo] ?? 0))
  return <section className={s.card}>
    <h2>{titulo}</h2>
    {validos.length === 0 ? <p>Sem medições neste período.</p> :
      <ol className={s.list}>{[...validos].reverse().map(p =>
        <li className={s.chartRow} key={p.execucaoId}>
          <time dateTime={p.iniciadoEm}>{dataBrasil(p.iniciadoEm)}</time>
          <span className={s.track} aria-hidden="true">
            <span className={s.bar} style={{ width: `${100 * (p[campo] ?? 0) / teto}%` }} />
          </span>
          <strong>{campo === 'carga' ? cargaBrasil(p.carga) : `${p.repeticoes} reps`}</strong>
        </li>)}</ol>}
  </section>
}

export default function Evolucao({ base }: { base: string }) {
  const [pagina, mudar] = useState(0)
  const [paginaExercicio, mudarExercicio] = useState(0)
  const [exercicio, setExercicio] = useState<Exercicio>()
  const [de, setDe] = useState('')
  const [ate, setAte] = useState('')
  const params = new URLSearchParams({ pagina: String(pagina) })
  adicionarPeriodo(params, de, ate)
  if (exercicio) params.set('exercicio', String(exercicio.id))
  const opcoes = useConsulta<Pagina<Exercicio>>(`${base}/exercicios?pagina=${paginaExercicio}`)
  const dados = useConsulta<EvolucaoResponse>(`${base}/evolucao?${params}`)
  return <>
    <Consulta estado={opcoes}>{resultado => {
      const itens = resultado.itens.some(x => x.id === exercicio?.id) || !exercicio
        ? resultado.itens : [exercicio, ...resultado.itens]
      return <div className={s.card}>
        <div className={s.filters}>
          <label>Exercício<select aria-label="Exercício" value={exercicio?.id ?? ''} onChange={e => {
            setExercicio(itens.find(x => x.id === Number(e.target.value))); mudar(0)
          }}>
            <option value="">Selecione um exercício</option>
            {itens.map(item => <option key={item.id} value={item.id}>{item.nome}</option>)}
          </select></label>
          <Periodo de={de} ate={ate} mudarDe={v => { setDe(v); mudar(0) }} mudarAte={v => { setAte(v); mudar(0) }} />
        </div>
        <Paginador {...resultado} mudar={mudarExercicio} />
      </div>
    }}</Consulta>
    <Consulta estado={dados}>{resultado => <>
      <div className={s.card}><p>Treinos concluídos no período</p><strong className={s.metric}>{resultado.concluidos}</strong></div>
      {exercicio && <>
        <p className={s.muted}>Maior carga e maior número de repetições registrados por sessão, em séries que podem ser diferentes. A escala é recalculada por página.</p>
        <div className={s.grid}>
          <Grafico titulo="Carga por sessão" pontos={resultado.resultados.itens} campo="carga" />
          <Grafico titulo="Repetições por sessão" pontos={resultado.resultados.itens} campo="repeticoes" />
        </div>
        <Paginador {...resultado.resultados} mudar={mudar} />
      </>}
    </>}</Consulta>
  </>
}
