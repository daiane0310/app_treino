import { api } from './api'
import type { ExecucaoExercicioResponse, RegistrarExecucaoExercicioRequest } from '../types/execucaoTreino'
import type { ExecucaoTreinoDetalheResponse, ExecucaoTreinoResponse, ExecucaoTreinoResumoResponse } from '../types/execucaoTreino'

export async function getMinhasExecucoes(): Promise<ExecucaoTreinoResumoResponse[]> {
  return (await api.get<ExecucaoTreinoResumoResponse[]>('/alunos/me/execucoes')).data
}

export async function iniciarExecucao(treinoId: number): Promise<ExecucaoTreinoResponse> {
  return (await api.post<ExecucaoTreinoResponse>(`/treinos/${treinoId}/execucoes`)).data
}

export async function getExecucao(execucaoId: number): Promise<ExecucaoTreinoDetalheResponse> {
  return (await api.get<ExecucaoTreinoDetalheResponse>(`/execucoes/${execucaoId}`)).data
}

export async function salvarSeries(execucaoId: number, exercicioId: number, request: RegistrarExecucaoExercicioRequest): Promise<ExecucaoExercicioResponse> {
  return (await api.put<ExecucaoExercicioResponse>(`/execucoes/${execucaoId}/exercicios/${exercicioId}`, request)).data
}

export async function finalizarExecucao(id: number) {
  return (await api.post<ExecucaoTreinoResponse>(`/execucoes/${id}/finalizar`)).data
}

export async function descartarExecucao(id: number) {
  return (await api.post<ExecucaoTreinoResponse>(`/execucoes/${id}/descartar`)).data
}

export async function getSessoesEmAndamento(treinoId?: number) {
  const params = new URLSearchParams({ status: 'EM_ANDAMENTO' })
  if (treinoId !== undefined) params.set('treino', String(treinoId))
  return (await api.get<{ itens: ExecucaoTreinoResumoResponse[] }>(
    `/alunos/me/acompanhamento/historico?${params}`,
  )).data.itens
}
