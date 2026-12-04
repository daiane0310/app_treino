import { useState, type FormEvent } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import ErrorState from '../../components/feedback/ErrorState'
import { cadastrarUsuario, erroAdmin, type Pagina } from '../../services/adminService'
import type { TipoUsuario, UsuarioMeResponse } from '../../types/auth'
import { Busca, Resultados, Titulo } from './AdminShared'
import { useAdminQuery } from './useAdminQuery'
import s from './Admin.module.css'

const nomePerfil: Record<TipoUsuario, string> = {
  ADMIN: 'Administrador', PERSONAL: 'Personal', ALUNO: 'Aluno',
}

export function AdminUsuarios() {
  const [busca, setBusca] = useState('')
  const [tipo, setTipo] = useState('')
  const [pagina, setPagina] = useState(0)
  const url = new URLSearchParams({ busca, pagina: String(pagina) })
  if (tipo) url.set('tipo', tipo)
  const consulta = useAdminQuery<Pagina<UsuarioMeResponse>>(`/admin/usuarios?${url}`)
  return <>
    <Titulo titulo="Usuários" descricao="Consulte os perfis e cadastre novos alunos ou personais."
      acao={<Link className={s.primary} to="novo">Cadastrar usuário</Link>} />
    <section className={s.panel} aria-label="Listagem de usuários">
      <Busca label="Nome ou e-mail" onBuscar={texto => { setBusca(texto); setPagina(0) }} filhos={
        <label>Perfil<select aria-label="Perfil" value={tipo} onChange={e => { setTipo(e.target.value); setPagina(0) }}>
          <option value="">Todos os perfis</option>
          {Object.entries(nomePerfil).map(([id, nome]) => <option key={id} value={id}>{nome}</option>)}
        </select></label>
      } />
      <Resultados consulta={consulta} vazio="Nenhum usuário encontrado" mudarPagina={setPagina}>{itens =>
        <ul className={s.list}>{itens.map(u => <li key={u.id} className={s.row}>
          <div><strong>{u.nome}</strong><small>{u.email}</small></div>
          <span className={s.badge}>{nomePerfil[u.tipo]}</span>
          <Link className={s.secondary} to={String(u.id)} aria-label={`Ver detalhes de ${u.nome}`}>Detalhes</Link>
        </li>)}</ul>}
      </Resultados>
    </section>
  </>
}

export function AdminUsuarioDetalhe() {
  const { id } = useParams()
  const consulta = useAdminQuery<UsuarioMeResponse>(`/admin/usuarios/${id}`)
  return <>
    <Titulo titulo="Detalhes do usuário" descricao="Informações básicas da conta."
      acao={<Link className={s.secondary} to="/admin/usuarios">Voltar aos usuários</Link>} />
    {consulta.erro ? <ErrorState message={consulta.erro} onRetry={consulta.atualizar} /> :
      !consulta.dados ? <p role="status">Carregando usuário…</p> :
      <dl className={s.details}>
        <div><dt>Nome</dt><dd>{consulta.dados.nome}</dd></div>
        <div><dt>E-mail</dt><dd>{consulta.dados.email}</dd></div>
        <div><dt>Perfil</dt><dd>{nomePerfil[consulta.dados.tipo]}</dd></div>
      </dl>}
  </>
}

export function AdminUsuarioNovo() {
  const [tipo, setTipo] = useState<'ALUNO' | 'PERSONAL'>('ALUNO')
  const [erro, setErro] = useState<{ mensagem: string; campos: Record<string, string> }>()
  const [salvando, setSalvando] = useState(false)
  const [sucesso, setSucesso] = useState(false)
  const navegar = useNavigate()

  async function enviar(e: FormEvent<HTMLFormElement>) {
    e.preventDefault()
    if (salvando) return
    setErro(undefined)
    const form = e.currentTarget
    const dados = new FormData(form)
    const senha = String(dados.get('senha'))
    if (senha !== dados.get('confirmacao')) {
      setErro({ mensagem: 'Confira a confirmação da senha.', campos: { confirmacao: 'As senhas precisam coincidir.' } })
      return
    }
    setSalvando(true)
    try {
      await cadastrarUsuario({ nome: String(dados.get('nome')).trim(), email: String(dados.get('email')).trim(), senha, tipo })
      form.reset()
      setTipo('ALUNO')
      setSucesso(true)
    } catch (e) {
      setErro(erroAdmin(e))
    } finally {
      setSalvando(false)
    }
  }

  return <>
    <Titulo titulo="Cadastrar usuário" descricao="Crie uma conta para um aluno ou personal." />
    {sucesso ? <section className={s.panel}>
      <p className={s.success} role="status">Usuário cadastrado com sucesso.</p>
      <Link className={s.primary} to="/admin/usuarios">Voltar aos usuários</Link>
    </section> : <form className={s.form} onSubmit={enviar}>
      {erro && <p className={s.error} role="alert">{erro.mensagem}</p>}
      <fieldset disabled={salvando}>
        <CampoUsuario nome="nome" label="Nome" erro={erro?.campos.nome} />
        <CampoUsuario nome="email" label="E-mail" tipo="email" erro={erro?.campos.email} />
        <div className={s.formGrid}>
          <CampoUsuario nome="senha" label="Senha" tipo="password" erro={erro?.campos.senha} />
          <CampoUsuario nome="confirmacao" label="Confirmar senha" tipo="password" erro={erro?.campos.confirmacao} />
        </div>
        <div className={s.field}>
          <label htmlFor="cadastro-perfil">Perfil</label>
          <select id="cadastro-perfil" value={tipo} aria-invalid={!!erro?.campos.tipo}
            aria-describedby={erro?.campos.tipo ? 'cadastro-perfil-erro' : undefined}
            onChange={e => setTipo(e.target.value === 'PERSONAL' ? 'PERSONAL' : 'ALUNO')}>
            <option value="ALUNO">Aluno</option><option value="PERSONAL">Personal</option>
          </select>
          {erro?.campos.tipo && <small id="cadastro-perfil-erro">{erro.campos.tipo}</small>}
        </div>
      </fieldset>
      <div className={s.actions}>
        <button className={s.primary} disabled={salvando}>{salvando ? 'Salvando…' : 'Salvar usuário'}</button>
        <button className={s.secondary} type="button" disabled={salvando} onClick={() => navegar('/admin/usuarios')}>Cancelar</button>
      </div>
    </form>}
  </>
}


function CampoUsuario({ nome, label, tipo = 'text', erro }: {
  nome: string; label: string; tipo?: 'text' | 'email' | 'password'; erro?: string
}) {
  const id = `cadastro-${nome}`
  return <div className={s.field}>
    <label htmlFor={id}>{label}</label>
    <input id={id} name={nome} type={tipo} autoComplete={tipo === 'password' ? 'new-password' : 'off'}
      required maxLength={tipo === 'password' ? undefined : 255} aria-invalid={!!erro}
      aria-describedby={erro ? `${id}-erro` : undefined} />
    {erro && <small id={`${id}-erro`}>{erro}</small>}
  </div>
}
