export type DiaSemana = 'MONDAY' | 'TUESDAY' | 'WEDNESDAY' | 'THURSDAY' | 'FRIDAY' | 'SATURDAY' | 'SUNDAY'

export interface TreinoResponse {
  editavel?: boolean | null
  id: number
  nome: string
  descricao: string | null
  ativo: boolean
  diasSemana?: DiaSemana[]
  alunoId: number
  alunoNome: string
  personalId: number
  personalNome: string
  criadoEm: string
  atualizadoEm: string
}

export interface TreinoCreateRequest {
  nome: string
  descricao: string | null
  ativo: boolean
  diasSemana?: DiaSemana[]
}

export interface TreinoUpdateRequest {
  nome: string
  descricao: string | null
  ativo: boolean
  diasSemana?: DiaSemana[]
}
