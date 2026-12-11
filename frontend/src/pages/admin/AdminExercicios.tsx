import { useState, type FormEvent } from 'react'
import { erroAdmin, salvarExercicio, type Exercicio as ExercicioBase, type Pagina } from '../../services/adminService'
import { Busca, Resultados, Titulo } from './AdminShared'
import { useAdminQuery } from './useAdminQuery'
import s from './Admin.module.css'

type Exercicio = ExercicioBase & { personalId?: number | null }

function FormExercicio({ exercicio, cancelar, gravado }: {
  exercicio?: Exercicio; cancelar: () => void; gravado: (mensagem: string) => void
}) {
  const [erro, setErro] = useState('')
  const [salvando, setSalvando] = useState(false)

  async function enviar(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (salvando) return
    const dados = new FormData(event.currentTarget)
    const nome = String(dados.get('nome')).trim()
    if (!nome) { setErro('Informe o nome do exercício.'); return }
    setErro('')
    setSalvando(true)
    try {
      await salvarExercicio({ nome, descricao: String(dados.get('descricao')).trim() || null,
        ativo: dados.get('ativo') === 'on' }, exercicio?.id)
      gravado(exercicio ? 'Exercício atualizado com sucesso.' : 'Exercício cadastrado com sucesso.')
    } catch (e) {
      setErro(erroAdmin(e).mensagem)
      setSalvando(false)
    }
  }

  return <form className={s.form} onSubmit={enviar}>
    <h2>{exercicio ? 'Editar exercício' : 'Cadastrar exercício'}</h2>
    {erro && <p className={s.error} role="alert">{erro}</p>}
    <fieldset disabled={salvando}>
      <label>Nome<input name="nome" required maxLength={255} defaultValue={exercicio?.nome} /></label>
      <label>Descrição<textarea name="descricao" rows={4} defaultValue={exercicio?.descricao ?? ''} /></label>
      <label className={s.check}><input type="checkbox" name="ativo" defaultChecked={exercicio?.ativo ?? true} />
        Disponível para novas prescrições</label>
    </fieldset>
    <div className={s.actions}>
      <button className={s.primary} disabled={salvando}>{salvando ? 'Salvando…' : 'Salvar exercício'}</button>
      <button className={s.secondary} type="button" onClick={cancelar} disabled={salvando}>Cancelar</button>
    </div>
  </form>
}

export default function AdminExercicios() {
  const [busca, setBusca] = useState('')
  const [ativo, setAtivo] = useState('')
  const [pagina, setPagina] = useState(0)
  const [edicao, setEdicao] = useState<Exercicio | 'novo'>()
  const [mensagem, setMensagem] = useState('')
  const parametros = new URLSearchParams({ busca, pagina: String(pagina) })
  if (ativo) parametros.set('ativo', ativo)
  const consulta = useAdminQuery<Pagina<Exercicio>>(`/admin/exercicios?${parametros}`)
  return <>
    <Titulo titulo="Catálogo de exercícios" descricao="Gerencie os exercícios disponíveis para as prescrições."
      acao={!edicao && <button className={s.primary} type="button"
        onClick={() => { setEdicao('novo'); setMensagem('') }}>Novo exercício</button>} />
    {mensagem && <p className={s.success} role="status">{mensagem}</p>}
    {edicao && <FormExercicio key={edicao === 'novo' ? 'novo' : edicao.id}
      exercicio={edicao === 'novo' ? undefined : edicao}
      cancelar={() => setEdicao(undefined)} gravado={texto => {
        setMensagem(texto); setEdicao(undefined); consulta.atualizar()
      }} />}
    <section className={s.panel} aria-label="Exercícios cadastrados">
      <Busca label="Nome ou descrição" onBuscar={texto => { setBusca(texto); setPagina(0) }} filhos={
        <label>Status<select aria-label="Status" value={ativo} onChange={e => { setAtivo(e.target.value); setPagina(0) }}>
          <option value="">Todos os status</option><option value="true">Ativos</option><option value="false">Inativos</option>
        </select></label>
      } />
      <Resultados consulta={consulta} vazio="Nenhum exercício encontrado" mudarPagina={setPagina}>{itens =>
        <ul className={s.list}>{itens.map(e => <li key={e.id} className={s.row}>
          <div><strong>{e.nome}</strong><small>{e.personalId == null ? 'Catálogo geral' : `Catálogo particular · Personal #${e.personalId}`}</small>{e.descricao && <small>{e.descricao}</small>}</div>
          <span className={e.ativo ? s.badge : s.inactive}>{e.ativo ? 'Ativo' : 'Inativo'}</span>
          {e.personalId == null && <button className={s.secondary} type="button" aria-label={`Editar ${e.nome}`}
            disabled={!!edicao} onClick={() => { setEdicao(e); setMensagem('') }}>Editar</button>}
        </li>)}</ul>}
      </Resultados>
    </section>
  </>
}
