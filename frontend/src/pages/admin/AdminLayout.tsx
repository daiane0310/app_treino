import { NavLink, Outlet } from 'react-router-dom'
import { useAuth } from '../../hooks/useAuth'
import s from './Admin.module.css'

const links = [
  { url: '/admin', nome: 'Visão geral' },
  { url: '/admin/usuarios', nome: 'Usuários' },
  { url: '/admin/vinculos', nome: 'Vínculos' },
  { url: '/admin/exercicios', nome: 'Exercícios' },
  { url: '/admin/modelos', nome: 'Modelos' },
]

export default function AdminLayout() {
  const { usuario, logout } = useAuth()

  return <div className={s.layout}>
    <aside className={s.sidebar}>
      <NavLink className={s.brand} to="/admin"><span aria-hidden="true">K</span><div>Kady<small>Administração</small></div></NavLink>
      <nav className={s.nav} aria-label="Menu administrativo">
        {links.map(({ url, nome }, i) => <NavLink key={url} to={url} end={i === 0}
          className={({ isActive }) => isActive ? s.active : undefined}>{nome}</NavLink>)}
      </nav>
    </aside>
    <div className={s.workspace}>
      <header className={s.topbar}>
        <div className={s.identity}><span className={s.avatar} aria-hidden="true">{usuario?.nome.charAt(0).toUpperCase()}</span>
          <div><strong>{usuario?.nome}</strong><small>Administrador</small></div>
        </div>
        <button className={s.secondary} type="button" onClick={logout}>Sair</button>
      </header>
      <main className={s.main}><Outlet /></main>
    </div>
  </div>
}
