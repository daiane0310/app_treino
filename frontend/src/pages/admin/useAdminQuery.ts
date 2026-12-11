import { useEffect, useState } from 'react'
import { consultarAdmin, erroAdmin } from '../../services/adminService'

export function useAdminQuery<T>(url: string) {
  const [versao, setVersao] = useState(0)
  const [estado, setEstado] = useState<{ chave: string; dados?: T; erro?: string }>()
  const chave = `${url}#${versao}`

  useEffect(() => {
    const controller = new AbortController()
    consultarAdmin<T>(url, controller.signal).then(dados => {
      if (!controller.signal.aborted) setEstado({ chave, dados })
    }).catch((erro: unknown) => {
      if (!controller.signal.aborted) setEstado({ chave, erro: erroAdmin(erro).mensagem })
    })
    return () => controller.abort()
  }, [url, chave])

  const atual = estado?.chave === chave ? estado : undefined
  return { ...atual, atualizar: () => setVersao(v => v + 1) }
}
