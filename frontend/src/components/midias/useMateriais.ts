import { useEffect, useState } from 'react'
import { api } from '../../services/api'
import { getErrorMessage } from '../../utils/getErrorMessage'

export type Material = { exercicio: number | null; tipo: string; tamanho: number }
export type Alvo = { destino: 'treinos' | 'execucoes'; id: number }

const base = (alvo: Alvo) => `/midias/${alvo.destino}/${alvo.id}`
export const arquivo = (alvo: Alvo, exercicio: number | null) => `${base(alvo)}/arquivo${exercicio === null ? '' : `?exercicio=${exercicio}`}`

export function useMateriais(destino: Alvo['destino'], id?: number) {
  const [estado, setEstado] = useState<{ id?: number; materiais: Material[]; erro?: string }>({ materiais: [] })
  const [versao, atualizar] = useState(0)
  useEffect(() => {
    if (id === undefined) return
    const controller = new AbortController()
    void api.get<Material[]>(base({ destino, id }), { signal: controller.signal })
      .then(({ data }) => {
        if (!Array.isArray(data)) throw new Error('Resposta de materiais inválida')
        if (!controller.signal.aborted) setEstado({ id, materiais: data })
      })
      .catch((err: unknown) => {
        if (!controller.signal.aborted) setEstado({ id, materiais: [], erro: getErrorMessage(err) })
      })
    return () => controller.abort()
  }, [destino, id, versao])

  return {
    materiais: estado.id === id ? estado.materiais : [],
    erro: estado.id === id ? estado.erro : undefined,
    pronto: id !== undefined && estado.id === id && !estado.erro,
    repor: () => atualizar(atual => atual + 1),
  }
}
