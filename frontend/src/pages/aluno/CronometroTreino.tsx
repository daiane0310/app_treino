import { useEffect, useState } from 'react'
import { formatarDuracao } from '../../components/acompanhamento/consulta'
import styles from './Aluno.module.css'

export default function CronometroTreino({ iniciadoEm }: { iniciadoEm: string }) {
  const [agora, setAgora] = useState(Date.now)
  const inicio = Date.parse(iniciadoEm)

  useEffect(() => {
    function atualizar() { setAgora(Date.now()) }
    const intervalo = window.setInterval(atualizar, 1000)
    document.addEventListener('visibilitychange', atualizar)
    return () => {
      window.clearInterval(intervalo)
      document.removeEventListener('visibilitychange', atualizar)
    }
  }, [])

  if (!Number.isFinite(inicio)) return null
  const segundos = Math.max(0, Math.floor((agora - inicio) / 1000))
  return <aside className={styles.timer}>
    <span>Tempo de treino</span>
    <strong role="timer" aria-label="Tempo de treino">{formatarDuracao(segundos)}</strong>
  </aside>
}
