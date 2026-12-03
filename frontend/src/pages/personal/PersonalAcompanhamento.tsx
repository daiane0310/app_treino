import { Link, useParams } from 'react-router-dom'
import Evolucao from '../../components/acompanhamento/Evolucao'
import { DetalheResultado, Historico } from '../../components/acompanhamento/Resultados'
import ErrorState from '../../components/feedback/ErrorState'
import s from '../../components/acompanhamento/Acompanhamento.module.css'

function idValido(valor: string | undefined) {
  const id = Number(valor)
  return /^\d+$/.test(valor ?? '') && Number.isSafeInteger(id) && id > 0 ? id : null
}

export function PersonalAcompanhamento({ evolucao = false }: { evolucao?: boolean }) {
  const id = idValido(useParams().alunoId)
  if (!id) return <ErrorState message="Aluno inválido." />
  const base = `/alunos/${id}/acompanhamento`
  return <main className={s.page}>
    <Link to={`/personal/alunos/${id}`}>Voltar ao aluno</Link>
    <h1>{evolucao ? 'Evolução do aluno' : 'Histórico de resultados'}</h1>
    {evolucao ? <Evolucao key={id} base={base} /> :
      <Historico key={id} base={base} url={execucao => `/personal/resultados/${execucao}`} />}
  </main>
}

export function PersonalResultado() {
  const id = idValido(useParams().execucaoId)
  return id === null ? <ErrorState message="Sessão inválida." /> :
    <DetalheResultado id={id} voltar="/personal/alunos" textoVoltar="Voltar aos alunos" />
}
