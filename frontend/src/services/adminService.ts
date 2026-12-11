import { isAxiosError } from 'axios'
import type { TipoUsuario, UsuarioMeResponse } from '../types/auth'
import { api } from './api'

export interface Pagina<T> {
  itens: T[]
  pagina: number
  totalPaginas: number
  totalItens: number
}

export interface Resumo {
  alunos: number
  personais: number
  vinculos: number
}

export interface Vinculo {
  id: number
  personalId: number
  personalNome: string
  alunoId: number
  alunoNome: string
  criadoEm: string
  iniciadoEm: string | null
  encerradoEm: string | null
  tipoEncerramento: OperacaoVinculo | null
  motivoEncerramento: string | null
  iniciadoPor: number | null
  encerradoPor: number | null
}

export type OperacaoVinculo = 'ENCERRAMENTO' | 'TRANSFERENCIA' | 'CORRECAO'

export async function alterarVinculo(id: number, operacao: OperacaoVinculo, motivo: string, personalId?: number) {
  await api.post(`/admin/vinculos/${id}/alteracoes`, { operacao, motivo, personalId })
}

export interface Exercicio {
  id: number
  nome: string
  descricao: string | null
  ativo: boolean
}

export async function consultarAdmin<T>(url: string, signal: AbortSignal) {
  return (await api.get<T>(url, { signal })).data
}

export type StatusConta = 'AGUARDANDO_ATIVACAO' | 'ATIVA' | 'DESATIVADA'
export interface ContaResumo extends UsuarioMeResponse { status: StatusConta }
export interface DadosConta { nome: string; email: string; cpf: string; nascimento: string }
export interface Conta extends ContaResumo { cpf: string | null; nascimento: string | null }
export interface AuditoriaConta { acao: string; administradorId: number; ocorridoEm: string }

export async function cadastrarUsuario(dados: DadosConta & { tipo: TipoUsuario }) {
  await api.post('/usuarios', dados)
}

export async function editarConta(id: number, dados: DadosConta) {
  return (await api.put<Conta>(`/admin/usuarios/${id}/conta`, dados)).data
}

export async function acaoConta(id: number, acao: 'ativar' | 'desativar' | 'convite') {
  await api.post(`/admin/usuarios/${id}/${acao}`)
}

export async function redefinirSenhaConta(id: number, senha: string, confirmacao: string) {
  await api.post(`/admin/usuarios/${id}/senha`, { senha, confirmacao })
}

export async function criarVinculo(personal: number, aluno: number) {
  await api.post(`/personais/${personal}/alunos/${aluno}`)
}

export async function salvarExercicio(dados: Omit<Exercicio, 'id'>, id?: number) {
  if (id === undefined) await api.post('/exercicios', dados)
  else await api.put(`/exercicios/${id}`, dados)
}

export function erroAdmin(erro: unknown) {
  if (!isAxiosError<{ erro?: string; campos?: Record<string, string> }>(erro)) {
    return { mensagem: 'Não foi possível concluir a operação.', campos: {} }
  }
  if (!erro.response) {
    return { mensagem: 'Sem conexão com o servidor. Tente novamente.', campos: {} }
  }
  return {
    mensagem: erro.response.data?.erro || 'Não foi possível concluir a operação.',
    campos: erro.response.data?.campos ?? {},
  }
}
