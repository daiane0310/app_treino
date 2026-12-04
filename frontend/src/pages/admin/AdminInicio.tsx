import { Link } from 'react-router-dom'
import ErrorState from '../../components/feedback/ErrorState'
import type { Resumo } from '../../services/adminService'
import { Titulo } from './AdminShared'
import { useAdminQuery } from './useAdminQuery'
import s from './Admin.module.css'

export default function AdminInicio() {
  const resumo = useAdminQuery<Resumo>('/admin/resumo')
  return <>
    <Titulo titulo="Área Administrativa" descricao="Gerencie usuários, vínculos e o catálogo de exercícios do Kady." />
    {resumo.erro ? <ErrorState message={resumo.erro} onRetry={resumo.atualizar} /> :
      !resumo.dados ? <p className={s.feedback} role="status">Carregando indicadores…</p> :
      <dl className={s.metrics}>
        <div><dt>Alunos cadastrados</dt><dd>{resumo.dados.alunos}</dd></div>
        <div><dt>Personais cadastrados</dt><dd>{resumo.dados.personais}</dd></div>
        <div><dt>Vínculos ativos</dt><dd>{resumo.dados.vinculos}</dd></div>
      </dl>}
    <section className={s.shortcuts} aria-label="Atalhos administrativos">
      <Link to="/admin/usuarios"><strong>Gerenciar usuários</strong><span>Consulte contas e cadastre alunos e personais.</span></Link>
      <Link to="/admin/vinculos"><strong>Organizar vínculos</strong><span>Associe alunos a seus personais.</span></Link>
      <Link to="/admin/exercicios"><strong>Abrir catálogo</strong><span>Cadastre e atualize os exercícios das prescrições.</span></Link>
    </section>
  </>
}
