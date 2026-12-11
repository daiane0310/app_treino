import type { DiaSemana } from '../../types/treino'

import { dias } from './dias'
import styles from './DiasSemana.module.css'

export function DiasSemana({ valor, mudar, disabled }: {
  valor: DiaSemana[]; mudar: (v: DiaSemana[]) => void; disabled?: boolean
}) {
  return <fieldset className={styles.group} disabled={disabled}>
    <legend>Dias da semana</legend>
    {Object.entries(dias).map(([id, nome]) => {
      const dia = id as DiaSemana
      return <label key={dia} className={styles.option}>
        <input type="checkbox" aria-label={nome} checked={valor.includes(dia)} onChange={e =>
          mudar(e.target.checked ? [...valor, dia] : valor.filter(item => item !== dia))} />
        <span>{nome.slice(0, 3)}</span>
      </label>
    })}
  </fieldset>
}
