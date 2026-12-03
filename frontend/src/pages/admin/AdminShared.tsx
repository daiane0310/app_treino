import { useState, type ReactNode } from 'react'
import EmptyState from '../../components/feedback/EmptyState'
import ErrorState from '../../components/feedback/ErrorState'
import type { Pagina } from '../../services/adminService'
import s from './Admin.module.css'

export function Titulo({ titulo, descricao, acao }: { titulo: string; descricao: string; acao?: ReactNode }) {
  return <header className={s.heading}>
    <div><h1>{titulo}</h1><p>{descricao}</p></div>
    {acao}
  </header>
}

export function Busca({ label, onBuscar, filhos }: {
  label: string; onBuscar: (busca: string) => void; filhos?: ReactNode
}) {
  const [texto, setTexto] = useState('')
  return <form className={s.filters} onSubmit={e => { e.preventDefault(); onBuscar(texto.trim()) }}>
    <label className={s.search}>{label}<input type="search" value={texto}
      onChange={e => setTexto(e.target.value)} maxLength={255} /></label>
    {filhos}
    <button className={s.secondary}>Buscar</button>
  </form>
}

export function Resultados<T>({ consulta, vazio, mudarPagina, children }: {
  consulta: { dados?: Pagina<T>; erro?: string; atualizar: () => void }
  vazio: string
  mudarPagina: (pagina: number) => void
  children: (itens: T[]) => ReactNode
}) {
  const { dados, erro, atualizar } = consulta
  if (erro) return <ErrorState message={erro} onRetry={atualizar} />
  if (!dados) return <p className={s.feedback} role="status">Carregando…</p>
  return <>
    {dados.itens.length ? children(dados.itens) :
      <EmptyState title={vazio} description="Confira a pesquisa ou altere os filtros." />}
    {(dados.totalPaginas > 1 || dados.pagina > 0) && <nav className={s.pagination} aria-label="Paginação">
      <button className={s.secondary} type="button" disabled={dados.pagina === 0}
        onClick={() => mudarPagina(dados.pagina - 1)}>Anterior</button>
      <span>Página {dados.pagina + 1} de {Math.max(dados.totalPaginas, dados.pagina + 1)}</span>
      <button className={s.secondary} type="button" disabled={dados.pagina + 1 >= dados.totalPaginas}
        onClick={() => mudarPagina(dados.pagina + 1)}>Próxima</button>
    </nav>}
  </>
}
