import { useRef, useState } from 'react'
import { finalizarExecucao, getExecucao } from '../../services/execucaoTreinoService'
import type { ExecucaoTreinoDetalheResponse, ExecucaoTreinoResponse } from '../../types/execucaoTreino'
import { ResultadosDaSessao } from '../../components/acompanhamento/Resultados'
import { alunoError } from './alunoUtils'
import s from '../../components/acompanhamento/Acompanhamento.module.css'

export default function ConfirmarFinalizacao({ id, concluido }: {
  id: number; concluido: (dados: ExecucaoTreinoResponse) => void
}) {
  const dialog = useRef<HTMLDialogElement>(null)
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

  function finalizar() {
    void operar(async () => {
      let sessao
      try {
        sessao = await finalizarExecucao(id)
      } catch (erroFinalizacao) {
        // Uma falha no transporte pode ocorrer depois de o servidor gravar a conclusão.
        let statusAtual: ExecucaoTreinoDetalheResponse | undefined
        try { statusAtual = await getExecucao(id) } catch { /* Estado ainda desconhecido. */ }
        if (!statusAtual || statusAtual.status === 'EM_ANDAMENTO') throw erroFinalizacao
        sessao = statusAtual
      }
      dialog.current?.close()
      concluido(sessao)
    })
  }

  return <>
    <button type="button" className={s.primary} disabled={busy} onClick={confirmar}>Finalizar treino</button>
    <dialog ref={dialog} className={s.dialog} aria-labelledby="finalizar-titulo"
      onCancel={event => { if (ocupado.current) event.preventDefault() }}>
      <h2 id="finalizar-titulo">Confirmar finalização</h2>
      <p>Confira os resultados salvos. Depois de finalizar, a sessão ficará disponível somente para consulta.</p>
      {erro && <p className={s.error} role="alert">{erro}</p>}
      {resumo ? <ResultadosDaSessao execucao={resumo} /> : busy && <p role="status">Carregando resultados…</p>}
      <div className={s.actions}>
        <button type="button" className={s.button} disabled={busy} onClick={() => dialog.current?.close()}>Voltar</button>
        <button type="button" className={s.primary} disabled={busy || !resumo} onClick={finalizar}>Confirmar e finalizar</button>
      </div>
    </dialog>
  </>
}
