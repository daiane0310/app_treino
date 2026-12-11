import { useState } from 'react'
import { alterarVinculo, criarVinculo, erroAdmin, type OperacaoVinculo, type Pagina, type Vinculo } from '../../services/adminService'
import type { UsuarioMeResponse } from '../../types/auth'
import { Busca, Resultados, Titulo } from './AdminShared'
import { useAdminQuery } from './useAdminQuery'
import s from './Admin.module.css'

function Seletor({ tipo, selecionado, selecionar }: {
  tipo: 'PERSONAL' | 'ALUNO'; selecionado?: UsuarioMeResponse
  selecionar: (u: UsuarioMeResponse) => void
}) {
  const [busca, setBusca] = useState('')
  const [pagina, setPagina] = useState(0)
  const aluno = tipo === 'ALUNO'
  const parametros = new URLSearchParams({ tipo, busca, pagina: String(pagina), tamanho: '5' })
  if (aluno) parametros.set('semVinculo', 'true')
  const consulta = useAdminQuery<Pagina<UsuarioMeResponse>>(`/admin/usuarios?${parametros}`)

  return <section className={s.selector}>
    <h3>{aluno ? 'Aluno sem vínculo' : 'Personal'}</h3>
    <Busca label={aluno ? 'Buscar aluno' : 'Buscar personal'}
      onBuscar={texto => { setBusca(texto); setPagina(0) }} />
    <Resultados consulta={consulta} vazio={aluno ? 'Nenhum aluno elegível encontrado' : 'Nenhum personal encontrado'}
      mudarPagina={setPagina}>{itens =>
      <ul className={s.list}>{itens.map(u => <li key={u.id}>
        <label className={s.option}><input type="radio" name={tipo} checked={selecionado?.id === u.id}
          onChange={() => selecionar(u)} /><div><strong>{u.nome}</strong><small>{u.email}</small></div></label>
      </li>)}</ul>}
    </Resultados>
  </section>
}

function GerenciarVinculo({ vinculo, atualizado }: { vinculo: Vinculo; atualizado: () => void }) {
  const [operacao, setOperacao] = useState<OperacaoVinculo>()
  const [motivo, setMotivo] = useState('')
  const [personal, setPersonal] = useState<UsuarioMeResponse>()
  const [ocupado, setOcupado] = useState(false)
  const [erro, setErro] = useState('')

  async function salvar(event: React.FormEvent) {
    event.preventDefault()
    if (!operacao || ocupado) return
    if (!window.confirm(`Confirma a operação para ${vinculo.alunoNome}?`)) return
    setOcupado(true)
    setErro('')
    try {
      await alterarVinculo(vinculo.id, operacao, motivo, personal?.id)
      setOperacao(undefined)
      atualizado()
    } catch (error) {
      setErro(erroAdmin(error).mensagem)
    } finally {
      setOcupado(false)
    }
  }

  if (vinculo.encerradoEm) return <div>
    <small>Encerrado em {new Date(vinculo.encerradoEm).toLocaleString('pt-BR')}</small>
    <p>{vinculo.tipoEncerramento === 'CORRECAO' ? 'Correção' : vinculo.tipoEncerramento === 'TRANSFERENCIA' ? 'Transferência' : 'Encerramento'} · {vinculo.motivoEncerramento}</p>
  </div>
  if (!operacao) return <button type="button" className={s.secondary} onClick={() => setOperacao('ENCERRAMENTO')}>Gerenciar vínculo</button>

  return <form onSubmit={e => void salvar(e)} aria-label={`Gerenciar vínculo de ${vinculo.alunoNome}`}>
    {erro && <p className={s.error} role="alert">{erro}</p>}
    <label>Operação <select value={operacao} onChange={e => {
      setOperacao(e.target.value as OperacaoVinculo)
      setPersonal(undefined)
    }}>
      <option value="ENCERRAMENTO">Encerrar vínculo</option>
      <option value="TRANSFERENCIA">Transferir aluno</option>
      <option value="CORRECAO">Corrigir vínculo sem treinos</option>
    </select></label>
    {operacao !== 'ENCERRAMENTO' && <Seletor tipo="PERSONAL" selecionado={personal} selecionar={setPersonal} />}
    <label>Motivo <textarea required maxLength={500} value={motivo} onChange={e => setMotivo(e.target.value)} /></label>
    <div className={s.actions}>
      <button className={s.primary} type="submit" disabled={ocupado || !motivo.trim() || (operacao !== 'ENCERRAMENTO' && !personal)}>Confirmar alteração</button>
      <button type="button" className={s.secondary} disabled={ocupado} onClick={() => { setOperacao(undefined); setErro(''); setMotivo(''); setPersonal(undefined) }}>Cancelar</button>
    </div>
  </form>
}

export default function AdminVinculos() {
  const [busca, setBusca] = useState('')
  const [pagina, setPagina] = useState(0)
  const [aberto, setAberto] = useState(false)
  const [personal, setPersonal] = useState<UsuarioMeResponse>()
  const [aluno, setAluno] = useState<UsuarioMeResponse>()
  const [confirmar, setConfirmar] = useState(false)
  const [salvando, setSalvando] = useState(false)
  const [mensagem, setMensagem] = useState('')
  const [erro, setErro] = useState('')
  const consulta = useAdminQuery<Pagina<Vinculo>>(`/admin/vinculos?${new URLSearchParams({ busca, pagina: String(pagina) })}`)

  function cancelar() {
    setAberto(false)
    setConfirmar(false)
    setPersonal(undefined)
    setAluno(undefined)
    setErro('')
  }

  async function salvar() {
    if (!personal || !aluno || salvando) return
    setSalvando(true)
    setErro('')
    try {
      await criarVinculo(personal.id, aluno.id)
      cancelar()
      setMensagem('Vínculo criado com sucesso.')
      setPagina(0)
      consulta.atualizar()
    } catch (e) {
      setErro(erroAdmin(e).mensagem)
    } finally {
      setSalvando(false)
    }
  }

  return <>
    <Titulo titulo="Vínculos" descricao="Consulte as relações existentes e associe alunos aos seus personais."
      acao={!aberto && <button className={s.primary} type="button" onClick={() => {
        setMensagem(''); setAberto(true)
      }}>Novo vínculo</button>} />
    {mensagem && <p className={s.success} role="status">{mensagem}</p>}
    {aberto && <section className={s.panel} aria-label="Novo vínculo">
      <h2>Novo vínculo</h2>
      {erro && <p className={s.error} role="alert">{erro}</p>}
      {confirmar ? <>
        <p>Confirme o vínculo de <strong>{aluno?.nome}</strong> com <strong>{personal?.nome}</strong>.</p>
        <div className={s.actions}>
          <button className={s.primary} type="button" onClick={() => void salvar()} disabled={salvando}>
            {salvando ? 'Salvando…' : 'Confirmar vínculo'}</button>
          <button className={s.secondary} type="button" onClick={() => { setConfirmar(false); setErro('') }}
            disabled={salvando}>Voltar à seleção</button>
        </div>
      </> : <>
        <div className={s.formGrid}>
          <Seletor tipo="PERSONAL" selecionado={personal} selecionar={setPersonal} />
          <Seletor tipo="ALUNO" selecionado={aluno} selecionar={setAluno} />
        </div>
        <p className={s.selection}>Personal: {personal?.nome ?? 'Nenhum selecionado'} · Aluno: {aluno?.nome ?? 'Nenhum selecionado'}</p>
        <div className={s.actions}>
          <button className={s.primary} type="button" disabled={!personal || !aluno} onClick={() => setConfirmar(true)}>Revisar vínculo</button>
          <button className={s.secondary} type="button" onClick={cancelar}>Cancelar</button>
        </div>
      </>}
    </section>}
    <section className={s.panel} aria-label="Vínculos existentes">
      <h2>Vínculos existentes</h2>
      <Busca label="Aluno ou personal" onBuscar={texto => { setBusca(texto); setPagina(0) }} />
      <Resultados consulta={consulta} vazio="Nenhum vínculo encontrado" mudarPagina={setPagina}>{itens =>
        <ul className={s.list}>{itens.map(v => <li key={v.id} className={s.pair}>
          <div><small>Aluno</small><strong>{v.alunoNome}</strong></div>
          <div><small>Personal</small><strong>{v.personalNome}</strong></div>
          <div><small>{v.iniciadoEm ? `Iniciado em ${new Date(v.iniciadoEm).toLocaleString('pt-BR')}` : 'Início legado sem fuso confirmado'}</small>
            <GerenciarVinculo vinculo={v} atualizado={() => {
              setMensagem('Vínculo atualizado com sucesso.')
              consulta.atualizar()
            }} />
          </div>
        </li>)}</ul>}
      </Resultados>
    </section>
  </>
}
