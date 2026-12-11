import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import EmptyState from '../../components/feedback/EmptyState'
import ErrorState from '../../components/feedback/ErrorState'
import { getAntigosAlunos, getMeusAlunos } from '../../services/alunoService'
import type { AlunoResumoResponse } from '../../types/aluno'
import { getErrorMessage } from '../../utils/getErrorMessage'
import styles from './PersonalAlunosPage.module.css'

function PersonalAlunosPage() {
  const [busca, setBusca] = useState('')
  const [alunos, setAlunos] = useState<AlunoResumoResponse[]>([])
  const [antigos, setAntigos] = useState<Pick<AlunoResumoResponse, 'id' | 'nome'>[]>([])
  const [isLoading, setIsLoading] = useState(true)
  const [errorMessage, setErrorMessage] = useState<string | null>(null)
  const [reloadKey, setReloadKey] = useState(0)

  useEffect(() => {
    let isActive = true

    async function loadAlunos() {
      setIsLoading(true)
      setErrorMessage(null)

      try {
        const [response, anteriores] = await Promise.all([getMeusAlunos(), getAntigosAlunos()])
        if (isActive) {
          setAlunos(response)
          setAntigos(anteriores)
        }
      } catch (error: unknown) {
        if (isActive) {
          setErrorMessage(getErrorMessage(error))
        }
      } finally {
        if (isActive) {
          setIsLoading(false)
        }
      }
    }

    void loadAlunos()

    return () => {
      isActive = false
    }
  }, [reloadKey])

  const filtrados = alunos.filter(aluno => aluno.nome.toLocaleLowerCase('pt-BR')
    .includes(busca.trim().toLocaleLowerCase('pt-BR')))

  return (
    <section className={styles.page}>
      <header className={styles.header}>
        <p className={styles.eyebrow}>Acompanhamento</p>
        <h1>Meus alunos</h1>
        <p>Consulte os alunos atualmente vinculados ao seu perfil.</p>
      </header>

      {isLoading && (
        <div className={styles.loading} role="status" aria-live="polite">
          Carregando alunos...
        </div>
      )}

      {!isLoading && errorMessage && (
        <ErrorState
          message={errorMessage}
          onRetry={() => setReloadKey((current) => current + 1)}
        />
      )}

      {!isLoading && !errorMessage && alunos.length === 0 && (
        <EmptyState
          title="Nenhum aluno vinculado"
          description="Quando houver alunos vinculados ao seu perfil, eles aparecerão aqui."
        />
      )}

      {!isLoading && !errorMessage && alunos.length > 0 && (
        <label className={styles.search}>Buscar aluno por nome
          <input type="search" value={busca} onChange={e => setBusca(e.target.value)} />
        </label>
      )}

      {!isLoading && !errorMessage && alunos.length > 0 && filtrados.length === 0 && (
        <EmptyState title="Nenhum aluno encontrado" description="Confira o nome e tente outra pesquisa." />
      )}

      {!isLoading && !errorMessage && filtrados.length > 0 && (
        <ul className={styles.grid} aria-label="Alunos vinculados">
          {filtrados.map((aluno) => (
            <li key={aluno.id} className={styles.card}>
              <span className={styles.avatar} aria-hidden="true">
                {aluno.nome.trim().charAt(0).toUpperCase()}
              </span>
              <div className={styles.details}>
                <h2>{aluno.nome}</h2>
                <p>{aluno.email}</p>
              </div>
              <Link className={styles.action} to={`/personal/alunos/${aluno.id}`}>
                Ver aluno
              </Link>
            </li>
          ))}
        </ul>
      )}
      {!isLoading && !errorMessage && antigos.length > 0 && (
        <section aria-labelledby="alunos-anteriores">
          <h2 id="alunos-anteriores">Vínculos encerrados</h2>
          <ul className={styles.grid}>{antigos.map(aluno => <li key={aluno.id} className={styles.card}>
            <strong>{aluno.nome}</strong>
            <Link className={styles.action} to={`/personal/alunos/${aluno.id}`}>Acompanhamento anterior</Link>
          </li>)}</ul>
        </section>
      )}
    </section>
  )
}

export default PersonalAlunosPage
