import { useEffect, useState } from 'react'
import { api } from '../../services/api'
import { getErrorMessage } from '../../utils/getErrorMessage'

export interface Pagina<T> {
  itens: T[]
  pagina: number
  temProxima: boolean
}

export function useConsulta<T>(url: string) {
  const [versao, setVersao] = useState(0)
  const [estado, setEstado] = useState<{ chave: string; dados?: T; erro?: string }>()
  const chave = `${url}#${versao}`

  useEffect(() => {
    const controller = new AbortController()
    api.get<T>(url, { signal: controller.signal }).then(({ data }) => {
      if (!controller.signal.aborted) setEstado({ chave, dados: data })
    }).catch((error: unknown) => {
      if (!controller.signal.aborted) setEstado({ chave, erro: getErrorMessage(error) })
    })
    return () => controller.abort()
  }, [url, chave])

  return {
    ...(estado?.chave === chave ? estado : undefined),
    atualizar: () => setVersao(v => v + 1),
  }
}

export function dataBrasil(valor: string) {
  return new Date(valor).toLocaleDateString('pt-BR')
}

export function cargaBrasil(valor: number | null) {
  return valor == null ? '—' : `${valor.toLocaleString('pt-BR')} kg`
}

export function adicionarPeriodo(params: URLSearchParams, de: string, ate: string) {
  if (de) params.set('inicio', new Date(`${de}T00:00:00`).toISOString())
  if (ate) {
    const fim = new Date(`${ate}T00:00:00`)
    fim.setDate(fim.getDate() + 1)
    params.set('fim', fim.toISOString())
  }
}

export function formatarDuracao(segundos: number): string {
  return [Math.floor(segundos / 3600), Math.floor(segundos / 60) % 60, segundos % 60]
    .map(valor => String(valor).padStart(2, '0')).join(':')
}

export const statusExecucao = {
  EM_ANDAMENTO: 'Em andamento',
  CONCLUIDO: 'Concluído',
  CANCELADO: 'Descartado',
}
