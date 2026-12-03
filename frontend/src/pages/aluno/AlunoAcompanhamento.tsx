import { Link, useParams } from 'react-router-dom'
import ErrorState from '../../components/feedback/ErrorState'
import Evolucao from '../../components/acompanhamento/Evolucao'
import { Consulta, DetalheResultado, Historico, ListaSessoes } from '../../components/acompanhamento/Resultados'
import { useConsulta, type Pagina } from '../../components/acompanhamento/consulta'
import s from '../../components/acompanhamento/Acompanhamento.module.css'
import { useAuth } from '../../hooks/useAuth'
import type { ExecucaoTreinoResumoResponse } from '../../types/execucaoTreino'
import type { TreinoResponse } from '../../types/treino'
import { parseAlunoResourceId } from './alunoUtils'

const base = '/alunos/me/acompanhamento'
const url = (id: number) => `/aluno/historico/${id}`

export function AlunoInicio() {
  const { usuario } = useAuth()
  const treinos = useConsulta<TreinoResponse[]>('/alunos/me/treinos')
  const emAndamento = useConsulta<Pagina<ExecucaoTreinoResumoResponse>>(`${base}/historico?status=EM_ANDAMENTO`)
  const recentes = useConsulta<Pagina<ExecucaoTreinoResumoResponse>>(`${base}/historico?status=CONCLUIDO`)

  return <main className={s.page}>
    <header className={s.card}><h1>Olá, {usuario?.nome}</h1>
      <nav className={s.actions} aria-label="Atalhos do aluno">
        <Link className={s.primary} to="/aluno/treinos">Meus treinos</Link>
        <Link className={s.button} to="/aluno/historico">Histórico</Link>
        <Link className={s.button} to="/aluno/evolucao">Evolução</Link>
      </nav>
    </header>
    <section className={s.card}><h2>Treinos disponíveis</h2>
      <Consulta estado={treinos}>{itens => <>
        {!itens.length && <p>Seu Personal ainda não disponibilizou treinos.</p>}
        <ul className={s.list}>{itens.slice(0, 3).map(treino =>
          <li key={treino.id}><Link className={s.button} to={`/aluno/treinos/${treino.id}`}>{treino.nome}</Link></li>)}</ul>
        {itens.length > 3 && <Link to="/aluno/treinos">Ver todos os treinos</Link>}
      </>}</Consulta>
    </section>
    <section className={s.card}><h2>Em andamento</h2>
      <Consulta estado={emAndamento}>{({ itens }) => <>
        {!itens.length && <p>Nenhuma sessão em andamento.</p>}
        <ul className={s.list}>{itens.slice(0, 3).map(item => <li className={s.row} key={item.id}>
          <strong>{item.treinoNome}</strong>
          <Link className={s.primary} to={`/aluno/execucoes/${item.id}`}>Continuar treino</Link>
        </li>)}</ul>
      </>}</Consulta>
    </section>
    <section className={s.stack}><h2>Últimos treinos realizados</h2>
      <Consulta estado={recentes}>{({ itens }) => <ListaSessoes itens={itens.slice(0, 3)} url={url} />}</Consulta>
    </section>
  </main>
}

export function AlunoHistorico() {
  return <main className={s.page}><h1>Histórico de treinos</h1><Historico base={base} url={url} /></main>
}

export function AlunoEvolucao() {
  return <main className={s.page}><h1>Minha evolução</h1><Evolucao base={base} /></main>
}

export function AlunoResultado() {
  const id = parseAlunoResourceId(useParams().execucaoId)
  return id === null ? <ErrorState message="Sessão inválida." /> : <DetalheResultado id={id} voltar="/aluno/historico" />
}
