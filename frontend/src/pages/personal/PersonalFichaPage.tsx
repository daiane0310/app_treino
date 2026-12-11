import { useEffect, useRef, useState, type FormEvent } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import ErrorState from '../../components/feedback/ErrorState'
import PageLoader from '../../components/feedback/PageLoader'
import SeriesEditor from '../../components/series/SeriesEditor'
import { emptySerie, prescriptionDrafts, seriesRequest, type SerieDraft } from '../../components/series/seriesUtils'
import { DiasSemana } from '../../components/treinos/DiasSemana'
import { getExerciciosAtivos } from '../../services/exercicioService'
import { getModelosFicha, salvarModeloFicha, type ModeloFicha } from '../../services/modeloFichaService'
import { getFicha, salvarFicha } from '../../services/treinoService'
import type { ExercicioResponse } from '../../types/exercicio'
import type { DiaSemana } from '../../types/treino'
import type { TreinoExercicioResponse } from '../../types/treinoExercicio'
import { getErrorMessage } from '../../utils/getErrorMessage'
import { MaterialEditor } from '../../components/midias/Midias'
import { useMateriais } from '../../components/midias/useMateriais'
import styles from './PersonalFichaPage.module.css'

interface Item {
  key: number
  exercicioId: number
  nome: string
  observacoes: string
  series: SerieDraft[]
  original?: TreinoExercicioResponse
  legado?: boolean
}

type EditorProps = { alunoId: number; treinoId?: number; modelos?: undefined; modeloId?: undefined }
  | { modelos: string; modeloId?: number; alunoId?: undefined; treinoId?: undefined }

function itensDoModelo(modelo: ModeloFicha, catalogo: ExercicioResponse[], gerarChave: () => number): Item[] {
  return modelo.exercicios.map(item => ({
    key: gerarChave(),
    exercicioId: item.exercicioId,
    nome: catalogo.find(exercicio => exercicio.id === item.exercicioId)?.nome ?? `Exercício indisponível #${item.exercicioId}`,
    observacoes: item.observacoes ?? '',
    series: item.seriesPrescritas.map(serie => ({
      repeticoes: serie.repeticoes?.toString() ?? '',
      carga: serie.carga?.toString() ?? '',
    })),
  }))
}

function Editor({ alunoId, treinoId, modelos, modeloId }: EditorProps) {
  const midias = useMateriais('treinos', treinoId)
  const navigate = useNavigate()
  const base = `/personal/alunos/${alunoId}`
  const voltar = modelos ?? (treinoId ? `${base}/treinos/${treinoId}` : base)
  const nextKey = useRef(0)
  const submitting = useRef(false)
  const active = useRef(false)
  const [lista, setLista] = useState<Item[]>([])
  const [catalogo, setCatalogo] = useState<ExercicioResponse[]>([])
  const [selecionado, selecionar] = useState('')
  const [buscaExercicio, setBuscaExercicio] = useState('')
  const [opcoesModelo, setOpcoesModelo] = useState<ModeloFicha[]>()
  const [buscandoModelos, setBuscandoModelos] = useState(false)
  const [selecionadoModelo, selecionarModelo] = useState('')
  const [versaoModelo, setVersaoModelo] = useState<number>()
  const [nome, setNome] = useState('')
  const [descricao, setDescricao] = useState('')
  const [dias, setDias] = useState<DiaSemana[]>([])
  const [ativo, setAtivo] = useState(true)
  const [versao, setVersao] = useState<string>()
  const [carregando, setCarregando] = useState(true)
  const [erroCarga, setErroCarga] = useState<string>()
  const [erro, setErro] = useState<string>()
  const [salvando, setSalvando] = useState(false)

  useEffect(() => {
    active.current = true
    let current = true
    Promise.all([
      getExerciciosAtivos(),
      treinoId ? getFicha(treinoId) : null,
      modeloId ? getModelosFicha() : null,
    ]).then(([exercicios, ficha, registros]) => {
      if (!current) return
      if (ficha && ficha.treino.alunoId !== alunoId) {
        setErroCarga('Este treino não pertence ao aluno informado.')
        return
      }
      if (ficha?.treino.editavel === false) {
        setErroCarga('Esta ficha é somente para consulta porque pertence a um vínculo anterior.')
        return
      }
      const disponiveis = exercicios.filter(exercicio => exercicio.ativo)
      setCatalogo(disponiveis)
      if (modeloId) {
        const modelo = registros?.find(item => item.id === modeloId && item.editavel)
        if (!modelo) {
          setErroCarga('Modelo editável não encontrado.')
          return
        }
        setNome(modelo.nome)
        setDescricao(modelo.descricao ?? '')
        setDias(modelo.diasSemana)
        setVersaoModelo(modelo.versao)
        setLista(itensDoModelo(modelo, disponiveis, () => ++nextKey.current))
      }
      if (ficha) {
        setNome(ficha.treino.nome)
        setDescricao(ficha.treino.descricao ?? '')
        setDias(ficha.treino.diasSemana ?? [])
        setAtivo(ficha.treino.ativo)
        setVersao(ficha.versao)
        setLista(ficha.exercicios.map(item => ({
          key: ++nextKey.current,
          exercicioId: item.exercicioId,
          nome: item.exercicioNome,
          observacoes: item.observacoes ?? '',
          series: prescriptionDrafts(item),
          original: item,
          legado: item.formatoPrescricao === 'LEGADO',
        })))
      }
    }).catch((error: unknown) => { if (current) setErroCarga(getErrorMessage(error)) })
      .finally(() => { if (current) setCarregando(false) })
    return () => { current = false; active.current = false }
  }, [alunoId, treinoId, modeloId])

  function alterar(key: number, valores: Partial<Item>) {
    setLista(itens => itens.map(item => item.key === key ? { ...item, ...valores } : item))
  }

  function mover(index: number, destino: number) {
    setLista(itens => {
      const ordenados = [...itens]
      const [item] = ordenados.splice(index, 1)
      ordenados.splice(destino, 0, item)
      return ordenados
    })
  }

  const disponiveis = catalogo.filter(exercicio => !lista.some(item => item.exercicioId === exercicio.id)
    && exercicio.nome.toLocaleLowerCase('pt-BR').includes(buscaExercicio.trim().toLocaleLowerCase('pt-BR')))
  const indisponiveis = lista.some(item => !item.original && !catalogo.some(exercicio => exercicio.id === item.exercicioId))

  async function buscarModelos() {
    setBuscandoModelos(true)
    setErro(undefined)
    try {
      const dados = await getModelosFicha()
      if (active.current) setOpcoesModelo(dados)
    } catch (error: unknown) {
      if (active.current) setErro(getErrorMessage(error))
    } finally {
      if (active.current) setBuscandoModelos(false)
    }
  }

  function carregarModelo() {
    const modelo = opcoesModelo?.find(item => String(item.id) === selecionadoModelo)
    if (!modelo) return
    if ((lista.length || nome.trim() || descricao.trim() || dias.length) &&
      !window.confirm('Substituir os dados desta ficha pelo modelo selecionado?')) return
    setNome(modelo.nome)
    setDescricao(modelo.descricao ?? '')
    setDias(modelo.diasSemana)
    setLista(itensDoModelo(modelo, catalogo, () => ++nextKey.current))
    setErro(undefined)
    selecionarModelo('')
  }

  function adicionar() {
    const exercicio = disponiveis.find(item => String(item.id) === selecionado)
    if (!exercicio) return
    const key = ++nextKey.current
    setLista(itens => [...itens, { key, exercicioId: exercicio.id, nome: exercicio.nome, observacoes: '', series: [emptySerie()] }])
    selecionar('')
  }

  function montarExercicio(item: Item) {
    let seriesPrescritas = null
    if (!item.legado) {
      const original = item.original
      const semMudancas = original?.formatoPrescricao === 'POR_SERIE'
        && JSON.stringify(item.series) === JSON.stringify(prescriptionDrafts(original))
      try {
        seriesPrescritas = semMudancas
          ? original.seriesPrescritas.map(({ numeroSerie, repeticoes, carga }) => ({ numeroSerie, repeticoes, carga }))
          : seriesRequest(item.series)
      } catch (error: unknown) {
        if (error instanceof Error) throw new Error(`${item.nome} — ${error.message}`)
        throw error
      }
    }
    return { id: item.original?.id, exercicioId: item.exercicioId, observacoes: item.observacoes.trim() || null, seriesPrescritas }
  }

  async function salvar(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (submitting.current) return
    setErro(undefined)
    if (!nome.trim()) {
      setErro(modelos ? 'Informe o nome do modelo.' : 'Informe o nome do treino.')
      return
    }
    if (!treinoId && !lista.length) {
      setErro('Adicione ao menos um exercício à ficha.')
      return
    }
    if (indisponiveis) {
      setErro('Remova os exercícios indisponíveis antes de salvar.')
      return
    }
    let exercicios
    try {
      exercicios = lista.map(montarExercicio)
    } catch (error: unknown) {
      setErro(error instanceof Error ? error.message : getErrorMessage(error))
      return
    }
    submitting.current = true
    setSalvando(true)
    try {
      const dados = { nome: nome.trim(), descricao: descricao.trim() || null, diasSemana: dias }
      if (modelos) {
        await salvarModeloFicha(modeloId, { ...dados, versao: versaoModelo, exercicios: exercicios.map(item => ({
          exercicioId: item.exercicioId,
          observacoes: item.observacoes,
          seriesPrescritas: item.seriesPrescritas ?? [],
        })) })
        if (active.current) navigate(modelos, { replace: true })
      } else if (alunoId !== undefined) {
        const id = await salvarFicha(alunoId, treinoId, { ...dados, ativo, exercicios, versao })
        if (active.current) navigate(`${base}/treinos/${id}`, { replace: true })
      }
    } catch (error: unknown) {
      if (active.current) setErro(getErrorMessage(error))
    } finally {
      submitting.current = false
      if (active.current) setSalvando(false)
    }
  }

  if (carregando) return <PageLoader />
  if (erroCarga) return <><Link to={voltar}>Voltar</Link><ErrorState message={erroCarga} /></>
  return <section className={styles.page}>
    <Link to={voltar}>Voltar</Link>
    <h1>{modelos ? (modeloId ? 'Editar modelo de ficha' : 'Criar modelo de ficha')
      : (treinoId ? 'Editar ficha de treino' : 'Criar ficha de treino')}</h1>
    <form onSubmit={salvar}>
      <fieldset className={styles.form} disabled={salvando}>
        {!modelos && !treinoId && <div className={styles.actions}>
          {!opcoesModelo && <button type="button" disabled={buscandoModelos} onClick={() => void buscarModelos()}>
            {buscandoModelos ? 'Buscando…' : 'Usar modelo'}
          </button>}
          {opcoesModelo?.length === 0 && <p>Nenhum modelo disponível.</p>}
          {!!opcoesModelo?.length && <>
            <label>Modelo de ficha<select value={selecionadoModelo} onChange={event => selecionarModelo(event.target.value)}>
              <option value="">Selecione um modelo</option>
              {opcoesModelo.map(modelo => <option key={modelo.id} value={modelo.id}>{modelo.nome} · {modelo.editavel ? 'particular' : 'geral'}</option>)}
            </select></label>
            <button type="button" disabled={!selecionadoModelo} onClick={carregarModelo}>Copiar para esta ficha</button>
          </>}
        </div>}
        <label>{modelos ? 'Nome do modelo' : 'Nome do treino'}<input value={nome} onChange={e => setNome(e.target.value)} maxLength={255} required /></label>
        <DiasSemana valor={dias} mudar={setDias} />
        <label>Descrição geral (opcional)<textarea rows={3} value={descricao} onChange={e => setDescricao(e.target.value)} /></label>
        {treinoId && midias.pronto && <MaterialEditor treino={treinoId} exercicio={null}
          material={midias.materiais.find(midia => midia.exercicio === null)} alterado={midias.repor} />}
        {midias.erro && <p role="alert">{midias.erro}</p>}
        {(!modelos && (!treinoId || !lista.every(item => item.original))) && <p>
          Depois de salvar a ficha, abra a edição para anexar materiais aos novos itens.
        </p>}


        <section className={styles.exercises} aria-labelledby="exercises-title">
          <h2 id="exercises-title">Exercícios da ficha</h2>
          <ol className={styles.list}>
            {lista.map((item, index) => <li key={item.key} className={styles.card} aria-label={item.nome}>
              <details open={!item.original}>
                <summary>{index + 1}. {item.nome}</summary>
                {item.legado ? <div>
                  <p>Prescrição original: {[item.original?.seriesPlanejadas && `${item.original.seriesPlanejadas} séries`, item.original?.repeticoesPlanejadas && `${item.original.repeticoesPlanejadas} repetições`, item.original?.cargaPlanejada != null && `${item.original.cargaPlanejada} kg`].filter(Boolean).join(' · ') || 'sem séries definidas'}</p>
                  <button type="button" onClick={() => alterar(item.key, { legado: false, series: item.series.length ? item.series : [emptySerie()] })}>Individualizar séries</button>
                </div> : <SeriesEditor value={item.series} onChange={series => alterar(item.key, { series })} />}
                <label>Orientações<textarea value={item.observacoes} rows={2} onChange={e => alterar(item.key, { observacoes: e.target.value })} /></label>
                {treinoId && item.original && midias.pronto && <MaterialEditor treino={treinoId} exercicio={item.original.id}
                  material={midias.materiais.find(midia => midia.exercicio === item.original!.id)} alterado={midias.repor} />}

              </details>
              <div className={styles.actions}>
                <button type="button" aria-label={`Subir ${item.nome}`} disabled={!index} onClick={() => mover(index, index - 1)}>↑ Subir</button>
                <button type="button" aria-label={`Descer ${item.nome}`} disabled={index === lista.length - 1} onClick={() => mover(index, index + 1)}>↓ Descer</button>
                <button type="button" aria-label={`Remover ${item.nome}`} onClick={() => setLista(itens => itens.filter(row => row.key !== item.key))}>Remover</button>
              </div>
            </li>)}
          </ol>
          {indisponiveis && <p>Há exercícios inativos ou indisponíveis. Remova-os para salvar.</p>}
          <label>Buscar exercício<input type="search" value={buscaExercicio} onChange={event => {
            setBuscaExercicio(event.target.value)
            selecionar('')
          }} /></label>
          <div className={styles.actions}>
            <label>Exercício do catálogo<select value={selecionado} onChange={e => selecionar(e.target.value)}>
              <option value="">Selecione um exercício</option>
              {disponiveis.map(item => <option key={item.id} value={item.id}>{item.nome}{item.personalId == null ? '' : ' · particular'}</option>)}
            </select></label>
            <button type="button" disabled={!selecionado} onClick={adicionar}>Adicionar exercício</button>
          </div>
          {!disponiveis.length && <p>Nenhum exercício adicional disponível no catálogo.</p>}
        </section>

        {!modelos && <label className={styles.status}><input type="checkbox" checked={ativo} onChange={e => setAtivo(e.target.checked)} />Treino ativo</label>}
        {erro && <p role="alert" className={styles.error}>{erro}</p>}
        <button className={styles.save} type="submit">{salvando ? 'Salvando…' : modelos ? 'Salvar modelo' : 'Salvar treino completo'}</button>
      </fieldset>
    </form>
  </section>
}

export default function PersonalFichaPage({ modelos }: { modelos?: string }) {
  const { alunoId, treinoId, modeloId } = useParams()
  const aluno = Number(alunoId)
  const treino = treinoId ? Number(treinoId) : undefined
  const valido = (id: number) => Number.isSafeInteger(id) && id > 0
  if (modelos) {
    const modelo = modeloId === undefined ? undefined : Number(modeloId)
    if (modelo !== undefined && !valido(modelo)) return <ErrorState message="Identificador de modelo inválido." />
    return <Editor key={`${modelos}/${modelo}`} modelos={modelos} modeloId={modelo} />
  }
  if (!valido(aluno) || (treino !== undefined && !valido(treino))) return <ErrorState message="Identificador de aluno ou treino inválido." />
  return <Editor key={`${aluno}/${treino}`} alunoId={aluno} treinoId={treino} />
}
