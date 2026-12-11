export interface ExercicioResponse {
  id: number
  personalId?: number | null
  nome: string
  descricao: string | null
  ativo: boolean
  criadoEm: string
  atualizadoEm: string
}
