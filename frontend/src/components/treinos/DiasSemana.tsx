import type { DiaSemana } from '../../types/treino'

import { dias } from './dias'

export function DiasSemana({ valor, mudar, disabled }: {
  valor: DiaSemana[]; mudar: (v: DiaSemana[]) => void; disabled?: boolean
}) {
  return <fieldset disabled={disabled}>
    <legend>Dias da semana</legend>
    {Object.entries(dias).map(([id, nome]) => {
      const dia = id as DiaSemana
      return <label key={dia} style={{ display: 'flex', gap: '.5rem', minHeight: '2.75rem', alignItems: 'center' }}>
        <input type="checkbox" checked={valor.includes(dia)} onChange={e =>
          mudar(e.target.checked ? [...valor, dia] : valor.filter(item => item !== dia))} />
        {nome}
      </label>
    })}
  </fieldset>
}
