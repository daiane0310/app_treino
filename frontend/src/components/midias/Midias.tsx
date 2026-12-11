import { useEffect, useId, useRef, useState } from 'react'
import { api } from '../../services/api'
import { getErrorMessage } from '../../utils/getErrorMessage'
import styles from './Midias.module.css'

import { arquivo, type Alvo, type Material } from './useMateriais'

export function ArquivoVisual({ url, tipo }: { url: string; tipo: string }) {
  return tipo.startsWith('video/')
    ? <video src={url} controls playsInline preload="metadata" className={styles.arquivo} aria-label="Vídeo demonstrativo" />
    : <img src={url} alt="Demonstração do treino" className={styles.arquivo} />
}

function useArquivoLocal(file?: File) {
  const [url, setUrl] = useState<string>()
  useEffect(() => {
    const novo = file ? URL.createObjectURL(file) : undefined
    setUrl(novo)
    return () => { if (novo) URL.revokeObjectURL(novo) }
  }, [file])
  return url
}

export function MaterialVisual({ alvo, material }: { alvo: Alvo; material: Material }) {
  const [conteudo, setConteudo] = useState<{ url: string; tipo: string }>()
  const [falha, setFalha] = useState<string>()
  const [carregando, setCarregando] = useState(false)
  const requisicao = useRef<AbortController | null>(null)
  const blobUrl = useRef<string | undefined>(undefined)
  function fechar() {
    requisicao.current?.abort()
    requisicao.current = null
    if (blobUrl.current) URL.revokeObjectURL(blobUrl.current)
    blobUrl.current = undefined
  }
  useEffect(() => fechar, [])

  async function abrir() {
    if (requisicao.current) return
    setFalha(undefined)
    setCarregando(true)
    const controller = new AbortController()
    requisicao.current = controller
    try {
      const resposta = await api.get<Blob>(arquivo(alvo, material.exercicio), {
        signal: controller.signal, responseType: 'blob', timeout: 60_000,
      })
      if (controller.signal.aborted) return
      blobUrl.current = URL.createObjectURL(resposta.data)
      setConteudo({ url: blobUrl.current, tipo: resposta.data.type })
    } catch {
      if (!controller.signal.aborted) setFalha('Não foi possível abrir o material.')
    } finally {
      if (!controller.signal.aborted) {
        requisicao.current = null
        setCarregando(false)
      }
    }
  }

  return <div className={styles.midia}>
    {conteudo ? <>
      <ArquivoVisual tipo={conteudo.tipo} url={conteudo.url} />
      <button type="button" onClick={() => { fechar(); setConteudo(undefined) }}>Fechar material</button>
    </> : <button type="button" disabled={carregando} onClick={() => void abrir()}>
      {carregando ? 'Carregando material…' : 'Ver material demonstrativo'}
    </button>}
    {falha && <p role="alert">{falha}</p>}
  </div>
}

const limiteVideo = 20 * 1024 * 1024
const limiteImagem = 3 * 1024 * 1024
const formatos = ['image/jpeg', 'image/png', 'video/mp4']

export function MaterialEditor({ treino, exercicio, material, alterado }: {
  treino: number
  exercicio: number | null
  material?: Material
  alterado: () => void
}) {
  const id = useId()
  const seletor = useRef<HTMLInputElement>(null)
  const requisicao = useRef<AbortController | null>(null)
  const [file, setFile] = useState<File>()
  const [falha, setFalha] = useState<string>()
  const [salvando, setSalvando] = useState(false)
  const [revisao, setRevisao] = useState(0)
  const preview = useArquivoLocal(file)
  const alvo = { destino: 'treinos' as const, id: treino }

  useEffect(() => () => requisicao.current?.abort(), [])

  async function atualizar(remover: boolean) {
    if (requisicao.current || (!remover && !file)) return
    if (remover && !window.confirm('Remover este material demonstrativo?')) return
    const controller = new AbortController()
    requisicao.current = controller
    setSalvando(true)
    setFalha(undefined)
    const caminho = arquivo(alvo, exercicio)
    try {
      if (remover) {
        await api.delete(caminho, { signal: controller.signal })
      } else {
        const body = new FormData()
        body.append('arquivo', file!)
        await api.put(caminho, body, { signal: controller.signal, timeout: 90_000 })
      }
      if (controller.signal.aborted) return
      if (seletor.current) seletor.current.value = ''
      setFile(undefined)
      setRevisao(atual => atual + 1)
      alterado()
    } catch (error: unknown) {
      if (!controller.signal.aborted) setFalha(getErrorMessage(error))
    } finally {
      if (!controller.signal.aborted) {
        requisicao.current = null
        setSalvando(false)
      }
    }
  }

  return <div className={styles.midia}>
    <label htmlFor={id}>Material demonstrativo {exercicio === null ? 'da ficha' : 'do exercício'}</label>
    {material && <MaterialVisual key={revisao} alvo={alvo} material={material} />}
    <p>JPEG ou PNG até 3 MiB. MP4 até 20 MiB e 60 segundos.</p>
    <input id={id} ref={seletor} type="file" accept={formatos.join(',')} disabled={salvando} onChange={event => {
      const novo = event.target.files?.[0]
      if (novo && (!formatos.includes(novo.type)
          || novo.size > (novo.type === 'video/mp4' ? limiteVideo : limiteImagem))) {
        event.target.value = ''
        setFile(undefined)
        setFalha('O formato ou tamanho do arquivo excede os limites permitidos.')
        return
      }
      setFalha(undefined)
      setFile(novo)
    }} />
    {preview && file && <ArquivoVisual tipo={file.type} url={preview} />}
    <div className={styles.acoes}>
      {file && <button type="button" disabled={salvando} onClick={() => void atualizar(false)}>
        {material ? 'Substituir material' : 'Enviar material'}
      </button>}
      {material && <button type="button" disabled={salvando} onClick={() => void atualizar(true)}>Remover material</button>}
    </div>
    {salvando && <p role="status">Salvando material…</p>}
    {falha && <p role="alert">{falha}</p>}
  </div>
}
