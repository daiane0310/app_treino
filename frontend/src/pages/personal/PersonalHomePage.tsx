import { Link } from 'react-router-dom'
import { Consulta } from '../../components/acompanhamento/Resultados'
import { dataBrasil, statusExecucao, useConsulta } from '../../components/acompanhamento/consulta'
import s from '../../components/acompanhamento/Acompanhamento.module.css'
import { useAuth } from '../../hooks/useAuth'
import type { StatusExecucaoTreino } from '../../types/execucaoTreino'

interface Resumo {
  alunos: number
  alunosComTreinoAtivo: number
  treinos: number
  atividades: { id: number; alunoNome: string; treinoNome: string; iniciadoEm: string; status: StatusExecucaoTreino }[]
}

export default function PersonalHomePage() {
  const { usuario } = useAuth()
  const resumo = useConsulta<Resumo>('/personais/me/resumo')
  return <section className={s.page}>
    <header className={s.card}>
      <h1>Olá, {usuario?.nome ?? 'Personal'}</h1>
      <p>Acompanhe as atividades e gerencie as prescrições dos seus alunos.</p>
      <Link className={s.primary} to="/personal/alunos">Meus alunos</Link>
    </header>
    <Consulta estado={resumo}>{dados => <>
      <div className={s.grid}>
        <div className={s.card}><p>Alunos vinculados</p><strong className={s.metric}>{dados.alunos}</strong></div>
        <div className={s.card}><p>Alunos com treino ativo</p><strong className={s.metric}>{dados.alunosComTreinoAtivo}</strong></div>
        <div className={s.card}><p>Treinos prescritos</p><strong className={s.metric}>{dados.treinos}</strong></div>
      </div>
      <section className={s.stack} aria-label="Atividades recentes">
        <h2>Atividades recentes</h2>
        {!dados.atividades.length && <p>Nenhuma execução disponível.</p>}
        <ul className={s.list}>{dados.atividades.map(a => <li className={`${s.card} ${s.row}`} key={a.id}>
          <div><strong>{a.alunoNome}</strong><br />
            {a.treinoNome} · {dataBrasil(a.iniciadoEm)} · {statusExecucao[a.status]}</div>
          <Link className={s.button} to={`/personal/resultados/${a.id}`}>Ver execução</Link>
        </li>)}</ul>
      </section>
    </>}</Consulta>
  </section>
}
