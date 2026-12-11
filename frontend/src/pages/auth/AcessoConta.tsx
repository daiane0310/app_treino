import { useEffect, useRef, useState, type FormEvent } from 'react'
import { Link } from 'react-router-dom'
import { publicApi } from '../../services/api'
import { erroAdmin } from '../../services/adminService'
import { getErrorMessage } from '../../utils/getErrorMessage'
import s from './LoginPage.module.css'

type Modo = 'recuperacao' | 'primeiro-acesso' | 'redefinir-senha'

const titulo: Record<Modo, string> = {
  recuperacao: 'Recuperar senha', 'primeiro-acesso': 'Primeiro acesso', 'redefinir-senha': 'Redefinir senha',
}

export default function AcessoConta({ modo }: { modo: Modo }) {
  const recuperacao = modo === 'recuperacao'
  const [token] = useState(() => new URLSearchParams(window.location.hash.slice(1)).get('token'))
  const [erro, setErro] = useState('')
  const [mensagem, setMensagem] = useState('')
  const [salvando, setSalvando] = useState(false)
  const requisicao = useRef<AbortController>(null)

  useEffect(() => {
    if (window.location.hash) {
      window.history.replaceState(window.history.state, '', window.location.pathname)
    }
    return () => requisicao.current?.abort()
  }, [])

  async function enviar(e: FormEvent<HTMLFormElement>) {
    e.preventDefault()
    if (requisicao.current) return
    setErro('')
    const form = new FormData(e.currentTarget)
    const senha = String(form.get('senha') ?? '')
    const confirmacao = String(form.get('confirmacao') ?? '')
    if (!recuperacao && senha !== confirmacao) {
      setErro('As senhas precisam coincidir.')
      return
    }
    const controller = new AbortController()
    requisicao.current = controller
    setSalvando(true)
    try {
      const resposta = await publicApi.post<{ mensagem: string }>(`/auth/${modo}`, recuperacao
        ? { email: form.get('email') }
        : { token, senha, confirmacao }, { signal: controller.signal })
      if (!controller.signal.aborted) setMensagem(resposta.data.mensagem)
    } catch (e) {
      if (!controller.signal.aborted) {
        const detalhe = erroAdmin(e)
        setErro(detalhe.campos.senha ?? detalhe.campos.confirmacao ?? getErrorMessage(e))
      }
    } finally {
      requisicao.current = null
      if (!controller.signal.aborted) setSalvando(false)
    }
  }

  return <main className={s.page}>
    <section className={s.card} aria-labelledby="conta-titulo">
      <header className={s.header}>
        <p className={s.brand}>Kady</p>
        <h1 id="conta-titulo">{titulo[modo]}</h1>
        <p className={s.supportText}>{recuperacao
          ? 'Informe o e-mail cadastrado para receber as instruções.'
          : 'Use uma senha com pelo menos 12 caracteres.'}</p>
      </header>
      {mensagem ? <p role="status">{mensagem}</p> :
        !recuperacao && !token ? <p role="alert" className={s.error}>
          Link inválido ou expirado. {modo === 'primeiro-acesso' ? 'Peça um novo convite ao administrador.' :
            <Link to="/esqueci-minha-senha">Solicitar novo link</Link>}
        </p> : <form className={s.form} onSubmit={enviar}>
          {recuperacao ? <label className={s.field}>E-mail
            <input name="email" type="email" autoComplete="email" required maxLength={255} disabled={salvando} />
          </label> : <>
            <label className={s.field}>Nova senha
              <input name="senha" type="password" autoComplete="new-password" minLength={12} required disabled={salvando} />
            </label>
            <label className={s.field}>Confirmar senha
              <input name="confirmacao" type="password" autoComplete="new-password" minLength={12} required disabled={salvando} />
            </label>
          </>}
          {erro && <p role="alert" className={s.error}>{erro}</p>}
          <button className={s.submitButton} disabled={salvando}>
            {salvando ? 'Enviando…' : recuperacao ? 'Enviar instruções' : 'Salvar senha'}
          </button>
        </form>}
      <Link className={s.contaLink} to="/login">Voltar ao login</Link>
    </section>
  </main>
}
