import { useRef, useState, type FormEvent } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import ErrorState from '../../components/feedback/ErrorState'
import {
  acaoConta, cadastrarUsuario, editarConta, erroAdmin, redefinirSenhaConta,
  type AuditoriaConta, type Conta, type ContaResumo, type DadosConta, type Pagina, type StatusConta,
} from '../../services/adminService'
import type { TipoUsuario } from '../../types/auth'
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
  const consulta = useAdminQuery<Pagina<ContaResumo>>(`/admin/usuarios?${url}`)
  return <>
    <Titulo titulo="Usuários" descricao="Gerencie o cadastro e o acesso de cada usuário."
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
          <span className={s.badge}>{nomePerfil[u.tipo]} · {nomeStatus[u.status]}</span>
          <Link className={s.secondary} to={String(u.id)} aria-label={`Ver detalhes de ${u.nome}`}>Detalhes</Link>
        </li>)}</ul>}
      </Resultados>
    </section>
  </>
}

const nomeStatus: Record<StatusConta, string> = {
  AGUARDANDO_ATIVACAO: 'Aguardando ativação', ATIVA: 'Ativa', DESATIVADA: 'Desativada',
}

const nomeAcao: Record<string, string> = {
  CADASTRO: 'Cadastro', EDICAO: 'Edição cadastral', EDICAO_COM_EMAIL: 'Alteração de e-mail',
  REATIVACAO: 'Reativação', DESATIVACAO: 'Desativação',
  REDEFINICAO_ADMINISTRATIVA: 'Redefinição administrativa de senha', REENVIO_CONVITE: 'Reenvio de convite',
}

function dadosDaConta(form: HTMLFormElement): DadosConta {
  const dados = new FormData(form)
  return {
    nome: String(dados.get('nome') ?? ''),
    email: String(dados.get('email') ?? ''),
    cpf: String(dados.get('cpf') ?? ''),
    nascimento: String(dados.get('nascimento') ?? ''),
  }
}

export function AdminUsuarioDetalhe() {
  const { id } = useParams()
  const consulta = useAdminQuery<Conta>(`/admin/usuarios/${id}/conta`)
  const auditoria = useAdminQuery<AuditoriaConta[]>(`/admin/usuarios/${id}/auditoria`)
  const [salvando, setSalvando] = useState(false)
  const [mensagem, setMensagem] = useState('')
  const [erro, setErro] = useState<ReturnType<typeof erroAdmin>>()
  const [alterandoSenha, setAlterandoSenha] = useState(false)
  const lock = useRef(false)

  async function executar(operacao: () => Promise<unknown>, sucesso: string) {
    if (lock.current) return
    lock.current = true
    setSalvando(true)
    setErro(undefined)
    setMensagem('')
    try {
      await operacao()
      setMensagem(sucesso)
      consulta.atualizar()
      auditoria.atualizar()
    } catch (e) {
      setErro(erroAdmin(e))
    } finally {
      setSalvando(false)
      lock.current = false
    }
  }

  const conta = consulta.dados
  const voltar = <Link className={s.secondary} to="/admin/usuarios">Voltar aos usuários</Link>
  return <>
    <Titulo titulo="Detalhes do usuário" descricao="Gerencie o cadastro e o acesso desta conta." acao={voltar} />
    {mensagem && <p className={s.success} role="status">{mensagem}</p>}
    {erro && <p className={s.error} role="alert">{erro.mensagem}</p>}
    {consulta.erro ? <ErrorState message={consulta.erro} onRetry={consulta.atualizar} /> :
      !conta ? <p role="status">Carregando usuário…</p> : <>
        <section className={s.panel}>
          <h2>{conta.nome}</h2>
          <p>{nomePerfil[conta.tipo]} · <strong>{nomeStatus[conta.status]}</strong></p>
          <div className={s.actions}>
            {conta.status === 'DESATIVADA'
              ? <button className={s.secondary} disabled={salvando} onClick={() => void executar(
                () => acaoConta(conta.id, 'ativar'), 'Conta reativada.',
              )}>Reativar conta</button>
              : <button className={s.secondary} disabled={salvando} onClick={() => {
                if (window.confirm(`Desativar a conta de ${conta.nome} e encerrar as sessões?`)) {
                  void executar(() => acaoConta(conta.id, 'desativar'), 'Conta desativada.')
                }
              }}>Desativar conta</button>}
            {conta.status === 'AGUARDANDO_ATIVACAO' && <button className={s.secondary} disabled={salvando}
              onClick={() => void executar(() => acaoConta(conta.id, 'convite'), 'Reenvio de convite solicitado.')}>
              Reenviar convite
            </button>}
            {conta.status === 'ATIVA' && <button className={s.secondary} disabled={salvando}
              aria-expanded={alterandoSenha}
              onClick={() => setAlterandoSenha(valor => !valor)}>Redefinir senha</button>}
          </div>
        </section>
        {alterandoSenha && conta.status === 'ATIVA' && <form className={s.form} onSubmit={e => {
          e.preventDefault()
          const dados = new FormData(e.currentTarget)
          if (!window.confirm('Redefinir a senha e encerrar as sessões desta conta?')) return
          void executar(async () => {
            await redefinirSenhaConta(conta.id, String(dados.get('senha')), String(dados.get('confirmacao')))
            setAlterandoSenha(false)
          }, 'Senha redefinida e sessões anteriores revogadas.')
        }}>
          <h2>Definir nova senha</h2>
          <fieldset disabled={salvando}>
            <CamposSenha erros={erro?.campos} />
          </fieldset>
          <button className={s.primary} disabled={salvando}>Confirmar redefinição</button>
        </form>}
        <form key={`${conta.id}-${conta.email}-${conta.nome}-${conta.cpf}-${conta.nascimento}`} className={s.form}
          onSubmit={e => {
            e.preventDefault()
            const dados = dadosDaConta(e.currentTarget)
            void executar(() => editarConta(conta.id, dados), 'Dados cadastrais salvos.')
          }}>
          <h2>Dados cadastrais</h2>
          <fieldset disabled={salvando}>
            <CamposConta conta={conta} erros={erro?.campos} />
          </fieldset>
          <button className={s.primary} disabled={salvando}>Salvar dados</button>
        </form>
        <section className={s.panel}>
          <h2>Atividade administrativa</h2>
          {auditoria.erro ? <ErrorState message={auditoria.erro} onRetry={auditoria.atualizar} /> :
            !auditoria.dados ? <p role="status">Carregando atividade…</p> :
            !auditoria.dados.length ? <p>Nenhuma alteração registrada.</p> : <ul className={s.list}>
              {auditoria.dados.map((linha, index) => <li className={s.row} key={`${linha.ocorridoEm}-${index}`}>
                <strong>{nomeAcao[linha.acao] ?? linha.acao}</strong>
                <small>{new Date(linha.ocorridoEm).toLocaleString('pt-BR')} · Administrador #{linha.administradorId}</small>
              </li>)}
            </ul>}
        </section>
      </>}
  </>
}

export function AdminUsuarioNovo() {
  const [erro, setErro] = useState<ReturnType<typeof erroAdmin>>()
  const [salvando, setSalvando] = useState(false)
  const [sucesso, setSucesso] = useState(false)
  const lock = useRef(false)
  const navegar = useNavigate()

  async function enviar(e: FormEvent<HTMLFormElement>) {
    e.preventDefault()
    if (lock.current) return
    lock.current = true
    setErro(undefined)
    setSalvando(true)
    const form = e.currentTarget
    const dados = dadosDaConta(form)
    const tipo = String(new FormData(form).get('tipo')) as TipoUsuario
    try {
      await cadastrarUsuario({ ...dados, tipo })
      setSucesso(true)
    } catch (e) {
      setErro(erroAdmin(e))
    } finally {
      setSalvando(false)
      lock.current = false
    }
  }

  return <>
    <Titulo titulo="Cadastrar usuário" descricao="A pessoa recebe um convite para criar a senha no primeiro acesso." />
    {sucesso ? <section className={s.panel}>
      <p className={s.success} role="status">Usuário cadastrado. Envio do convite solicitado.</p>
      <Link className={s.primary} to="/admin/usuarios">Voltar aos usuários</Link>
    </section> : <form className={s.form} onSubmit={enviar}>
      {erro && <p className={s.error} role="alert">{erro.mensagem}</p>}
      <fieldset disabled={salvando}>
        <CamposConta erros={erro?.campos} />
        <div className={s.field}>
          <label htmlFor="cadastro-perfil">Perfil</label>
          <select name="tipo" id="cadastro-perfil" defaultValue="ALUNO" aria-invalid={!!erro?.campos.tipo}
            aria-describedby={erro?.campos.tipo ? 'cadastro-perfil-erro' : undefined}>
            {Object.entries(nomePerfil).map(([id, nome]) => <option key={id} value={id}>{nome}</option>)}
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

function CamposConta({ conta, erros }: { conta?: Conta; erros?: Record<string, string> }) {
  return <>
    <CampoUsuario nome="nome" label="Nome completo" valor={conta?.nome} erro={erros?.nome} />
    <CampoUsuario nome="email" label="E-mail" tipo="email" valor={conta?.email} erro={erros?.email} />
    <div className={s.formGrid}>
      <CampoUsuario nome="cpf" label="CPF" valor={conta?.cpf ?? ''} erro={erros?.cpf} obrigatorio={!conta || !!conta.cpf} />
      <CampoUsuario nome="nascimento" label="Data de nascimento" tipo="date"
        valor={conta?.nascimento ?? ''} erro={erros?.nascimento} obrigatorio={!conta || !!conta.nascimento} />
    </div>
  </>
}

function CamposSenha({ erros }: { erros?: Record<string, string> }) {
  return <>
    <p>Use pelo menos 12 caracteres.</p>
    <CampoUsuario nome="senha" label="Nova senha" tipo="password" erro={erros?.senha} />
    <CampoUsuario nome="confirmacao" label="Confirmar nova senha" tipo="password" erro={erros?.confirmacao} />
  </>
}

function CampoUsuario({ nome, label, tipo = 'text', erro, valor, obrigatorio = true }: {
  nome: string; label: string; tipo?: 'text' | 'email' | 'password' | 'date'; erro?: string; valor?: string; obrigatorio?: boolean
}) {
  const id = `cadastro-${nome}`
  return <div className={s.field}>
    <label htmlFor={id}>{label}</label>
    <input id={id} name={nome} type={tipo} autoComplete={tipo === 'password' ? 'new-password' : 'off'}
      defaultValue={valor} inputMode={nome === 'cpf' ? 'numeric' : undefined}
      required={obrigatorio} minLength={tipo === 'password' ? 12 : undefined}
      maxLength={tipo === 'password' ? undefined : nome === 'cpf' ? 14 : 255} aria-invalid={!!erro}
      aria-describedby={erro ? `${id}-erro` : undefined} />
    {erro && <small id={`${id}-erro`}>{erro}</small>}
  </div>
}
