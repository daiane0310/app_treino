import type { ExercicioResponse } from '../types/exercicio'
import { api } from './api'

export async function getExerciciosAtivos(): Promise<ExercicioResponse[]> {
  const response = await api.get<ExercicioResponse[]>('/exercicios')
  return response.data
}

export async function getCatalogoPersonal() {
  return (await api.get<ExercicioResponse[]>('/personais/me/exercicios')).data
}

export async function salvarExercicioPersonal(id: number | undefined, dados: Pick<ExercicioResponse, 'nome' | 'descricao' | 'ativo'>) {
  const url = '/personais/me/exercicios'
  return (id === undefined ? await api.post<ExercicioResponse>(url, dados)
    : await api.put<ExercicioResponse>(`${url}/${id}`, dados)).data
}
