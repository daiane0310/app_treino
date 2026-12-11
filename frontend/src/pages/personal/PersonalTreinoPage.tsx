import { useEffect, useRef, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import ErrorState from '../../components/feedback/ErrorState'
import PageLoader from '../../components/feedback/PageLoader'
import { dias } from '../../components/treinos/dias'
import { excluirTreino, getFicha } from '../../services/treinoService'
import { getErrorMessage } from '../../utils/getErrorMessage'
import PrescricaoList from '../aluno/PrescricaoList'
import styles from './PersonalTreinoPage.module.css'

type Ficha = Awaited<ReturnType<typeof getFicha>>

function parseId(value?: string): number | null {
  if (!value || !/^[1-9]\d*$/.test(value)) return null
  const id = Number(value)
  return Number.isSafeInteger(id) ? id : null
}

function Detalhe({ alunoId, treinoId }: { alunoId: number; treinoId: number }) {
  const navegar = useNavigate()
  const [ficha, setFicha] = useState<Ficha>()
  const [erro, setErro] = useState<string>()
  const [erroExclusao, setErroExclusao] = useState<string>()
  const [recarregar, setRecarregar] = useState(0)
  const [excluindo, setExcluindo] = useState(false)
  const exclusao = useRef(false)

  useEffect(() => {
    let ativo = true
    getFicha(treinoId).then(data => {
      if (ativo) setFicha(data)
    }).catch((error: unknown) => {
      if (ativo) setErro(getErrorMessage(error))
    })
    return () => { ativo = false }
  }, [treinoId, recarregar])

  const aluno = `/personal/alunos/${alunoId}`
  async function excluir() {
    if (exclusao.current || !window.confirm('Excluir definitivamente este treino sem execuções?')) return
    exclusao.current = true
    setExcluindo(true)
    setErroExclusao(undefined)
    try {
      await excluirTreino(treinoId)
      navegar(aluno, { replace: true })
    } catch (error: unknown) {
      setErroExclusao(getErrorMessage(error))
    } finally {
      exclusao.current = false
      setExcluindo(false)
    }
  }

  return <section className={styles.page}>
    <Link className={styles.backLink} to={aluno}>← Voltar para o aluno</Link>
    {erro ? <ErrorState message={erro} onRetry={() => {
      setErro(undefined)
      setRecarregar(valor => valor + 1)
    }} /> : !ficha ? <PageLoader /> : ficha.treino.alunoId !== alunoId ? (
      <div role="alert">
        <h1>Treino associado a outro aluno</h1>
        <Link to={`/personal/alunos/${ficha.treino.alunoId}`}>Ir para o aluno correto</Link>
      </div>
    ) : <>
      <header className={styles.workoutHeader}>
        <div className={styles.titleRow}>
          <h1>{ficha.treino.nome}</h1>
          <span className={ficha.treino.ativo ? styles.activeStatus : styles.inactiveStatus}>
            {ficha.treino.ativo ? 'Ativo' : 'Inativo'}
          </span>
        </div>
        <p className={styles.studentName}>{ficha.treino.alunoNome}</p>
        {ficha.treino.descricao && <p className={styles.description}>{ficha.treino.descricao}</p>}
        <p>{ficha.treino.diasSemana?.length ? ficha.treino.diasSemana.map(dia => dias[dia]).join(' · ') : 'Sem programação semanal'}</p>
        {ficha.treino.editavel !== false && <div className={styles.workoutHeaderActions}>
          {!excluindo && <Link className={styles.editWorkoutButton} to="ficha">Editar ficha</Link>}
          <button className={styles.deactivateWorkoutButton} type="button" disabled={excluindo}
            onClick={() => void excluir()}>{excluindo ? 'Excluindo…' : 'Excluir treino'}</button>
        </div>}
        {erroExclusao && <p role="alert">{erroExclusao}</p>}
      </header>
      <section aria-labelledby="prescricao">
        <h2 id="prescricao">Prescrição</h2>
        <PrescricaoList itens={ficha.exercicios} />
      </section>
    </>}
  </section>
}

export default function PersonalTreinoPage() {
  const params = useParams()
  const alunoId = parseId(params.alunoId)
  const treinoId = parseId(params.treinoId)
  if (!alunoId || !treinoId) return <ErrorState message="O identificador do aluno ou do treino é inválido." />
  return <Detalhe key={`${alunoId}/${treinoId}`} alunoId={alunoId} treinoId={treinoId} />
}
