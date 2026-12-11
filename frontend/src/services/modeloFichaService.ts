import { api } from './api'
import type { DiaSemana } from '../types/treino'
import type { SeriePrescritaRequest } from '../types/treinoExercicio'

export interface DadosModelo {
  nome: string
  descricao: string | null
  diasSemana: DiaSemana[]
  exercicios: {
    exercicioId: number
    observacoes: string | null
    seriesPrescritas: SeriePrescritaRequest[]
  }[]
  versao?: number
}

export interface ModeloFicha extends DadosModelo {
  id: number
  editavel: boolean
  versao: number
}

export async function getModelosFicha() {
  return (await api.get<ModeloFicha[]>('/modelos-ficha')).data
}

export async function salvarModeloFicha(id: number | undefined, dados: DadosModelo) {
  const url = '/modelos-ficha'
  return (id === undefined
    ? await api.post<ModeloFicha>(url, dados)
    : await api.put<ModeloFicha>(`${url}/${id}`, dados)
  ).data
}
