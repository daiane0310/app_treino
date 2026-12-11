import { useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import { descartarExecucao, finalizarExecucao, getExecucao } from '../../services/execucaoTreinoService'
import type { ExecucaoTreinoDetalheResponse, ExecucaoTreinoResponse } from '../../types/execucaoTreino'
import { ResultadosDaSessao } from '../../components/acompanhamento/Resultados'
import { alunoError } from './alunoUtils'
import s from '../../components/acompanhamento/Acompanhamento.module.css'

export default function ConfirmarFinalizacao({ id, concluido }: {
  id: number; concluido: (dados: ExecucaoTreinoResponse) => void
}) {
  const dialog = useRef<HTMLDialogElement>(null)
  const descarte = useRef<HTMLDialogElement>(null)
  const ocupado = useRef(false)
  const [busy, setBusy] = useState(false)
  const [erro, setErro] = useState('')
  const [resumo, setResumo] = useState<ExecucaoTreinoDetalheResponse>()

  async function operar(acao: () => Promise<void>) {
    if (ocupado.current) return
    ocupado.current = true
    setBusy(true)
    setErro('')
    try {
      await acao()
    } catch (error) {
      setErro(alunoError(error))
    } finally {
      ocupado.current = false
      setBusy(false)
    }
  }

  function confirmar() {
    void operar(async () => {
      setResumo(undefined)
      dialog.current?.showModal()
      const sessao = await getExecucao(id)
      if (sessao.status !== 'EM_ANDAMENTO') {
        dialog.current?.close()
        concluido(sessao)
      } else {
        setResumo(sessao)
      }
    })
  }

  function encerrar(acao: () => Promise<ExecucaoTreinoResponse>, modal: HTMLDialogElement | null) {
    void operar(async () => {
      let sessao
      try {
        sessao = await acao()
      } catch (erroEncerramento) {
        // Uma falha no transporte pode ocorrer depois de o servidor encerrar a sessão.
        let statusAtual: ExecucaoTreinoDetalheResponse | undefined
        try { statusAtual = await getExecucao(id) } catch { /* Estado ainda desconhecido. */ }
        if (!statusAtual || statusAtual.status === 'EM_ANDAMENTO') throw erroEncerramento
        sessao = statusAtual
      }
      modal?.close()
      concluido(sessao)
    })
  }

  return <>
    <div className={s.actions}>
      <button type="button" className={s.primary} disabled={busy} onClick={confirmar}>Finalizar treino</button>
      <Link className={s.button} to="/aluno/treinos">Sair e continuar depois</Link>
      <button type="button" className={s.button} disabled={busy} onClick={() => {
        setErro('')
        descarte.current?.showModal()
      }}>Descartar treino</button>
    </div>
    <dialog ref={dialog} className={s.dialog} aria-labelledby="finalizar-titulo"
      onCancel={event => { if (ocupado.current) event.preventDefault() }}>
      <h2 id="finalizar-titulo">Confirmar finalização</h2>
      <p>Confira os resultados salvos. Depois de finalizar, a sessão ficará disponível somente para consulta.</p>
      {erro && <p className={s.error} role="alert">{erro}</p>}
      {resumo ? <ResultadosDaSessao execucao={resumo} /> : busy && <p role="status">Carregando resultados…</p>}
      <div className={s.actions}>
        <button type="button" className={s.button} disabled={busy} onClick={() => dialog.current?.close()}>Voltar</button>
        <button type="button" className={s.primary} disabled={busy || !resumo} onClick={() => encerrar(() => finalizarExecucao(id), dialog.current)}>Confirmar e finalizar</button>
      </div>
    </dialog>
    <dialog ref={descarte} className={s.dialog} aria-labelledby="descartar-titulo"
      onCancel={event => { if (ocupado.current) event.preventDefault() }}>
      <h2 id="descartar-titulo">Descartar esta sessão?</h2>
      <p>A sessão será encerrada e ficará fora dos indicadores de treino. Você poderá iniciar outra sessão.</p>
      {erro && <p className={s.error} role="alert">{erro}</p>}
      <div className={s.actions}>
        <button type="button" className={s.button} disabled={busy} onClick={() => descarte.current?.close()}>Voltar</button>
        <button type="button" className={s.primary} disabled={busy}
          onClick={() => encerrar(() => descartarExecucao(id), descarte.current)}>Confirmar descarte</button>
      </div>
    </dialog>
  </>
}
