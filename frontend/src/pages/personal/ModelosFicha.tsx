import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { getModelosFicha, type ModeloFicha } from '../../services/modeloFichaService'
import { dias } from '../../components/treinos/dias'
import PageLoader from '../../components/feedback/PageLoader'
import { getErrorMessage } from '../../utils/getErrorMessage'
import styles from './PersonalFichaPage.module.css'

export default function ModelosFicha({ base }: { base: string }) {
  const [modelos, setModelos] = useState<ModeloFicha[]>()
  const [erro, setErro] = useState('')

  useEffect(() => {
    let ativo = true
    getModelosFicha().then(registros => { if (ativo) setModelos(registros) })
      .catch(error => { if (ativo) setErro(getErrorMessage(error)) })
    return () => { ativo = false }
  }, [])

  return <section className={styles.page}>
    <h1>Modelos de ficha</h1>
    <p>{base.startsWith('/admin') ? 'Crie modelos disponíveis ao catálogo geral.'
      : 'Use seus modelos ou os modelos gerais ao criar fichas para seus alunos.'}</p>
    <p><Link to={`${base}/novo`}>Novo modelo</Link></p>
    {erro && <p className={styles.error} role="alert">{erro}</p>}
    {!modelos && !erro && <PageLoader />}
    {modelos?.length === 0 && <p>Nenhum modelo cadastrado.</p>}
    <ul className={styles.list}>
      {modelos?.map(modelo => <li className={styles.card} key={modelo.id}>
        <h2>{modelo.nome}</h2>
        <p>{modelo.exercicios.length} {modelo.exercicios.length === 1 ? 'exercício' : 'exercícios'}
          {modelo.diasSemana.length > 0 && ` · ${modelo.diasSemana.map(dia => dias[dia]).join(', ')}`}</p>
        {modelo.descricao && <p>{modelo.descricao}</p>}
        {modelo.editavel
          ? <Link to={`${base}/${modelo.id}`} aria-label={`Editar modelo ${modelo.nome}`}>Editar modelo</Link>
          : <span>Modelo geral</span>}
      </li>)}
    </ul>
  </section>
}
