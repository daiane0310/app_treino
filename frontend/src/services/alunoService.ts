import type { AlunoResumoResponse } from '../types/aluno'
import { api } from './api'

export async function getMeusAlunos(): Promise<AlunoResumoResponse[]> {
  const response = await api.get<AlunoResumoResponse[]>('/personais/me/alunos')
  return response.data
}

export async function getAntigosAlunos(): Promise<Pick<AlunoResumoResponse, 'id' | 'nome'>[]> {
  const response = await api.get<Pick<AlunoResumoResponse, 'id' | 'nome'>[]>('/personais/me/antigos-alunos')
  return response.data
}
