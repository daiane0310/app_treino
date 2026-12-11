import type {
  TreinoCreateRequest,
  TreinoResponse,
  TreinoUpdateRequest,
} from '../types/treino'
import { api } from './api'

export async function getMeusTreinos(): Promise<TreinoResponse[]> {
  const response = await api.get<TreinoResponse[]>('/alunos/me/treinos')
  return response.data
}

export async function getTreinosDoAluno(
  alunoId: number,
): Promise<TreinoResponse[]> {
  const response = await api.get<TreinoResponse[]>(`/alunos/${alunoId}/treinos`)
  return response.data
}

export async function getTreinoPorId(treinoId: number): Promise<TreinoResponse> {
  const response = await api.get<TreinoResponse>(`/treinos/${treinoId}`)
  return response.data
}

export async function criarTreinoParaAluno(
  alunoId: number,
  request: TreinoCreateRequest,
): Promise<TreinoResponse> {
  const response = await api.post<TreinoResponse>(
    `/alunos/${alunoId}/treinos`,
    request,
  )
  return response.data
}

export async function atualizarTreino(
  treinoId: number,
  request: TreinoUpdateRequest,
): Promise<TreinoResponse> {
  const response = await api.put<TreinoResponse>(`/treinos/${treinoId}`, request)
  return response.data
}

export async function excluirTreino(id: number) {
  await api.delete(`/treinos/${id}`)
}

interface FichaTreino {
  treino: TreinoResponse
  exercicios: import('../types/treinoExercicio').TreinoExercicioResponse[]
  versao: string
}

interface FichaRequest extends TreinoUpdateRequest {
  versao?: string
  exercicios: {
    id?: number
    exercicioId: number
    observacoes: string | null
    seriesPrescritas: import('../types/treinoExercicio').SeriePrescritaRequest[] | null
  }[]
}

export async function getFicha(id: number): Promise<FichaTreino> {
  return (await api.get<FichaTreino>(`/treinos/${id}/ficha`)).data
}

export async function salvarFicha(alunoId: number, id: number | undefined, request: FichaRequest): Promise<number> {
  const response = id === undefined
    ? await api.post<{ id: number }>(`/alunos/${alunoId}/fichas`, request)
    : await api.put<{ id: number }>(`/treinos/${id}/ficha`, request)
  return response.data.id
}
